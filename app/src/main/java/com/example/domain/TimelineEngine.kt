package com.example.domain

import com.example.data.local.TimelineSegmentEntity
import com.example.data.model.AspectRatioOption
import com.example.data.model.CropBounds
import com.example.data.model.EditEffectsSpec
import kotlin.math.abs

object TimelineEngine {
    const val MIN_SEGMENT_DURATION_MS = 500L
    const val MAX_UNDO_STEPS = 30

    fun totalDurationMs(segments: List<TimelineSegmentEntity>): Long =
        segments.sumOf { (it.sourceEndMs - it.sourceStartMs).coerceAtLeast(0L) }

    fun virtualToSourcePosition(segments: List<TimelineSegmentEntity>, virtualMs: Long): Pair<Int, Long>? {
        if (segments.isEmpty()) return null
        var acc = 0L
        segments.forEachIndexed { idx, seg ->
            val segDur = (seg.sourceEndMs - seg.sourceStartMs).coerceAtLeast(0L)
            if (virtualMs < acc + segDur || idx == segments.lastIndex) {
                val offset = (virtualMs - acc).coerceIn(0L, segDur)
                return idx to (seg.sourceStartMs + offset)
            }
            acc += segDur
        }
        return null
    }

    fun sourceToVirtualPosition(segments: List<TimelineSegmentEntity>, sourceMs: Long): Long {
        var acc = 0L
        for (seg in segments) {
            if (sourceMs in seg.sourceStartMs..seg.sourceEndMs) {
                return acc + (sourceMs - seg.sourceStartMs)
            }
            acc += (seg.sourceEndMs - seg.sourceStartMs).coerceAtLeast(0L)
        }
        return 0L
    }

    fun trimSegment(
        segments: List<TimelineSegmentEntity>,
        index: Int,
        newStartMs: Long,
        newEndMs: Long,
        maxSourceDurationMs: Long
    ): List<TimelineSegmentEntity> {
        if (index !in segments.indices) return segments
        val safeMax = maxSourceDurationMs.coerceAtLeast(MIN_SEGMENT_DURATION_MS)
        val clampedStart = newStartMs.coerceIn(0L, (safeMax - MIN_SEGMENT_DURATION_MS).coerceAtLeast(0L))
        val clampedEnd = newEndMs.coerceIn(clampedStart + MIN_SEGMENT_DURATION_MS, safeMax)
        return segments.mapIndexed { idx, seg ->
            if (idx == index) seg.copy(sourceStartMs = clampedStart, sourceEndMs = clampedEnd)
            else seg
        }
    }

    fun splitAtVirtualPosition(
        segments: List<TimelineSegmentEntity>,
        virtualMs: Long
    ): List<TimelineSegmentEntity>? {
        val located = virtualToSourcePosition(segments, virtualMs) ?: return null
        val (segIndex, sourceSplitMs) = located
        val target = segments[segIndex]
        if (sourceSplitMs - target.sourceStartMs < MIN_SEGMENT_DURATION_MS) return null
        if (target.sourceEndMs - sourceSplitMs < MIN_SEGMENT_DURATION_MS) return null

        val first = target.copy(sourceEndMs = sourceSplitMs)
        val second = target.copy(id = 0L, sourceStartMs = sourceSplitMs)
        return buildList {
            segments.forEachIndexed { idx, seg ->
                if (idx == segIndex) {
                    add(first)
                    add(second)
                } else add(seg)
            }
        }.mapIndexed { idx, seg -> seg.copy(orderIndex = idx) }
    }

    fun deleteSegment(segments: List<TimelineSegmentEntity>, index: Int): List<TimelineSegmentEntity> {
        if (segments.size <= 1 || index !in segments.indices) return segments
        return segments.filterIndexed { idx, _ -> idx != index }
            .mapIndexed { idx, seg -> seg.copy(orderIndex = idx) }
    }

    fun moveSegment(
        segments: List<TimelineSegmentEntity>,
        fromIndex: Int,
        toIndex: Int
    ): List<TimelineSegmentEntity> {
        if (fromIndex !in segments.indices || toIndex !in segments.indices || fromIndex == toIndex) {
            return segments
        }
        val mutable = segments.toMutableList()
        val item = mutable.removeAt(fromIndex)
        mutable.add(toIndex, item)
        return mutable.mapIndexed { idx, seg -> seg.copy(orderIndex = idx) }
    }

