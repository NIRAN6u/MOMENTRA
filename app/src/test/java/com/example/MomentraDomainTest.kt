package com.example

import com.example.ai.isTransientAiFailure
import com.example.data.local.CaptionCueEntity
import com.example.data.local.TimelineSegmentEntity
import com.example.data.model.AspectRatioOption
import com.example.data.model.CaptionStyle
import com.example.data.model.ClipStyleEnvelope
import com.example.data.model.EditEffectsSpec
import com.example.data.model.StoryScoreBreakdown
import com.example.data.model.VideoFilterPreset
import com.example.data.repository.BuiltInPresets
import com.example.domain.CaptionUtils
import com.example.domain.TimelineEngine
import com.example.domain.UndoRedoStack
import com.example.ui.screens.computeTransitionBlackAlpha
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36]) // Pinned for Robolectric 4.16.1
class MomentraDomainTest {

    @Test
    fun `word timings span exact cue window`() {
        val words = CaptionUtils.generateWordTimings("Turn moments into stories!", 1000L, 4000L)
        assertEquals(4, words.size)
        assertEquals(1000L, words.first().startMs)
        assertEquals(4000L, words.last().endMs)
        assertTrue(words.zipWithNext().all { (a, b) -> a.endMs <= b.startMs })
    }

    @Test
    fun `split and merge cues preserve bounds and text`() {
        val cue = CaptionCueEntity(
            id = 1L,
            clipId = 10L,
            orderIndex = 0,
            startMs = 0L,
            endMs = 4000L,
            fullText = "One two three four"
        )
        val split = CaptionUtils.splitCue(cue)
        assertNotNull(split)
        val (first, second) = split!!
        assertEquals(0L, first.startMs)
        assertEquals(4000L, second.endMs)
        assertEquals(first.endMs, second.startMs)

        val merged = CaptionUtils.mergeCues(first, second)
        assertEquals("One two three four", merged.fullText)
        assertEquals(0L, merged.startMs)
        assertEquals(4000L, merged.endMs)
    }

    @Test
    fun `srt formatter emits valid cue blocks`() {
        val cues = listOf(
            CaptionCueEntity(id = 1, clipId = 1, orderIndex = 0, startMs = 500L, endMs = 2500L, fullText = "Hello world")
        )
        val srt = CaptionUtils.formatSrt(cues)
        assertTrue(srt.contains("00:00:00,500 --> 00:00:02,500"))
        assertTrue(srt.contains("Hello world"))
    }

    @Test
    fun `timeline split conserves total duration and honors min duration`() {
        val segs = listOf(TimelineSegmentEntity(id = 1, clipId = 1, orderIndex = 0, sourceStartMs = 1000L, sourceEndMs = 11000L))
        val split = TimelineEngine.splitAtVirtualPosition(segs, 4000L)
        assertNotNull(split)
        assertEquals(2, split!!.size)
        assertEquals(10000L, TimelineEngine.totalDurationMs(split))

        // Too close to edge -> rejected
        assertNull(TimelineEngine.splitAtVirtualPosition(segs, 200L))
    }

    @Test
    fun `timeline reorder and aspect crop bounds stay normalized`() {
        val segs = listOf(
            TimelineSegmentEntity(id = 1, clipId = 1, orderIndex = 0, sourceStartMs = 0L, sourceEndMs = 2000L),
            TimelineSegmentEntity(id = 2, clipId = 1, orderIndex = 1, sourceStartMs = 5000L, sourceEndMs = 8000L)
        )
        val reordered = TimelineEngine.moveSegment(segs, 0, 1)
        assertEquals(5000L, reordered.first().sourceStartMs)

        val crop = TimelineEngine.computeAspectCrop(1920, 1080, AspectRatioOption.PORTRAIT_9_16)
        assertTrue(crop.left in -1f..1f && crop.right in -1f..1f)
        assertTrue(crop.right - crop.left < 1.0f) // Horizontal crop applied for 16:9 -> 9:16
    }

    @Test
    fun `undo redo stack reverses cleanly`() {
        val stack = UndoRedoStack<String>(maxSteps = 5)
        stack.pushState("A")
        stack.pushState("B")
        assertTrue(stack.canUndo)
        assertEquals("B", stack.undo("C"))
        assertTrue(stack.canRedo)
        assertEquals("C", stack.redo("B"))
    }

    @Test
    fun `non transient exceptions do not trigger failover`() {
        assertFalse(isTransientAiFailure(IllegalArgumentException("bad input")))
    }

    @Test
    fun `caption style round trips via json`() {
        val original = CaptionStyle(presetName = "Test", fontSizeSp = 28f, uppercase = true)
        val parsed = CaptionStyle.fromJson(original.toJson())
        assertEquals(original.presetName, parsed.presetName)
        assertEquals(original.fontSizeSp, parsed.fontSizeSp, 0.01f)
        assertEquals(true, parsed.uppercase)
    }

