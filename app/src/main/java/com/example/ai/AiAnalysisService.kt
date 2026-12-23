package com.example.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.data.local.CaptionCueEntity
import com.example.data.local.ClipEntity
import com.example.data.local.MediaChunkEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.TimelineSegmentEntity
import com.example.data.model.AiChunkSummary
import com.example.data.model.AnalysisStageState
import com.example.data.model.AnalysisStatus
import com.example.data.model.CaptionSource
import com.example.data.model.ChunkStatus
import com.example.data.model.ClipStyleEnvelope
import com.example.data.model.EditEffectsSpec
import com.example.data.model.StoryPreference
import com.example.data.model.StoryScoreBreakdown
import com.example.data.model.StoryType
import com.example.data.model.SuggestedClipCandidate
import com.example.data.model.WordTiming
import com.example.data.repository.BuiltInPresets
import com.example.data.repository.MomentraRepository
import com.example.domain.CaptionUtils
import com.example.domain.TimelineEngine
import com.example.media.AudioChunker
import com.example.media.FrameSampler
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private const val TAG = "MomentraAi"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_INLINE_BYTES = 18 * 1024 * 1024 // Stay safely below 20MB limit
private const val INTER_CHUNK_DELAY_MS = 1_200L // Pacing guard for free-tier RPM

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class ChunkAnalysisResult(
    val summary: String,
    val highlights: List<String>,
    val cues: List<CaptionCueEntity>
)

data class AiCallOutcome<T>(
    val value: T,
    val usedFallback: Boolean
)

/**
 * Pure failure classifier extracted for deterministic unit testing.
 */
fun isTransientAiFailure(e: Throwable): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) return true
    if (e is ServerException) {
        val msg = e.message.orEmpty().lowercase()
        if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
        return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
    }
    return false
}

fun isNetworkAvailable(context: Context): Boolean {
    return try {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    } catch (_: Exception) {
        false
    }
}

