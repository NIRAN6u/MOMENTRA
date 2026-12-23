package com.example.domain

import com.example.data.local.CaptionCueEntity
import com.example.data.model.WordTiming
import java.util.Locale

object CaptionUtils {
    private const val MIN_CUE_DURATION_MS = 250L

    /**
     * Subdivides a caption cue into duration-weighted word timings proportional to
     * character length and punctuation pauses, ensuring word sums exactly span [startMs, endMs].
     */
    fun generateWordTimings(text: String, startMs: Long, endMs: Long): List<WordTiming> {
        val safeEnd = maxOf(endMs, startMs + MIN_CUE_DURATION_MS)
        val tokens = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return emptyList()
        if (tokens.size == 1) {
            return listOf(WordTiming(tokens.first(), startMs, safeEnd))
        }

        val weights = tokens.map { token ->
            val alphaLen = token.count { it.isLetterOrDigit() }.coerceAtLeast(1)
            val pauseBonus = when {
                token.endsWith(".") || token.endsWith("!") || token.endsWith("?") -> 2.4f
                token.endsWith(",") || token.endsWith(";") || token.endsWith(":") -> 1.5f
                else -> 0f
            }
            alphaLen + pauseBonus
        }
        val totalWeight = weights.sum().coerceAtLeast(1f)
        val totalDuration = (safeEnd - startMs).toFloat()

        var cursor = startMs
        return tokens.mapIndexed { idx, word ->
            val wordEnd = if (idx == tokens.lastIndex) {
                safeEnd
            } else {
                val slice = ((weights[idx] / totalWeight) * totalDuration).toLong().coerceAtLeast(40L)
                (cursor + slice).coerceAtMost(safeEnd - (tokens.lastIndex - idx) * 20L)
            }
            val timing = WordTiming(word, cursor, maxOf(cursor + 1L, wordEnd))
            cursor = timing.endMs
            timing
        }
    }

    fun getOrInterpolateWords(cue: CaptionCueEntity): List<WordTiming> {
        val parsed = WordTiming.listFromJson(cue.wordsJson)
        return if (parsed.isNotEmpty()) parsed
        else generateWordTimings(cue.fullText, cue.startMs, cue.endMs)
    }

    fun findActiveCue(cues: List<CaptionCueEntity>, positionMs: Long): CaptionCueEntity? =
        cues.firstOrNull { positionMs >= it.startMs && positionMs <= it.endMs }

    fun findActiveWordIndex(words: List<WordTiming>, positionMs: Long): Int {
        if (words.isEmpty()) return -1
        val exact = words.indexOfFirst { positionMs >= it.startMs && positionMs <= it.endMs }
        if (exact >= 0) return exact
        return words.indexOfLast { positionMs >= it.startMs }.coerceAtLeast(0)
    }

    fun nudgeCue(cue: CaptionCueEntity, deltaMs: Long, maxDurationMs: Long): CaptionCueEntity {
        val duration = (cue.endMs - cue.startMs).coerceAtLeast(MIN_CUE_DURATION_MS)
        val newStart = (cue.startMs + deltaMs).coerceIn(0L, (maxDurationMs - duration).coerceAtLeast(0L))
        val newEnd = (newStart + duration).coerceAtMost(maxDurationMs.coerceAtLeast(newStart + MIN_CUE_DURATION_MS))
        val words = generateWordTimings(cue.fullText, newStart, newEnd)
        return cue.copy(startMs = newStart, endMs = newEnd, wordsJson = WordTiming.listToJson(words))
    }

    fun splitCue(cue: CaptionCueEntity): Pair<CaptionCueEntity, CaptionCueEntity>? {
        val tokens = cue.fullText.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.size < 2) return null
        val duration = cue.endMs - cue.startMs
        if (duration < MIN_CUE_DURATION_MS * 2) return null
        val midWordIdx = tokens.size / 2
        val firstText = tokens.subList(0, midWordIdx).joinToString(" ")
        val secondText = tokens.subList(midWordIdx, tokens.size).joinToString(" ")
        val midTime = cue.startMs + (duration * midWordIdx) / tokens.size

