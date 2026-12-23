package com.example.data.model

import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

enum class StoryPreference(val label: String, val subtitle: String) {
    COMPLETE("Complete Story", "Hook → Climax → Resolution"),
    OPEN_LOOP("Open-Loop Hook", "Tension → Strategic cliffhanger"),
    BOTH("Both Modes", "Mix complete & cliffhanger cuts")
}

enum class StoryType(val label: String) {
    COMPLETE_STORY("Complete Story"),
    OPEN_LOOP("Open-Loop"),
    MANUAL("Manual Cut")
}

enum class AnalysisStatus(val label: String) {
    NONE("Local"),
    RUNNING("Analyzing"),
    PARTIAL("Partial"),
    COMPLETE("Analyzed"),
    FAILED("Needs Retry")
}

enum class AspectRatioOption(val label: String, val ratio: Float, val width1080: Int, val height1080: Int, val width720: Int, val height720: Int) {
    PORTRAIT_9_16("9:16", 9f / 16f, 1080, 1920, 720, 1280),
    SQUARE_1_1("1:1", 1f, 1080, 1080, 720, 720),
    LANDSCAPE_16_9("16:9", 16f / 9f, 1920, 1080, 1280, 720);

    companion object {
        fun fromLabel(label: String): AspectRatioOption =
            entries.firstOrNull { it.label == label } ?: PORTRAIT_9_16
    }
}

enum class CaptionAnimation(val label: String) {
    NONE("Static"),
    POP("Kinetic Pop"),
    FADE("Soft Fade"),
    SLIDE_UP("Slide Up"),
    KARAOKE_GLOW("Karaoke Glow")
}

enum class CaptionFontOption(val key: String, val label: String) {
    SANS("plus_jakarta_sans", "Jakarta Sans"),
    SERIF("instrument_serif", "Editorial Serif"),
    DISPLAY("oswald", "Bold Impact"),
    MONO("jetbrains_mono", "Studio Mono");

    companion object {
        fun fromKey(key: String): CaptionFontOption =
            entries.firstOrNull { it.key == key } ?: SANS
    }
}

enum class CaptionSource { GEMINI, MANUAL }
enum class ChunkStatus { PENDING, DONE, FAILED }
enum class ExportStatus { COMPLETED, CANCELLED, FAILED }