class AiAnalysisService {
    private val chunkSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(description = "Concise editorial summary covering dialogue context, speaker shifts, and scene continuity"),
            "highlights" to Schema.array(
                items = Schema.string(description = "Notable narrative beat with second offset, e.g., '[12s] Q&A turn — bold reveal'"),
                description = "3 to 6 engaging beats: hooks, speaker turns, question-and-response moments, emotional shifts, and scene transitions"
            ),
            "captions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "startSec" to Schema.double(description = "Cue start time in seconds relative to THIS chunk start (0..duration)"),
                        "endSec" to Schema.double(description = "Cue end time in seconds relative to THIS chunk start"),
                        "text" to Schema.string(description = "Accurate punctuated spoken caption phrase (max 10 words)")
                    )
                ),
                description = "Chronological spoken subtitle cues for this chunk"
            )
        )
    )

    private val synthesisSchema = Schema.obj(
        properties = mapOf(
            "clips" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Compelling short clip title (max 6 words)"),
                        "storyType" to Schema.enumeration(
                            values = listOf("COMPLETE_STORY", "OPEN_LOOP"),
                            description = "COMPLETE_STORY resolves setup-climax-payoff; OPEN_LOOP ends on intriguing tension"
                        ),
                        "hookLine" to Schema.string(description = "Opening hook phrase or curiosity line"),
                        "hookScore" to Schema.integer(description = "Overall composite narrative score from 1 to 100"),
                        "dialogueContext" to Schema.integer(description = "Score 0-100: clarity & self-contained dialogue context"),
                        "hookStrength" to Schema.integer(description = "Score 0-100: strength of opening 3 seconds"),
                        "emotionalWeight" to Schema.integer(description = "Score 0-100: emotional resonance or stakes"),
                        "questionResponseScore" to Schema.integer(description = "Score 0-100: compelling Q&A or conversational turn"),
                        "storyCompleteness" to Schema.integer(description = "Score 0-100: complete setup-climax-resolution arc"),
                        "openLoopTension" to Schema.integer(description = "Score 0-100: unresolved curiosity/cliffhanger pull"),
                        "endingQuality" to Schema.integer(description = "Score 0-100: clean payoff or intentional cliffhanger ending"),
                        "sceneContinuity" to Schema.integer(description = "Score 0-100: smooth visual/topic continuity"),
                        "reasoning" to Schema.string(description = "One-sentence editorial reason explaining the narrative arc (never pick loud noise alone)"),
                        "startSec" to Schema.double(description = "Absolute start timestamp in seconds within the full source video"),
                        "endSec" to Schema.double(description = "Absolute end timestamp in seconds within the full source video")
                    )
                ),
                description = "3 to 6 ranked clip candidates scored across all 8 narrative factors"
            )
        )
    )

    private fun buildChunkModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = chunkSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
            systemInstruction = content {
                text(
                    "You are MOMENTRA's senior short-form video story editor. " +
                        "Transcribe audible speech faithfully into concise punctuated cues with timestamps relative to the segment start. " +
                        "Explicitly capture dialogue context, speaker changes, question-and-response turns, emotional shifts, and scene continuity — " +
                        "do not treat loud volume alone as a highlight. " +
                        "If no speech is audible, leave captions empty and describe visual continuity highlights."
                )
            }
        )

    private fun buildSynthesisModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = synthesisSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
            systemInstruction = content {
                text(
                    "You are MOMENTRA's narrative director. Given segment summaries and dialogue beats with timestamps, " +
                        "identify 3 to 6 distinct, high-retention clip cuts that strictly stay inside [0, totalDurationSec]. " +
                        "Score every clip on all 8 factors: dialogueContext, hookStrength, emotionalWeight, questionResponseScore, " +
                        "storyCompleteness, openLoopTension, endingQuality, and sceneContinuity. Reject random noise lacking a story arc. " +
                        "COMPLETE_STORY clips (20-75s) must resolve setup, tension, and payoff. " +
                        "OPEN_LOOP clips (12-45s) hook immediately and cut at peak curiosity before final reveal."
                )
            }
        )

    // Lazy initialization so Firebase.ai is only touched on first actual AI invocation.
    private val chunkPrimary by lazy { buildChunkModel("gemini-4-hydrogen", ThinkingLevel.LOW) }
    private val chunkFallback by lazy { buildChunkModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL) }
    private val synthesisPrimary by lazy { buildSynthesisModel("gemini-4-hydrogen", ThinkingLevel.LOW) }
    private val synthesisFallback by lazy { buildSynthesisModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL) }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): AiCallOutcome<T> {
        try {
            val res = withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
            return AiCallOutcome(res, usedFallback = false)
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; switching to fallback", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; switching to fallback", e)
        }
        val fallbackRes = withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
        return AiCallOutcome(fallbackRes, usedFallback = true)
    }

    suspend fun analyzeChunk(
        chunk: MediaChunkEntity,
        keyframeFiles: List<File>,
        totalProjectDurationMs: Long
    ): AiCallOutcome<ChunkAnalysisResult> {
        val chunkDurationSec = ((chunk.endMs - chunk.startMs) / 1000.0).coerceAtLeast(1.0)
        val audioFile = chunk.audioCachePath?.let { File(it) }?.takeIf { it.exists() && it.length() > 1024L }

        val validAudioBytes = audioFile?.let { file ->
            if (file.length() <= MAX_INLINE_BYTES) file.readBytes() else null
        }
        var budgetLeft = MAX_INLINE_BYTES - (validAudioBytes?.size ?: 0)
        val framePayloads = buildList {
            for (frame in keyframeFiles.take(6)) {
                if (frame.exists() && frame.length() < budgetLeft) {
                    add(frame.readBytes())
                    budgetLeft -= frame.length().toInt()
                }
            }
        }

        val prompt = content {
            text(
                "Analyze video segment #${chunk.chunkIndex + 1} " +
                    "(${"%.1f".format(chunk.startMs / 1000.0)}s to ${"%.1f".format(chunk.endMs / 1000.0)}s " +
                    "of ${"%.1f".format(totalProjectDurationMs / 1000.0)}s total). " +
                    "Segment duration is ${"%.1f".format(chunkDurationSec)}s. " +
                    "Return JSON with summary, highlights, and chronological captions using startSec/endSec relative to 0.0 of this segment."
            )
            if (validAudioBytes != null) {
                inlineData(validAudioBytes, "audio/mp4")
            }
            framePayloads.forEachIndexed { idx, bytes ->
                text("Keyframe ${idx + 1}:")
                inlineData(bytes, "image/jpeg")
            }
        }

        val outcome = runWithFallback(chunkPrimary, chunkFallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunkResp ->
                buffer.append(chunkResp.text.orEmpty())
            }
            buffer.toString()
        }

        val rawJson = outcome.value.trim()
        if (rawJson.isBlank()) {
            throw IllegalStateException("AI returned an empty analysis response for chunk ${chunk.chunkIndex + 1}.")
        }
        return AiCallOutcome(parseChunkResponse(rawJson, chunk.startMs, chunk.endMs), outcome.usedFallback)
    }

    suspend fun synthesizeClips(
        project: ProjectEntity,
        summaries: List<AiChunkSummary>,
        storyPreference: StoryPreference
    ): AiCallOutcome<List<SuggestedClipCandidate>> {
        val totalSec = (project.durationMs / 1000.0).coerceAtLeast(1.0)
        val digest = buildString {
            appendLine("Project title: ${project.title}")
            appendLine("Total duration: ${"%.1f".format(totalSec)}s")
            appendLine("Requested storytelling preference: ${storyPreference.label} (${storyPreference.subtitle})")
            summaries.forEach { s ->
                appendLine("--- Segment ${s.chunkIndex + 1} [${"%.1f".format(s.startMs / 1000.0)}s - ${"%.1f".format(s.endMs / 1000.0)}s] ---")
                appendLine("Summary: ${s.summary}")
                if (s.highlights.isNotEmpty()) {
                    appendLine("Beats: ${s.highlights.joinToString(" | ")}")
                }
            }
        }

        val prompt = content {
            text(
                "Using the timeline digest below, propose 3 to 6 short-form clip candidates. " +
                    "Ensure every startSec and endSec is strictly between 0 and ${"%.1f".format(totalSec)} " +
                    "and each clip is at least 5 seconds long.\n\n$digest"
            )
        }

        val outcome = runWithFallback(synthesisPrimary, synthesisFallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { resp ->
                buffer.append(resp.text.orEmpty())
            }
            buffer.toString()
        }

        val rawJson = outcome.value.trim()
        if (rawJson.isBlank()) {
            throw IllegalStateException("AI returned an empty clip synthesis response.")
        }
        val candidates = parseSynthesisResponse(rawJson, project.durationMs, storyPreference)
        return AiCallOutcome(candidates, outcome.usedFallback)
    }

    internal fun parseChunkResponse(
        jsonString: String,
        chunkStartMs: Long,
        chunkEndMs: Long
    ): ChunkAnalysisResult {
        val obj = JSONObject(jsonString)
        val summary = obj.optString("summary", "").trim()
        val highlightsArr = obj.optJSONArray("highlights") ?: JSONArray()
        val highlights = buildList {
            for (i in 0 until highlightsArr.length()) {
                val item = highlightsArr.optString(i, "").trim()
                if (item.isNotBlank()) add(item)
            }
        }
        val captionsArr = obj.optJSONArray("captions") ?: JSONArray()
        val cues = buildList {
            for (i in 0 until captionsArr.length()) {
                val cObj = captionsArr.optJSONObject(i) ?: continue
                val text = cObj.optString("text", "").trim()
                if (text.isBlank()) continue
                val relStartMs = (cObj.optDouble("startSec", 0.0) * 1000.0).toLong().coerceAtLeast(0L)
                val relEndMs = (cObj.optDouble("endSec", 0.0) * 1000.0).toLong()
                val absStart = (chunkStartMs + relStartMs).coerceIn(chunkStartMs, chunkEndMs)
                val absEnd = (chunkStartMs + relEndMs).coerceIn(absStart + 300L, maxOf(chunkEndMs, absStart + 300L))
                val words = CaptionUtils.generateWordTimings(text, absStart, absEnd)
                add(
                    CaptionCueEntity(
                        clipId = 0L,
                        orderIndex = i,
                        startMs = absStart,
                        endMs = absEnd,
                        fullText = text,
                        wordsJson = WordTiming.listToJson(words),
                        source = CaptionSource.GEMINI.name
                    )
                )
            }
        }
        return ChunkAnalysisResult(summary = summary, highlights = highlights, cues = cues)
    }

    internal fun parseSynthesisResponse(
        jsonString: String,
        totalDurationMs: Long,
        preference: StoryPreference
    ): List<SuggestedClipCandidate> {
        val obj = JSONObject(jsonString)
        val arr = obj.optJSONArray("clips") ?: JSONArray()
        val safeTotal = totalDurationMs.coerceAtLeast(5_000L)
        return buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val startMs = (item.optDouble("startSec", 0.0) * 1000.0).toLong().coerceIn(0L, safeTotal - 1_500L)
                val rawEndMs = (item.optDouble("endSec", 0.0) * 1000.0).toLong()
                val endMs = rawEndMs.coerceIn(startMs + 2_000L, safeTotal)
                val rawType = item.optString("storyType", "COMPLETE_STORY")
                val type = when {
                    preference == StoryPreference.OPEN_LOOP && rawType != "OPEN_LOOP" -> StoryType.OPEN_LOOP
                    preference == StoryPreference.COMPLETE && rawType != "COMPLETE_STORY" -> StoryType.COMPLETE_STORY
                    rawType == "OPEN_LOOP" -> StoryType.OPEN_LOOP
                    else -> StoryType.COMPLETE_STORY
                }
                val summaryText = item.optString("reasoning", "")
                val dCtx = item.optInt("dialogueContext", 72).coerceIn(0, 100)
                val hStr = item.optInt("hookStrength", item.optInt("hookScore", 75)).coerceIn(0, 100)
                val eWgt = item.optInt("emotionalWeight", 70).coerceIn(0, 100)
                val qResp = item.optInt("questionResponseScore", 65).coerceIn(0, 100)
                val sComp = item.optInt("storyCompleteness", if (type == StoryType.COMPLETE_STORY) 80 else 55).coerceIn(0, 100)
                val oLoop = item.optInt("openLoopTension", if (type == StoryType.OPEN_LOOP) 82 else 45).coerceIn(0, 100)
                val endQ = item.optInt("endingQuality", 74).coerceIn(0, 100)
                val cont = item.optInt("sceneContinuity", 75).coerceIn(0, 100)
                val composite = item.optInt(
                    "hookScore",
                    (dCtx + hStr + eWgt + qResp + sComp + oLoop + endQ + cont) / 8
                ).coerceIn(1, 100)
                val breakdown = StoryScoreBreakdown(
                    summary = summaryText,
                    dialogueContext = dCtx,
                    hookStrength = hStr,
                    emotionalWeight = eWgt,
                    questionResponseScore = qResp,
                    storyCompleteness = sComp,
                    openLoopTension = oLoop,
                    endingQuality = endQ,
                    sceneContinuity = cont,
                    compositeScore = composite
                )
                add(
                    SuggestedClipCandidate(
                        title = item.optString("title", "Highlight #${i + 1}").ifBlank { "Highlight #${i + 1}" },
                        storyType = type,
                        hookLine = item.optString("hookLine", ""),
                        hookScore = composite,
                        reasoning = summaryText,
                        startMs = startMs,
                        endMs = endMs,
                        scoreBreakdown = breakdown
                    )
                )
            }
        }.sortedByDescending { it.hookScore }
    }
}