        val first = cue.copy(
            startMs = cue.startMs,
            endMs = midTime,
            fullText = firstText,
            wordsJson = WordTiming.listToJson(generateWordTimings(firstText, cue.startMs, midTime)),
            source = "MANUAL"
        )
        val second = cue.copy(
            id = 0L,
            orderIndex = cue.orderIndex + 1,
            startMs = midTime,
            endMs = cue.endMs,
            fullText = secondText,
            wordsJson = WordTiming.listToJson(generateWordTimings(secondText, midTime, cue.endMs)),
            source = "MANUAL"
        )
        return first to second
    }

    fun mergeCues(first: CaptionCueEntity, second: CaptionCueEntity): CaptionCueEntity {
        val start = minOf(first.startMs, second.startMs)
        val end = maxOf(first.endMs, second.endMs)
        val mergedText = "${first.fullText.trim()} ${second.fullText.trim()}".trim()
        return first.copy(
            startMs = start,
            endMs = end,
            fullText = mergedText,
            wordsJson = WordTiming.listToJson(generateWordTimings(mergedText, start, end)),
            source = "MANUAL"
        )
    }

    /**
     * Remaps caption cues inside a virtual timeline when a segment's bounds are trimmed
     * so subtitles stay aligned with spoken dialogue.
     */
    fun remapCuesAfterTrim(
        cues: List<CaptionCueEntity>,
        virtualOffsetMs: Long,
        oldStartMs: Long,
        oldEndMs: Long,
        newStartMs: Long,
        newEndMs: Long
    ): List<CaptionCueEntity> {
        val oldDur = (oldEndMs - oldStartMs).coerceAtLeast(0L)
        val newDur = (newEndMs - newStartMs).coerceAtLeast(0L)
        val startDelta = newStartMs - oldStartMs
        val segEndOldVirtual = virtualOffsetMs + oldDur
        val endDelta = newDur - oldDur

        return cues.mapNotNull { cue ->
            when {
                // Before trimmed segment — untouched
                cue.endMs <= virtualOffsetMs -> cue
                // After trimmed segment — shift by duration delta
                cue.startMs >= segEndOldVirtual -> {
                    val shiftedStart = (cue.startMs + endDelta).coerceAtLeast(virtualOffsetMs + newDur)
                    val shiftedEnd = (cue.endMs + endDelta).coerceAtLeast(shiftedStart + MIN_CUE_DURATION_MS)
                    cue.copy(
                        startMs = shiftedStart,
                        endMs = shiftedEnd,
                        wordsJson = WordTiming.listToJson(generateWordTimings(cue.fullText, shiftedStart, shiftedEnd))
                    )
                }
                // Overlapping trimmed segment — shift by start trim and clamp within new window
                else -> {
                    val newCueStart = (cue.startMs - startDelta).coerceAtLeast(virtualOffsetMs)
                    val newCueEnd = (cue.endMs - startDelta).coerceAtMost(virtualOffsetMs + newDur)
                    if (newCueEnd - newCueStart < 150L) null
                    else cue.copy(
                        startMs = newCueStart,
                        endMs = newCueEnd,
                        wordsJson = WordTiming.listToJson(generateWordTimings(cue.fullText, newCueStart, newCueEnd))
                    )
                }
            }
        }.mapIndexed { idx, cue -> cue.copy(orderIndex = idx) }
    }

    /**
     * Drops cues wholly inside a deleted segment and shifts subsequent cues earlier
     * by the removed segment duration.
     */
    fun remapCuesAfterDeleteSegment(
        cues: List<CaptionCueEntity>,
        removedStartVirtualMs: Long,
        removedDurationMs: Long
    ): List<CaptionCueEntity> {
        val removedEnd = removedStartVirtualMs + removedDurationMs.coerceAtLeast(0L)
        return cues.mapNotNull { cue ->
            when {
                cue.endMs <= removedStartVirtualMs -> cue
                cue.startMs >= removedEnd -> {
                    val s = (cue.startMs - removedDurationMs).coerceAtLeast(0L)
                    val e = (cue.endMs - removedDurationMs).coerceAtLeast(s + MIN_CUE_DURATION_MS)
                    cue.copy(
                        startMs = s,
                        endMs = e,
                        wordsJson = WordTiming.listToJson(generateWordTimings(cue.fullText, s, e))
                    )
                }
                // Partially overlapping the deleted range — clamp or drop
                cue.startMs < removedStartVirtualMs -> {
                    val s = cue.startMs
                    val e = removedStartVirtualMs
                    if (e - s < 150L) null
                    else cue.copy(
                        startMs = s,
                        endMs = e,
                        wordsJson = WordTiming.listToJson(generateWordTimings(cue.fullText, s, e))
                    )
                }
                cue.endMs > removedEnd -> {
                    val s = removedStartVirtualMs
                    val e = removedStartVirtualMs + (cue.endMs - removedEnd)
                    if (e - s < 150L) null
                    else cue.copy(
                        startMs = s,
                        endMs = e,
                        wordsJson = WordTiming.listToJson(generateWordTimings(cue.fullText, s, e))
                    )
                }
                else -> null
            }
        }.mapIndexed { idx, cue -> cue.copy(orderIndex = idx) }
    }

    fun formatSrt(cues: List<CaptionCueEntity>): String {
        val sorted = cues.sortedBy { it.startMs }
        return buildString {
            sorted.forEachIndexed { idx, cue ->
                append(idx + 1)
                append('\n')
                append(formatSrtTime(cue.startMs))
                append(" --> ")
                append(formatSrtTime(cue.endMs))
                append('\n')
                append(cue.fullText.trim())
                append("\n\n")
            }
        }.trimEnd()
    }

    private fun formatSrtTime(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val hours = safe / 3_600_000L
        val minutes = (safe % 3_600_000L) / 60_000L
        val seconds = (safe % 60_000L) / 1000L
        val millis = safe % 1000L
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, minutes, seconds, millis)
    }
}
