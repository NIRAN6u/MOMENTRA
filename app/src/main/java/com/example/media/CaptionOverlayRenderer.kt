package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import com.example.R
import com.example.data.local.CaptionCueEntity
import com.example.data.model.CaptionAnimation
import com.example.data.model.CaptionFontOption
import com.example.data.model.CaptionStyle
import com.example.data.model.parseAndroidColor
import com.example.domain.CaptionUtils
import kotlin.math.min

/**
 * Single-buffered hardware-friendly animated caption renderer used by Media3 BitmapOverlay
 * during video export. Reuses one reusable Bitmap to avoid GC spikes on mid-range phones.
 */
@UnstableApi
class CaptionBitmapOverlay(
    private val context: Context,
    private val cues: List<CaptionCueEntity>,
    private val style: CaptionStyle,
    private val outputWidth: Int,
    private val outputHeight: Int
) : BitmapOverlay() {

    private val bitmap: Bitmap = Bitmap.createBitmap(
        outputWidth.coerceAtLeast(320),
        outputHeight.coerceAtLeast(320),
        Bitmap.Config.ARGB_8888
    )
    private val canvas = Canvas(bitmap)

    private val typeface: Typeface = loadTypeface(context, style.fontKey)
    private val fillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = this@CaptionBitmapOverlay.typeface
        textAlign = Paint.Align.LEFT
    }
    private val strokePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = this@CaptionBitmapOverlay.typeface
        textAlign = Paint.Align.LEFT
        this.style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.style = Paint.Style.FILL
    }

    private var lastCueId: Long = -2L
    private var lastWordIndex: Int = -2
    private var lastAlphaBucket: Int = -1

    override fun getBitmap(presentationTimeUs: Long): Bitmap {
        val posMs = presentationTimeUs / 1000L
        val activeCue = CaptionUtils.findActiveCue(cues, posMs)

        if (activeCue == null) {
            if (lastCueId != -1L) {
                bitmap.eraseColor(Color.TRANSPARENT)
                lastCueId = -1L
                lastWordIndex = -1
            }
            return bitmap
        }

        val words = CaptionUtils.getOrInterpolateWords(activeCue)
        val activeWordIdx = CaptionUtils.findActiveWordIndex(words, posMs)
        val elapsedMs = (posMs - activeCue.startMs).coerceAtLeast(0L)
        val alphaFactor = when (style.animation) {
            CaptionAnimation.FADE -> (elapsedMs / 220f).coerceIn(0.1f, 1f)
            else -> 1f
        }
        val alphaBucket = (alphaFactor * 10).toInt()

        if (activeCue.id == lastCueId && activeWordIdx == lastWordIndex && alphaBucket == lastAlphaBucket) {
            return bitmap
        }
        lastCueId = activeCue.id
        lastWordIndex = activeWordIdx
        lastAlphaBucket = alphaBucket

        bitmap.eraseColor(Color.TRANSPARENT)

        val scaleFactor = min(outputWidth, outputHeight) / 420f
        val textSizePx = (style.fontSizeSp * scaleFactor * 0.92f).coerceIn(22f, 130f)
        fillPaint.textSize = textSizePx
        strokePaint.textSize = textSizePx
        strokePaint.strokeWidth = (style.strokeWidthDp * scaleFactor * 0.7f).coerceAtLeast(0f)

        val baseColor = parseAndroidColor(style.textColorHex, Color.WHITE)
        val highlightColor = parseAndroidColor(style.highlightColorHex, Color.YELLOW)
        val strokeColor = parseAndroidColor(style.strokeColorHex, Color.BLACK)
        val boxColor = parseAndroidColor(style.boxColorHex, Color.BLACK)

        val displayWords = words.map { w ->
            if (style.uppercase) w.word.uppercase() else w.word
        }
        val maxLineWidth = outputWidth * 0.84f
        val lines = wrapWords(displayWords, maxLineWidth, fillPaint)
        val fm = fillPaint.fontMetrics
        val lineHeight = (fm.descent - fm.ascent) * 1.18f
        val totalTextHeight = lines.size * lineHeight

        val slideOffsetPx = when (style.animation) {
            CaptionAnimation.SLIDE_UP -> (1f - (elapsedMs / 200f).coerceIn(0f, 1f)) * textSizePx * 0.7f
            else -> 0f
        }
        val centerY = (outputHeight * style.verticalPositionFraction) + slideOffsetPx
        val startY = centerY - totalTextHeight / 2f

        // Optional translucent pill background box
        if (style.boxAlpha > 0.02f) {
            val widestLine = lines.maxOfOrNull { line ->
                fillPaint.measureText(line.joinToString(" ") { it.second })
            } ?: 0f
            val padH = textSizePx * 0.55f
            val padV = textSizePx * 0.34f
            val rect = RectF(
                (outputWidth - widestLine) / 2f - padH,
                startY - padV,
                (outputWidth + widestLine) / 2f + padH,
                startY + totalTextHeight + padV - (lineHeight * 0.14f)
            )
            boxPaint.color = boxColor
            boxPaint.alpha = (style.boxAlpha * alphaFactor * 255).toInt().coerceIn(0, 255)
            canvas.drawRoundRect(rect, textSizePx * 0.42f, textSizePx * 0.42f, boxPaint)
        }

        // Draw words line by line with active-word highlight
        val spaceW = fillPaint.measureText(" ")
        lines.forEachIndexed { lineIdx, lineWords ->
            val lineWidth = lineWords.sumOf { fillPaint.measureText(it.second).toDouble() }.toFloat() +
                spaceW * (lineWords.size - 1).coerceAtLeast(0)
            var x = (outputWidth - lineWidth) / 2f
            val baselineY = startY + (lineIdx * lineHeight) - fm.ascent

            lineWords.forEach { (wordIdx, wordStr) ->
                val isActive = wordIdx == activeWordIdx &&
                    (style.animation == CaptionAnimation.KARAOKE_GLOW || style.animation == CaptionAnimation.POP)
                val popScale = if (isActive && style.animation == CaptionAnimation.POP) 1.09f else 1f
                val wWidth = fillPaint.measureText(wordStr)

                canvas.save()
                if (popScale != 1f) {
                    canvas.scale(popScale, popScale, x + wWidth / 2f, baselineY - textSizePx * 0.35f)
                }

                if (strokePaint.strokeWidth > 0.5f) {
                    strokePaint.color = strokeColor
                    strokePaint.alpha = (alphaFactor * 255).toInt().coerceIn(0, 255)
                    canvas.drawText(wordStr, x, baselineY, strokePaint)
                }
                fillPaint.color = if (isActive) highlightColor else baseColor
                fillPaint.alpha = (alphaFactor * 255).toInt().coerceIn(0, 255)
                canvas.drawText(wordStr, x, baselineY, fillPaint)
                canvas.restore()

                x += wWidth + spaceW
            }
        }
        return bitmap
    }

    override fun release() {
        if (!bitmap.isRecycled) {
            bitmap.recycle()
        }
        super.release()
    }

    private fun wrapWords(
        words: List<String>,
        maxWidth: Float,
        paint: Paint
    ): List<List<Pair<Int, String>>> {
        val result = mutableListOf<MutableList<Pair<Int, String>>>()
        var currentLine = mutableListOf<Pair<Int, String>>()
        var currentWidth = 0f
        val spaceW = paint.measureText(" ")

        words.forEachIndexed { idx, w ->
            val ww = paint.measureText(w)
            val needed = if (currentLine.isEmpty()) ww else currentWidth + spaceW + ww
            if (currentLine.isNotEmpty() && needed > maxWidth) {
                result.add(currentLine)
                currentLine = mutableListOf(idx to w)
                currentWidth = ww
            } else {
                currentLine.add(idx to w)
                currentWidth = needed
            }
        }
        if (currentLine.isNotEmpty()) result.add(currentLine)
        return result
    }

    companion object {
        private fun loadTypeface(context: Context, fontKey: String): Typeface {
            val resId = when (CaptionFontOption.fromKey(fontKey)) {
                CaptionFontOption.SERIF -> R.font.instrument_serif
                CaptionFontOption.DISPLAY -> R.font.oswald
                CaptionFontOption.MONO -> R.font.jetbrains_mono
                CaptionFontOption.SANS -> R.font.plus_jakarta_sans
            }
            return runCatching { ResourcesCompat.getFont(context, resId) }.getOrNull()
                ?: Typeface.DEFAULT_BOLD
        }
    }
}