/**
 * Resumable chunked analysis pipeline: prepares audio chunks, extracts keyframes,
 * runs sequential Gemini multimodal calls, checkpoints each chunk in Room, synthesizes
 * Complete-Story & Open-Loop clips, and snaps cuts to local waveform silence valleys.
 */
class HighlightOrchestrator(
    private val context: Context,
    private val repository: MomentraRepository,
    private val aiService: AiAnalysisService
) {
    suspend fun runAnalysis(
        projectId: Long,
        onProgress: (AnalysisStageState) -> Unit
    ) {
        val project = repository.getProject(projectId)
            ?: throw IllegalStateException("Project not found.")
        val storyPreference = runCatching {
            StoryPreference.valueOf(project.storyPreference)
        }.getOrDefault(StoryPreference.BOTH)

        repository.updateAnalysisStatus(projectId, AnalysisStatus.RUNNING.name, null)

        try {
            if (!isNetworkAvailable(context)) {
                throw IllegalStateException("No internet connection. Use Local Mode to edit and caption offline.")
            }

            // Stage 1 & 2: Prepare or reuse checkpointed chunks
            var chunks = repository.getChunks(projectId)
            if (chunks.isEmpty()) {
                onProgress(
                    AnalysisStageState(
                        stepIndex = 1,
                        stepTitle = "Preparing adaptive audio",
                        detail = "AAC stream-copy first; mono 48 kbps transcode only if oversized or non-AAC",
                        isRunning = true
                    )
                )
                chunks = AudioChunker.buildChunksForProject(context, project)
                repository.replaceChunks(projectId, chunks)
            }

            val totalChunks = chunks.size.coerceAtLeast(1)
            val allCues = mutableListOf<CaptionCueEntity>()
            val summaries = mutableListOf<AiChunkSummary>()
            var usedFallbackAny = false

            // Stage 3: Sequential chunk analysis with Room checkpointing
            var doneCount = chunks.count { it.status == ChunkStatus.DONE.name && !it.rawAiSummary.isNullOrBlank() }
            for (chunk in chunks) {
                currentCoroutineContext().ensureActive()
                if (chunk.status == ChunkStatus.DONE.name && !chunk.rawAiSummary.isNullOrBlank()) {
                    val cached = decodeCheckpoint(chunk)
                    if (cached != null) {
                        summaries.add(cached.first)
                        allCues.addAll(cached.second)
                        continue
                    }
                }

                onProgress(
                    AnalysisStageState(
                        stepIndex = 3,
                        stepTitle = "Detecting beats & transcribing",
                        detail = "Analyzing chunk ${chunk.chunkIndex + 1} of $totalChunks",
                        completedChunks = doneCount,
                        totalChunks = totalChunks,
                        isRunning = true,
                        usedFallbackModel = usedFallbackAny
                    )
                )

                val keyframes = FrameSampler.sampleChunkKeyframes(
                    context = context,
                    sourceUriString = project.sourceUri,
                    projectId = projectId,
                    chunkIndex = chunk.chunkIndex,
                    startMs = chunk.startMs,
                    endMs = chunk.endMs,
                    frameCount = 4
                )

                val outcome = try {
                    aiService.analyzeChunk(chunk, keyframes, project.durationMs)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    repository.updateChunk(
                        chunk.copy(status = ChunkStatus.FAILED.name, attemptCount = chunk.attemptCount + 1)
                    )
                    repository.updateAnalysisStatus(projectId, AnalysisStatus.PARTIAL.name, e.localizedMessage)
                    throw e
                }

                usedFallbackAny = usedFallbackAny || outcome.usedFallback
                val result = outcome.value
                val checkpointJson = encodeCheckpoint(result)
                repository.updateChunk(
                    chunk.copy(
                        status = ChunkStatus.DONE.name,
                        rawAiSummary = checkpointJson,
                        attemptCount = chunk.attemptCount + 1
                    )
                )
                summaries.add(
                    AiChunkSummary(chunk.chunkIndex, chunk.startMs, chunk.endMs, result.summary, result.highlights)
                )
                allCues.addAll(result.cues)
                doneCount++

                if (chunk.chunkIndex < chunks.lastIndex) {
                    delay(INTER_CHUNK_DELAY_MS)
                }
            }

            // Stage 4: Story synthesis pass (Complete-Story & Open-Loop clips)
            onProgress(
                AnalysisStageState(
                    stepIndex = 4,
                    stepTitle = "Building story clips",
                    detail = "Scoring hooks & shaping Complete-Story / Open-Loop arcs",
                    completedChunks = totalChunks,
                    totalChunks = totalChunks,
                    isRunning = true,
                    usedFallbackModel = usedFallbackAny
                )
            )
            val synthOutcome = aiService.synthesizeClips(project, summaries, storyPreference)
            usedFallbackAny = usedFallbackAny || synthOutcome.usedFallback

            val waveform = project.waveformCsv
                .split(',')
                .mapNotNull { it.toFloatOrNull() }
            val defaultPresetJson = ClipStyleEnvelope.encode(BuiltInPresets.all.first(), EditEffectsSpec())

            synthOutcome.value.forEach { candidate ->
                val snappedStart = TimelineEngine.snapToSilenceValley(
                    targetMs = candidate.startMs,
                    waveformValues = waveform,
                    sourceDurationMs = project.durationMs,
                    windowMs = 600L
                )
                val snappedEnd = TimelineEngine.snapToSilenceValley(
                    targetMs = candidate.endMs,
                    waveformValues = waveform,
                    sourceDurationMs = project.durationMs,
                    windowMs = 600L
                ).coerceAtLeast(snappedStart + 2_000L).coerceAtMost(project.durationMs.coerceAtLeast(2_000L))

                val encodedReasoning = candidate.scoreBreakdown?.let { StoryScoreBreakdown.encode(it) }
                    ?: candidate.reasoning

                val clipId = repository.insertClip(
                    ClipEntity(
                        projectId = projectId,
                        title = candidate.title,
                        storyType = candidate.storyType.name,
                        hookLine = candidate.hookLine,
                        hookScore = candidate.hookScore,
                        reasoning = encodedReasoning,
                        targetAspectRatio = project.targetAspectRatio,
                        captionStyleJson = defaultPresetJson,
                        isAiGenerated = true
                    )
                )
                repository.replaceSegments(
                    clipId,
                    listOf(
                        TimelineSegmentEntity(
                            clipId = clipId,
                            orderIndex = 0,
                            sourceStartMs = snappedStart,
                            sourceEndMs = snappedEnd
                        )
                    )
                )
                // Map overlapping captions into clip-relative timeline timestamps
                val clipCues = allCues
                    .filter { it.endMs > snappedStart && it.startMs < snappedEnd }
                    .sortedBy { it.startMs }
                    .mapIndexed { idx, cue ->
                        val relStart = (cue.startMs - snappedStart).coerceAtLeast(0L)
                        val relEnd = (cue.endMs - snappedStart).coerceAtMost(snappedEnd - snappedStart)
                            .coerceAtLeast(relStart + 250L)
                        val words = CaptionUtils.generateWordTimings(cue.fullText, relStart, relEnd)
                        cue.copy(
                            id = 0L,
                            clipId = clipId,
                            orderIndex = idx,
                            startMs = relStart,
                            endMs = relEnd,
                            wordsJson = WordTiming.listToJson(words)
                        )
                    }
                if (clipCues.isNotEmpty()) {
                    repository.replaceCues(clipId, clipCues)
                }
            }

            repository.updateAnalysisStatus(projectId, AnalysisStatus.COMPLETE.name, null)
            onProgress(
                AnalysisStageState(
                    stepIndex = 5,
                    stepTitle = "Moments ready",
                    detail = "Generated ${synthOutcome.value.size} story clips with captions",
                    completedChunks = totalChunks,
                    totalChunks = totalChunks,
                    isRunning = false,
                    usedFallbackModel = usedFallbackAny,
                    isFinished = true
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Analysis timed out", e)
            val msg = "Analysis timed out after retrying with fallback model. Completed chunks are saved."
            repository.updateAnalysisStatus(projectId, AnalysisStatus.PARTIAL.name, msg)
            onProgress(
                AnalysisStageState(
                    stepIndex = 3,
                    stepTitle = "Analysis timed out",
                    isRunning = false,
                    errorMessage = msg
                )
            )
        } catch (e: CancellationException) {
            repository.updateAnalysisStatus(projectId, AnalysisStatus.PARTIAL.name, "Cancelled by user")
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Analysis failed", e)
            val msg = e.localizedMessage ?: "AI analysis failed. Check connectivity or retry."
            repository.updateAnalysisStatus(projectId, AnalysisStatus.FAILED.name, msg)
            onProgress(
                AnalysisStageState(
                    stepIndex = 3,
                    stepTitle = "Analysis paused",
                    isRunning = false,
                    errorMessage = msg
                )
            )
        }
    }

    private fun encodeCheckpoint(result: ChunkAnalysisResult): String {
        val hArr = JSONArray().apply { result.highlights.forEach { put(it) } }
        val cArr = JSONArray().apply {
            result.cues.forEach { cue ->
                put(
                    JSONObject()
                        .put("s", cue.startMs)
                        .put("e", cue.endMs)
                        .put("t", cue.fullText)
                )
            }
        }
        return JSONObject()
            .put("summary", result.summary)
            .put("highlights", hArr)
            .put("cues", cArr)
            .toString()
    }

    private fun decodeCheckpoint(chunk: MediaChunkEntity): Pair<AiChunkSummary, List<CaptionCueEntity>>? {
        val raw = chunk.rawAiSummary ?: return null
        return try {
            val obj = JSONObject(raw)
            val summaryText = obj.optString("summary", "")
            val hArr = obj.optJSONArray("highlights") ?: JSONArray()
            val highlights = (0 until hArr.length()).mapNotNull { hArr.optString(it).takeIf { s -> s.isNotBlank() } }
            val cArr = obj.optJSONArray("cues") ?: JSONArray()
            val cues = buildList {
                for (i in 0 until cArr.length()) {
                    val c = cArr.optJSONObject(i) ?: continue
                    val start = c.optLong("s", chunk.startMs)
                    val end = c.optLong("e", start + 1000L)
                    val text = c.optString("t", "")
                    if (text.isNotBlank()) {
                        add(
                            CaptionCueEntity(
                                clipId = 0L,
                                orderIndex = i,
                                startMs = start,
                                endMs = end,
                                fullText = text,
                                wordsJson = WordTiming.listToJson(CaptionUtils.generateWordTimings(text, start, end)),
                                source = CaptionSource.GEMINI.name
                            )
                        )
                    }
                }
            }
            AiChunkSummary(chunk.chunkIndex, chunk.startMs, chunk.endMs, summaryText, highlights) to cues
        } catch (_: Exception) {
            null
        }
    }
}