    /**
     * Computes centered Media3 Crop bounds in normalized [-1f, 1f] coordinates so the source
     * video fills the target aspect ratio without distortion.
     */
    fun computeAspectCrop(
        sourceWidth: Int,
        sourceHeight: Int,
        target: AspectRatioOption,
        panX: Float = 0f, // -1f..1f
        panY: Float = 0f, // -1f..1f
        zoom: Float = 1f  // 1f..2.5f
    ): CropBounds {
        if (sourceWidth <= 0 || sourceHeight <= 0) return CropBounds()
        val srcRatio = sourceWidth.toFloat() / sourceHeight.toFloat()
        val dstRatio = target.ratio
        val safeZoom = zoom.coerceIn(1f, 2.5f)

        var halfW = 1f
        var halfH = 1f
        if (srcRatio > dstRatio) {
            // Source is wider — crop horizontally
            halfW = (dstRatio / srcRatio).coerceIn(0.15f, 1f)
        } else if (srcRatio < dstRatio) {
            // Source is taller — crop vertically
            halfH = (srcRatio / dstRatio).coerceIn(0.15f, 1f)
        }
        halfW = (halfW / safeZoom).coerceIn(0.15f, 1f)
        halfH = (halfH / safeZoom).coerceIn(0.15f, 1f)

        val maxShiftX = (1f - halfW).coerceAtLeast(0f)
        val maxShiftY = (1f - halfH).coerceAtLeast(0f)
        val cx = panX.coerceIn(-1f, 1f) * maxShiftX
        val cy = panY.coerceIn(-1f, 1f) * maxShiftY

        return CropBounds(
            left = (cx - halfW).coerceIn(-1f, 1f),
            right = (cx + halfW).coerceIn(-1f, 1f),
            bottom = (cy - halfH).coerceIn(-1f, 1f),
            top = (cy + halfH).coerceIn(-1f, 1f)
        )
    }

    /**
     * Snaps an AI cut boundary to the nearest quiet valley in the local RMS waveform
     * within ±windowMs so words are less likely to be clipped mid-syllable.
     */
    fun snapToSilenceValley(
        targetMs: Long,
        waveformValues: List<Float>,
        sourceDurationMs: Long,
        windowMs: Long = 600L
    ): Long {
        if (waveformValues.isEmpty() || sourceDurationMs <= 0L) return targetMs.coerceIn(0L, sourceDurationMs)
        val count = waveformValues.size
        val centerIdx = ((targetMs.toFloat() / sourceDurationMs) * (count - 1)).toInt().coerceIn(0, count - 1)
        val spanIdx = ((windowMs.toFloat() / sourceDurationMs) * count).toInt().coerceAtLeast(1)
        val startIdx = (centerIdx - spanIdx).coerceAtLeast(0)
        val endIdx = (centerIdx + spanIdx).coerceAtMost(count - 1)

        var bestIdx = centerIdx
        var bestScore = Float.MAX_VALUE
        for (i in startIdx..endIdx) {
            // Slight bias toward keeping close to AI-proposed cut point
            val distPenalty = (abs(i - centerIdx).toFloat() / spanIdx.coerceAtLeast(1)) * 0.15f
            val score = waveformValues[i] + distPenalty
            if (score < bestScore) {
                bestScore = score
                bestIdx = i
            }
        }
        return ((bestIdx.toLong() * sourceDurationMs) / (count - 1).coerceAtLeast(1))
            .coerceIn(0L, sourceDurationMs)
    }
}

data class TimelineSnapshot(
    val segments: List<TimelineSegmentEntity>,
    val aspectRatio: String,
    val cropLeft: Float,
    val cropRight: Float,
    val cropBottom: Float,
    val cropTop: Float,
    val editEffects: EditEffectsSpec = EditEffectsSpec()
)

class UndoRedoStack<T>(private val maxSteps: Int = TimelineEngine.MAX_UNDO_STEPS) {
    private val undoStack = ArrayDeque<T>()
    private val redoStack = ArrayDeque<T>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    fun pushState(previousState: T) {
        if (undoStack.size >= maxSteps) {
            undoStack.removeFirst()
        }
        undoStack.addLast(previousState)
        redoStack.clear()
    }

    fun undo(currentState: T): T? {
        if (undoStack.isEmpty()) return null
        val prev = undoStack.removeLast()
        redoStack.addLast(currentState)
        return prev
    }

    fun redo(currentState: T): T? {
        if (redoStack.isEmpty()) return null
        val next = redoStack.removeLast()
        undoStack.addLast(currentState)
        return next
    }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
    }
}