/**
 * Lightweight single-buffer black frame overlay for Fade-In, Fade-Out, and Dip-to-Black
 * transitions in Media3 Transformer exports (zero allocations per frame).
 */
@UnstableApi
class FadeBitmapOverlay(
    private val totalDurationMs: Long,
    private val segmentBoundariesMs: List<Long>,
    private val effects: com.example.data.model.EditEffectsSpec,
    outputWidth: Int,
    outputHeight: Int
) : BitmapOverlay() {

    private val bitmap: Bitmap = Bitmap.createBitmap(
        outputWidth.coerceAtLeast(320),
        outputHeight.coerceAtLeast(320),
        Bitmap.Config.ARGB_8888
    )
    private var lastAlphaByte: Int = -1

    override fun getBitmap(presentationTimeUs: Long): Bitmap {
        val posMs = (presentationTimeUs / 1000L).coerceAtLeast(0L)
        val alphaFloat = com.example.ui.screens.computeTransitionBlackAlpha(
            positionVirtualMs = posMs,
            totalDurationMs = totalDurationMs,
            segmentBoundariesMs = segmentBoundariesMs,
            effects = effects
        )
        // Quantize to steps of 8 for minimal CPU overhead while keeping smooth 60fps ramps
        val alphaByte = ((alphaFloat * 255f).toInt().coerceIn(0, 255) / 8) * 8
        val clamped = if (alphaFloat > 0.96f) 255 else if (alphaFloat < 0.02f) 0 else alphaByte
        if (clamped != lastAlphaByte) {
            lastAlphaByte = clamped
            bitmap.eraseColor(Color.argb(clamped, 0, 0, 0))
        }
        return bitmap
    }

    override fun release() {
        if (!bitmap.isRecycled) {
            bitmap.recycle()
        }
        super.release()
    }
}
