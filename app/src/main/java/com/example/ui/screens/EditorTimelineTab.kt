package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.times
import com.example.data.local.CaptionCueEntity
import com.example.data.local.TimelineSegmentEntity
import com.example.ui.theme.CanvasVoid
import com.example.ui.theme.GlassBentoCard
import com.example.ui.theme.HairlineStrong
import com.example.ui.theme.HairlineWhite
import com.example.ui.theme.MutedCoral
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SoftCoral
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.formatTimeMs
import kotlin.math.roundToInt

@Composable
fun EditorTimelineTab(
    segments: List<TimelineSegmentEntity>,
    cues: List<CaptionCueEntity>,
    filmstrip: List<Bitmap>,
    waveformCsv: String,
    sourceDurationMs: Long,
    playheadVirtualMs: Long,
    totalVirtualMs: Long,
    onSeek: (Long) -> Unit,
    onTrimSegment: (Int, Long, Long) -> Unit,
    onSplitAtPlayhead: () -> Unit,
    onDeleteSegment: (Int) -> Unit,
    onMoveSegment: (Int, Int) -> Unit,
    onAppendSegment: (Long, Long) -> Unit
) {
    val waveform = remember(waveformCsv) {
        waveformCsv.split(',').mapNotNull { it.toFloatOrNull() }
    }
    val safeTotal = totalVirtualMs.coerceAtLeast(500L)
    val safeSource = sourceDurationMs.coerceAtLeast(1000L)
    val density = LocalDensity.current
    val hScroll = rememberScrollState()

    val segmentVirtualStarts = remember(segments) {
        buildList {
            var acc = 0L
            segments.forEach { seg ->
                add(acc)
                acc += (seg.sourceEndMs - seg.sourceStartMs).coerceAtLeast(0L)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Scrollable 3-track Multitrack Timeline (V1 / A1 / CC)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("MULTITRACK TIMELINE", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    Text(
                        text = "${segments.size} cut${if (segments.size == 1) "" else "s"} • ${cues.size} cue${if (cues.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SoftCoral
                    )
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(CanvasVoid)
                        .border(1.dp, HairlineWhite, RoundedCornerShape(14.dp))
                        .padding(vertical = 8.dp)
                ) {
                    val trackLabelW = 30.dp
                    val viewportW = (maxWidth - trackLabelW - 8.dp).coerceAtLeast(220.dp)
                    val trackContentW = maxOf(viewportW, ((safeTotal / 1000f) * 26f).dp).coerceAtMost(2400.dp)
                    val pxPerMs = with(density) { trackContentW.toPx() / safeTotal.toFloat() }
                    val headX = ((playheadVirtualMs.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f) * with(density) { trackContentW.toPx() })

                    Row(modifier = Modifier.fillMaxWidth()) {
                        // Pinned left track headers (V1 / A1 / CC)
                        Column(
                            modifier = Modifier
                                .width(trackLabelW)
                                .padding(start = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Spacer(Modifier.height(14.dp))
                            TrackLabelBadge("V1", SignalCoral, 48.dp)
                            TrackLabelBadge("A1", SoftCoral, 32.dp)
                            TrackLabelBadge("CC", TextSecondary, 28.dp)
                        }

                        // Horizontally scrollable multitrack lanes
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(hScroll)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(trackContentW)
                                    .padding(end = 8.dp)
                                    .pointerInput(safeTotal, pxPerMs) {
                                        detectTapGestures { offset ->
                                            val targetMs = (offset.x / pxPerMs).toLong().coerceIn(0L, safeTotal)
                                            onSeek(targetMs)
                                        }
                                    }
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    // Timecode ruler ticks
                                    Canvas(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(14.dp)
                                    ) {
                                        val stepSec = when {
                                            safeTotal > 120_000L -> 10
                                            safeTotal > 45_000L -> 5
                                            else -> 2
                                        }
                                        val stepMs = stepSec * 1000L
                                        var t = 0L
                                        while (t <= safeTotal) {
                                            val x = (t.toFloat() / safeTotal.toFloat()) * size.width
                                            drawLine(
                                                color = HairlineStrong,
                                                start = Offset(x, size.height * 0.35f),
                                                end = Offset(x, size.height),
                                                strokeWidth = 1.dp.toPx()
                                            )
                                            t += stepMs
                                        }
                                    }

                                    // V1: Video Filmstrip Segments with draggable coral trim handles
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("timeline_v1_track"),
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        segments.forEachIndexed { idx, seg ->
                                            val segDur = (seg.sourceEndMs - seg.sourceStartMs).coerceAtLeast(500L)
                                            val segW = (trackContentW * (segDur.toFloat() / safeTotal.toFloat())).coerceAtLeast(44.dp)
                                            var dragStartDx by remember(seg.id, seg.sourceStartMs) { mutableFloatStateOf(0f) }
                                            var dragEndDx by remember(seg.id, seg.sourceEndMs) { mutableFloatStateOf(0f) }

                                            Box(
                                                modifier = Modifier
                                                    .width(segW)
                                                    .fillMaxHeight()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(SurfaceElevated)
                                                    .border(1.dp, SignalCoral.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                            ) {
                                                if (filmstrip.isNotEmpty()) {
                                                    val slices = filmstrip.take(maxOf(1, (segW.value / 48f).roundToInt()).coerceAtMost(filmstrip.size))
                                                    Row(modifier = Modifier.fillMaxSize()) {
                                                        slices.forEach { bmp ->
                                                            if (!bmp.isRecycled) {
                                                                Image(
                                                                    bitmap = bmp.asImageBitmap(),
                                                                    contentDescription = null,
                                                                    contentScale = ContentScale.Crop,
                                                                    modifier = Modifier
                                                                        .weight(1f)
                                                                        .fillMaxSize()
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                                // Segment index chip
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopStart)
                                                        .padding(start = 10.dp, top = 3.dp)
                                                        .clip(RoundedCornerShape(4.dp))
                                                        .background(CanvasVoid.copy(alpha = 0.78f))
                                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                                ) {
                                                    Text("S${idx + 1}", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                                                }

                                                // Left draggable trim handle
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.CenterStart)
                                                        .width(14.dp)
                                                        .fillMaxHeight()
                                                        .background(SignalCoral.copy(alpha = 0.90f))
                                                        .pointerInput(idx, seg.sourceStartMs, seg.sourceEndMs, pxPerMs) {
                                                            detectHorizontalDragGestures(
                                                                onDragStart = { dragStartDx = 0f },
                                                                onHorizontalDrag = { _, amount -> dragStartDx += amount },
                                                                onDragEnd = {
                                                                    val deltaMs = (dragStartDx / pxPerMs).toLong()
                                                                    val newStart = (seg.sourceStartMs + deltaMs).coerceIn(0L, (seg.sourceEndMs - 500L).coerceAtLeast(0L))
                                                                    if (newStart != seg.sourceStartMs) {
                                                                        onTrimSegment(idx, newStart, seg.sourceEndMs)
                                                                    }
                                                                    dragStartDx = 0f
                                                                },
                                                                onDragCancel = { dragStartDx = 0f }
                                                            )
                                                        },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(width = 2.dp, height = 16.dp)
                                                            .clip(CircleShape)
                                                            .background(CanvasVoid)
                                                    )
                                                }

                                                // Right draggable trim handle
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.CenterEnd)
                                                        .width(14.dp)
                                                        .fillMaxHeight()
                                                        .background(SignalCoral.copy(alpha = 0.90f))
                                                        .pointerInput(idx, seg.sourceStartMs, seg.sourceEndMs, pxPerMs) {
                                                            detectHorizontalDragGestures(
                                                                onDragStart = { dragEndDx = 0f },
                                                                onHorizontalDrag = { _, amount -> dragEndDx += amount },
                                                                onDragEnd = {
                                                                    val deltaMs = (dragEndDx / pxPerMs).toLong()
                                                                    val newEnd = (seg.sourceEndMs + deltaMs).coerceIn(seg.sourceStartMs + 500L, safeSource)
                                                                    if (newEnd != seg.sourceEndMs) {
                                                                        onTrimSegment(idx, seg.sourceStartMs, newEnd)
                                                                    }
                                                                    dragEndDx = 0f
                                                                },
                                                                onDragCancel = { dragEndDx = 0f }
                                                            )
                                                        },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(width = 2.dp, height = 16.dp)
                                                            .clip(CircleShape)
                                                            .background(CanvasVoid)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // A1: Audio RMS Waveform Track
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(32.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(SurfaceElevated.copy(alpha = 0.65f))
                                            .border(1.dp, HairlineWhite, RoundedCornerShape(8.dp))
                                            .testTag("timeline_a1_track")
                                    ) {
                                        Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp)) {
                                            if (waveform.isNotEmpty()) {
                                                val step = size.width / waveform.size
                                                waveform.forEachIndexed { i, amp ->
                                                    val h = (amp * size.height * 0.78f).coerceAtLeast(3f)
                                                    val x = i * step + step / 2f
                                                    drawLine(
                                                        color = SoftCoral.copy(alpha = 0.80f),
                                                        start = Offset(x, size.height / 2f - h / 2f),
                                                        end = Offset(x, size.height / 2f + h / 2f),
                                                        strokeWidth = (step * 0.55f).coerceAtLeast(2f),
                                                        cap = StrokeCap.Round
                                                    )
                                                }
                                            } else {
                                                drawLine(
                                                    color = HairlineStrong,
                                                    start = Offset(0f, size.height / 2f),
                                                    end = Offset(size.width, size.height / 2f),
                                                    strokeWidth = 1.dp.toPx()
                                                )
                                            }
                                        }
                                    }

                                    // CC: Caption Cue Pill Blocks (tap to seek directly to cue)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(28.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(SurfaceElevated.copy(alpha = 0.45f))
                                            .border(1.dp, HairlineWhite, RoundedCornerShape(8.dp))
                                            .testTag("timeline_cc_track")
                                    ) {
                                        if (cues.isEmpty()) {
                                            Text(
                                                text = "No caption cues yet",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextMuted,
                                                modifier = Modifier
                                                    .align(Alignment.CenterStart)
                                                    .padding(horizontal = 8.dp)
                                            )
                                        } else {
                                            cues.forEach { cue ->
                                                val xOffsetDp = (cue.startMs.toFloat() / safeTotal.toFloat()).coerceIn(0f, 0.98f) * trackContentW
                                                val cueDur = (cue.endMs - cue.startMs).coerceAtLeast(300L)
                                                val cueWDp = ((cueDur.toFloat() / safeTotal.toFloat()) * trackContentW).coerceAtLeast(34.dp)
                                                val isActive = playheadVirtualMs in cue.startMs..cue.endMs
                                                Box(
                                                    modifier = Modifier
                                                        .offset(x = xOffsetDp, y = 3.dp)
                                                        .width(cueWDp)
                                                        .height(22.dp)
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(
                                                            if (isActive) SignalCoral else Color(0xFF282D3A)
                                                        )
                                                        .border(
                                                            1.dp,
                                                            if (isActive) TextPrimary.copy(alpha = 0.6f) else HairlineStrong,
                                                            RoundedCornerShape(6.dp)
                                                        )
                                                        .clickable { onSeek(cue.startMs) }
                                                        .padding(horizontal = 5.dp),
                                                    contentAlignment = Alignment.CenterStart
                                                ) {
                                                    Text(
                                                        text = cue.fullText,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (isActive) CanvasVoid else TextPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Shared Signal Coral Playhead Line spanning V1 + A1 + CC
                                Box(
                                    modifier = Modifier
                                        .offset { IntOffset((headX - 1.5f).roundToInt(), 0) }
                                        .width(2.5.dp)
                                        .height(134.dp)
                                        .background(SignalCoral)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .offset(x = (-2.75).dp, y = (-1).dp)
                                            .clip(CircleShape)
                                            .background(SignalCoral)
                                    )
                                }
                            }
                        }
                    }
                }

                // Precision scrub slider underneath multitrack strip
                Slider(
                    value = playheadVirtualMs.toFloat().coerceIn(0f, safeTotal.toFloat()),
                    onValueChange = { onSeek(it.toLong()) },
                    valueRange = 0f..safeTotal.toFloat(),
                    modifier = Modifier.testTag("timeline_scrubber_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = TextPrimary,
                        activeTrackColor = SignalCoral,
                        inactiveTrackColor = HairlineWhite
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onSplitAtPlayhead,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("timeline_split_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SignalCoral.copy(alpha = 0.20f),
                            contentColor = SignalCoral
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.ContentCut, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Split Here")
                    }
                    OutlinedButton(
                        onClick = {
                            val tail = (safeSource / 4L).coerceAtMost(safeSource - 1000L).coerceAtLeast(0L)
                            onAppendSegment(tail, minOf(tail + 10_000L, safeSource))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("timeline_append_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Merge Cut", color = TextPrimary, maxLines = 1)
                    }
                }
            }
        }

        // Precision RangeSlider Segment Cards
        itemsIndexed(segments, key = { idx, seg -> "${seg.id}_$idx" }) { idx, seg ->
            var range by remember(seg.id, seg.sourceStartMs, seg.sourceEndMs) {
                mutableStateOf(
                    seg.sourceStartMs.toFloat().coerceIn(0f, safeSource.toFloat())..
                        seg.sourceEndMs.toFloat().coerceIn(500f, safeSource.toFloat())
                )
            }
            val virtualStart = segmentVirtualStarts.getOrElse(idx) { 0L }
            GlassBentoCard(contentPadding = PaddingValues(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onSeek(virtualStart) }
                        ) {
                            Text(
                                text = "Segment ${idx + 1}",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "${formatTimeMs(range.start.toLong(), true)} → ${formatTimeMs(range.endInclusive.toLong(), true)}  (${formatTimeMs((range.endInclusive - range.start).toLong(), true)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = SoftCoral
                            )
                        }
                        Row {
                            IconButton(
                                onClick = { onMoveSegment(idx, idx - 1) },
                                enabled = idx > 0,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Move segment earlier",
                                    tint = if (idx > 0) TextPrimary else TextMuted.copy(alpha = 0.35f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onMoveSegment(idx, idx + 1) },
                                enabled = idx < segments.lastIndex,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Move segment later",
                                    tint = if (idx < segments.lastIndex) TextPrimary else TextMuted.copy(alpha = 0.35f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onDeleteSegment(idx) },
                                enabled = segments.size > 1,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Remove segment",
                                    tint = if (segments.size > 1) MutedCoral else TextMuted.copy(alpha = 0.35f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    RangeSlider(
                        value = range,
                        onValueChange = { updated ->
                            if (updated.endInclusive - updated.start >= 500f) {
                                range = updated
                            }
                        },
                        onValueChangeFinished = {
                            onTrimSegment(idx, range.start.toLong(), range.endInclusive.toLong())
                        },
                        valueRange = 0f..safeSource.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = SoftCoral,
                            activeTrackColor = SignalCoral,
                            inactiveTrackColor = HairlineWhite
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackLabelBadge(label: String, tint: Color, height: androidx.compose.ui.unit.Dp) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(6.dp))
            .background(SurfaceElevated.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint
        )
    }
}