data class WordTiming(
    val word: String,
    val startMs: Long,
    val endMs: Long
) {
    companion object {
        fun listToJson(words: List<WordTiming>): String {
            val arr = JSONArray()
            words.forEach { w ->
                arr.put(
                    JSONObject()
                        .put("w", w.word)
                        .put("s", w.startMs)
                        .put("e", w.endMs)
                )
            }
            return arr.toString()
        }

        fun listFromJson(json: String?): List<WordTiming> {
            if (json.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(json)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val word = obj.optString("w", "")
                        if (word.isNotBlank()) {
                            add(
                                WordTiming(
                                    word = word,
                                    startMs = obj.optLong("s", 0L),
                                    endMs = obj.optLong("e", 0L)
                                )
                            )
                        }
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}

data class CaptionStyle(
    val presetName: String = "Kinetic Pop",
    val fontKey: String = CaptionFontOption.SANS.key,
    val fontSizeSp: Float = 24f,
    val textColorHex: String = "#F5F5F7",
    val highlightColorHex: String = "#FF6B61",
    val strokeColorHex: String = "#090A0D",
    val strokeWidthDp: Float = 3f,
    val boxColorHex: String = "#090A0D",
    val boxAlpha: Float = 0.56f,
    val animation: CaptionAnimation = CaptionAnimation.KARAOKE_GLOW,
    val verticalPositionFraction: Float = 0.78f, // 0.12 top .. 0.88 bottom
    val uppercase: Boolean = false
) {
    fun toJsonObject(): JSONObject = JSONObject()
        .put("presetName", presetName)
        .put("fontKey", fontKey)
        .put("fontSizeSp", fontSizeSp.toDouble())
        .put("textColorHex", textColorHex)
        .put("highlightColorHex", highlightColorHex)
        .put("strokeColorHex", strokeColorHex)
        .put("strokeWidthDp", strokeWidthDp.toDouble())
        .put("boxColorHex", boxColorHex)
        .put("boxAlpha", boxAlpha.toDouble())
        .put("animation", animation.name)
        .put("verticalPositionFraction", verticalPositionFraction.toDouble())
        .put("uppercase", uppercase)

    fun toJson(): String = toJsonObject().toString()

    companion object {
        fun fromJsonObject(obj: JSONObject): CaptionStyle = CaptionStyle(
            presetName = obj.optString("presetName", "Kinetic Pop"),
            fontKey = obj.optString("fontKey", CaptionFontOption.SANS.key),
            fontSizeSp = obj.optDouble("fontSizeSp", 24.0).toFloat(),
            textColorHex = obj.optString("textColorHex", "#F5F5F7"),
            highlightColorHex = obj.optString("highlightColorHex", "#FF6B61"),
            strokeColorHex = obj.optString("strokeColorHex", "#090A0D"),
            strokeWidthDp = obj.optDouble("strokeWidthDp", 3.0).toFloat(),
            boxColorHex = obj.optString("boxColorHex", "#090A0D"),
            boxAlpha = obj.optDouble("boxAlpha", 0.56).toFloat(),
            animation = runCatching {
                CaptionAnimation.valueOf(obj.optString("animation", CaptionAnimation.KARAOKE_GLOW.name))
            }.getOrDefault(CaptionAnimation.KARAOKE_GLOW),
            verticalPositionFraction = obj.optDouble("verticalPositionFraction", 0.78).toFloat().coerceIn(0.10f, 0.90f),
            uppercase = obj.optBoolean("uppercase", false)
        )

        fun fromJson(json: String?): CaptionStyle {
            if (json.isNullOrBlank()) return CaptionStyle()
            return try {
                fromJsonObject(JSONObject(json))
            } catch (_: Exception) {
                CaptionStyle()
            }
        }
    }
}

enum class VideoFilterPreset(val label: String, val description: String) {
    ORIGINAL("Original", "Natural camera tone"),
    CINEMA_WARM("Cinema Warm", "Warm amber film balance"),
    CRISP_CONTRAST("Crisp Contrast", "Punchy modern highlights"),
    MUTED_MATTE("Muted Matte", "Editorial desaturated look"),
    NOIR_BW("Noir B&W", "Monochrome grayscale")
}

data class EditEffectsSpec(
    val fadeInMs: Int = 350,
    val fadeOutMs: Int = 400,
    val dipToBlack: Boolean = false,
    val filterPreset: VideoFilterPreset = VideoFilterPreset.ORIGINAL,
    val contrast: Float = 0f, // -0.5f .. 0.5f
    val saturation: Float = 0f // -1f .. 0.5f
) {
    fun toJsonObject(): JSONObject = JSONObject()
        .put("fadeInMs", fadeInMs.coerceIn(0, 1500))
        .put("fadeOutMs", fadeOutMs.coerceIn(0, 1500))
        .put("dipToBlack", dipToBlack)
        .put("filterPreset", filterPreset.name)
        .put("contrast", contrast.coerceIn(-0.5f, 0.5f).toDouble())
        .put("saturation", saturation.coerceIn(-1f, 0.5f).toDouble())

    fun toJson(): String = toJsonObject().toString()

    companion object {
        fun fromJsonObject(obj: JSONObject): EditEffectsSpec = EditEffectsSpec(
            fadeInMs = obj.optInt("fadeInMs", 350).coerceIn(0, 1500),
            fadeOutMs = obj.optInt("fadeOutMs", 400).coerceIn(0, 1500),
            dipToBlack = obj.optBoolean("dipToBlack", false),
            filterPreset = runCatching {
                VideoFilterPreset.valueOf(obj.optString("filterPreset", VideoFilterPreset.ORIGINAL.name))
            }.getOrDefault(VideoFilterPreset.ORIGINAL),
            contrast = obj.optDouble("contrast", 0.0).toFloat().coerceIn(-0.5f, 0.5f),
            saturation = obj.optDouble("saturation", 0.0).toFloat().coerceIn(-1f, 0.5f)
        )

        fun fromJson(json: String?): EditEffectsSpec {
            if (json.isNullOrBlank()) return EditEffectsSpec()
            return try {
                fromJsonObject(JSONObject(json))
            } catch (_: Exception) {
                EditEffectsSpec()
            }
        }
    }
}

/**
 * Zero-schema-break envelope that stores both CaptionStyle and EditEffectsSpec
 * inside the existing clips.captionStyleJson column, gracefully reading legacy rows.
 */
object ClipStyleEnvelope {
    private const val KEY_EFFECTS = "editEffects"

    fun encode(style: CaptionStyle, effects: EditEffectsSpec): String =
        style.toJsonObject()
            .put(KEY_EFFECTS, effects.toJsonObject())
            .toString()

    fun decode(json: String?): Pair<CaptionStyle, EditEffectsSpec> {
        if (json.isNullOrBlank()) return CaptionStyle() to EditEffectsSpec()
        return try {
            val obj = JSONObject(json)
            val style = CaptionStyle.fromJsonObject(obj)
            val effects = obj.optJSONObject(KEY_EFFECTS)?.let { EditEffectsSpec.fromJsonObject(it) }
                ?: EditEffectsSpec()
            style to effects
        } catch (_: Exception) {
            CaptionStyle() to EditEffectsSpec()
        }
    }
}

/**
 * Expanded 8-factor story intelligence rubric stored inside clips.reasoning
 * without altering the Room database schema.
 */
data class StoryScoreBreakdown(
    val summary: String,
    val dialogueContext: Int,
    val hookStrength: Int,
    val emotionalWeight: Int,
    val questionResponseScore: Int,
    val storyCompleteness: Int,
    val openLoopTension: Int,
    val endingQuality: Int,
    val sceneContinuity: Int,
    val compositeScore: Int
) {
    fun asDisplayRows(): List<Pair<String, Int>> = listOf(
        "Dialogue Context" to dialogueContext,
        "Hook Strength" to hookStrength,
        "Emotional Weight" to emotionalWeight,
        "Q&A Turn" to questionResponseScore,
        "Story Complete" to storyCompleteness,
        "Open-Loop Pull" to openLoopTension,
        "Ending Quality" to endingQuality,
        "Scene Continuity" to sceneContinuity
    )

    companion object {
        private const val PREFIX = "MOMENTRA_SCORE_V1:"

        fun encode(breakdown: StoryScoreBreakdown): String {
            val json = JSONObject()
                .put("summary", breakdown.summary)
                .put("dialogueContext", breakdown.dialogueContext.coerceIn(0, 100))
                .put("hookStrength", breakdown.hookStrength.coerceIn(0, 100))
                .put("emotionalWeight", breakdown.emotionalWeight.coerceIn(0, 100))
                .put("questionResponseScore", breakdown.questionResponseScore.coerceIn(0, 100))
                .put("storyCompleteness", breakdown.storyCompleteness.coerceIn(0, 100))
                .put("openLoopTension", breakdown.openLoopTension.coerceIn(0, 100))
                .put("endingQuality", breakdown.endingQuality.coerceIn(0, 100))
                .put("sceneContinuity", breakdown.sceneContinuity.coerceIn(0, 100))
                .put("compositeScore", breakdown.compositeScore.coerceIn(0, 100))
            return PREFIX + json.toString()
        }

        fun decode(rawReasoning: String?): StoryScoreBreakdown? {
            if (rawReasoning.isNullOrBlank() || !rawReasoning.startsWith(PREFIX)) return null
            return try {
                val obj = JSONObject(rawReasoning.removePrefix(PREFIX))
                StoryScoreBreakdown(
                    summary = obj.optString("summary", ""),
                    dialogueContext = obj.optInt("dialogueContext", 0).coerceIn(0, 100),
                    hookStrength = obj.optInt("hookStrength", 0).coerceIn(0, 100),
                    emotionalWeight = obj.optInt("emotionalWeight", 0).coerceIn(0, 100),
                    questionResponseScore = obj.optInt("questionResponseScore", 0).coerceIn(0, 100),
                    storyCompleteness = obj.optInt("storyCompleteness", 0).coerceIn(0, 100),
                    openLoopTension = obj.optInt("openLoopTension", 0).coerceIn(0, 100),
                    endingQuality = obj.optInt("endingQuality", 0).coerceIn(0, 100),
                    sceneContinuity = obj.optInt("sceneContinuity", 0).coerceIn(0, 100),
                    compositeScore = obj.optInt("compositeScore", 0).coerceIn(0, 100)
                )
            } catch (_: Exception) {
                null
            }
        }

        fun extractDisplaySummary(rawReasoning: String?): String {
            if (rawReasoning.isNullOrBlank()) return ""
            return decode(rawReasoning)?.summary?.ifBlank { rawReasoning } ?: rawReasoning
        }
    }
}

fun parseHexColor(hex: String, fallback: Color = Color.White): Color = try {
    Color(android.graphics.Color.parseColor(hex))
} catch (_: Exception) {
    fallback
}

fun parseAndroidColor(hex: String, fallback: Int = android.graphics.Color.WHITE): Int = try {
    android.graphics.Color.parseColor(hex)
} catch (_: Exception) {
    fallback
}

data class CropBounds(
    val left: Float = -1f,
    val right: Float = 1f,
    val bottom: Float = -1f,
    val top: Float = 1f
)

data class DeviceCapabilities(
    val supportsAvc1080p30: Boolean,
    val supportsAvc720p30: Boolean,
    val encoderName: String,
    val maxReportedWidth: Int,
    val maxReportedHeight: Int,
    val availableRamMb: Long,
    val thermalStatusLabel: String
) {
    val recommendedResolutionLabel: String
        get() = if (supportsAvc1080p30 && availableRamMb >= 900L) "1080p" else "720p"
}

data class VideoProbeResult(
    val uriString: String,
    val displayName: String,
    val mimeType: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val rotationDegrees: Int,
    val frameRate: Float,
    val fileSizeBytes: Long,
    val audioSampleRate: Int,
    val hasAudio: Boolean,
    val isHdrWarning: Boolean
) {
    val effectiveWidth: Int get() = if (rotationDegrees == 90 || rotationDegrees == 270) height else width
    val effectiveHeight: Int get() = if (rotationDegrees == 90 || rotationDegrees == 270) width else height
}

data class WaveformPeak(
    val timeMs: Long,
    val amplitude: Float // 0f..1f normalized
)

data class AiChunkSummary(
    val chunkIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val summary: String,
    val highlights: List<String>
)

data class SuggestedClipCandidate(
    val title: String,
    val storyType: StoryType,
    val hookLine: String,
    val hookScore: Int,
    val reasoning: String,
    val startMs: Long,
    val endMs: Long,
    val scoreBreakdown: StoryScoreBreakdown? = null
)

data class AnalysisStageState(
    val stepIndex: Int = 0, // 0 idle, 1 audio, 2 chunking, 3 analyzing, 4 synthesis, 5 done
    val stepTitle: String = "",
    val detail: String = "",
    val completedChunks: Int = 0,
    val totalChunks: Int = 0,
    val isRunning: Boolean = false,
    val errorMessage: String? = null,
    val usedFallbackModel: Boolean = false,
    val isFinished: Boolean = false
)

data class ExportProgressState(
    val isExporting: Boolean = false,
    val progressPercent: Int = 0,
    val statusLabel: String = "",
    val thermalWarning: String? = null,
    val completedMediaStoreUri: String? = null,
    val completedFileSize: Long = 0L,
    val errorMessage: String? = null,
    val cancelled: Boolean = false
)