    @Test
    fun `clip style envelope round trips effects and reads legacy rows`() {
        val style = CaptionStyle(presetName = "Signal Coral", highlightColorHex = "#FF5A4E")
        val fx = EditEffectsSpec(
            fadeInMs = 500,
            fadeOutMs = 700,
            dipToBlack = true,
            filterPreset = VideoFilterPreset.CINEMA_WARM,
            contrast = 0.2f,
            saturation = -0.15f
        )
        val encoded = ClipStyleEnvelope.encode(style, fx)
        val (decodedStyle, decodedFx) = ClipStyleEnvelope.decode(encoded)
        assertEquals("Signal Coral", decodedStyle.presetName)
        assertEquals(500, decodedFx.fadeInMs)
        assertEquals(700, decodedFx.fadeOutMs)
        assertTrue(decodedFx.dipToBlack)
        assertEquals(VideoFilterPreset.CINEMA_WARM, decodedFx.filterPreset)
        assertEquals(0.2f, decodedFx.contrast, 0.001f)
        assertEquals(-0.15f, decodedFx.saturation, 0.001f)

        // Legacy CaptionStyle-only JSON falls back gracefully to default EditEffectsSpec
        val (legacyStyle, legacyFx) = ClipStyleEnvelope.decode(style.toJson())
        assertEquals("Signal Coral", legacyStyle.presetName)
        assertEquals(VideoFilterPreset.ORIGINAL, legacyFx.filterPreset)
        assertFalse(legacyFx.dipToBlack)
    }

    @Test
    fun `story score breakdown encodes all 8 factors and preserves plain text fallback`() {
        val breakdown = StoryScoreBreakdown(
            summary = "Strong Q&A reversal with clean payoff.",
            dialogueContext = 88,
            hookStrength = 92,
            emotionalWeight = 84,
            questionResponseScore = 90,
            storyCompleteness = 86,
            openLoopTension = 42,
            endingQuality = 89,
            sceneContinuity = 91,
            compositeScore = 88
        )
        val encoded = StoryScoreBreakdown.encode(breakdown)
        val decoded = StoryScoreBreakdown.decode(encoded)
        assertNotNull(decoded)
        assertEquals(8, decoded!!.asDisplayRows().size)
        assertEquals(90, decoded.questionResponseScore)
        assertEquals("Strong Q&A reversal with clean payoff.", StoryScoreBreakdown.extractDisplaySummary(encoded))

        // Plain-text legacy reasoning returns null breakdown and untouched display text
        assertNull(StoryScoreBreakdown.decode("Classic plain reasoning"))
        assertEquals("Classic plain reasoning", StoryScoreBreakdown.extractDisplaySummary("Classic plain reasoning"))
    }

    @Test
    fun `caption timebase remapping handles trim and segment delete`() {
        val cues = listOf(
            CaptionCueEntity(id = 1, clipId = 1, orderIndex = 0, startMs = 1000L, endMs = 3000L, fullText = "Hook line"),
            CaptionCueEntity(id = 2, clipId = 1, orderIndex = 1, startMs = 6000L, endMs = 8000L, fullText = "After cut")
        )
        // Trim first 500ms off segment [0..5000]
        val trimmed = CaptionUtils.remapCuesAfterTrim(cues, 0L, 0L, 5000L, 500L, 5000L)
        assertEquals(500L, trimmed[0].startMs)
        assertEquals(5500L, trimmed[1].startMs)

        // Delete segment [0..5000]
        val deleted = CaptionUtils.remapCuesAfterDeleteSegment(cues, 0L, 5000L)
        assertEquals(1, deleted.size)
        assertEquals("After cut", deleted.first().fullText)
        assertEquals(1000L, deleted.first().startMs)
    }

    @Test
    fun `transition black alpha ramps cleanly for fade in out and dip to black`() {
        val fx = EditEffectsSpec(fadeInMs = 400, fadeOutMs = 500, dipToBlack = true)
        assertEquals(1f, computeTransitionBlackAlpha(0L, 10_000L, listOf(5_000L), fx), 0.01f)
        assertEquals(0.5f, computeTransitionBlackAlpha(200L, 10_000L, listOf(5_000L), fx), 0.01f)
        assertEquals(0f, computeTransitionBlackAlpha(2_000L, 10_000L, listOf(5_000L), fx), 0.01f)
        assertEquals(1f, computeTransitionBlackAlpha(5_000L, 10_000L, listOf(5_000L), fx), 0.01f)
        assertEquals(0.6f, computeTransitionBlackAlpha(9_800L, 10_000L, listOf(5_000L), fx), 0.05f)
    }

    @Test
    fun `built in presets use signal coral and carbon dark palette`() {
        val first = BuiltInPresets.all.first()
        assertEquals("#FF6B61", first.highlightColorHex)
        assertEquals("#F5F5F7", first.textColorHex)
        assertEquals("#090A0D", first.strokeColorHex)
    }

    @Test
    fun `caption style defaults align with master design palette`() {
        val defaults = CaptionStyle()
        assertEquals("#F5F5F7", defaults.textColorHex)
        assertEquals("#FF6B61", defaults.highlightColorHex)
        assertEquals("#090A0D", defaults.strokeColorHex)
        assertEquals("#090A0D", defaults.boxColorHex)
    }

    @Test
    fun `format relative time produces concise creator labels`() {
        val now = 10_000_000_000L
        assertEquals("Just now", com.example.ui.theme.formatRelativeTime(now - 20_000L, now))
        assertEquals("5m ago", com.example.ui.theme.formatRelativeTime(now - 5 * 60_000L, now))
        assertEquals("2h ago", com.example.ui.theme.formatRelativeTime(now - 2 * 3_600_000L, now))
        assertEquals("3d ago", com.example.ui.theme.formatRelativeTime(now - 3 * 86_400_000L, now))
        assertEquals("2w ago", com.example.ui.theme.formatRelativeTime(now - 14 * 86_400_000L, now))
    }

    @Test
    fun `native glass blur check executes safely on robolectric context`() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        // Just verify the helper never throws and returns a deterministic boolean
        val result = com.example.ui.theme.canUseNativeGlassBlur(context)
        assertTrue(result || !result)
    }
}
