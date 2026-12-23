package com.example.ui.screens

import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Forward5
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay5
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.local.CaptionCueEntity
import com.example.data.local.CaptionPresetEntity
import com.example.data.local.ClipEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.TimelineSegmentEntity
import com.example.data.model.AspectRatioOption
import com.example.data.model.CaptionAnimation
import com.example.data.model.CaptionFontOption
import com.example.data.model.CaptionStyle
import com.example.data.model.DeviceCapabilities
import com.example.data.model.EditEffectsSpec
import com.example.data.model.ExportProgressState
import com.example.data.model.VideoFilterPreset
import com.example.data.model.parseHexColor
import com.example.domain.CaptionUtils
import com.example.domain.TimelineEngine
import com.example.ui.theme.CanvasVoid
import com.example.ui.theme.FloatingGlassBar
import com.example.ui.theme.HairlineWhite
import com.example.ui.theme.InstrumentSerifFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.MomentraMotion
import com.example.ui.theme.OswaldFamily
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SoftCoral
import com.example.ui.theme.StatusPill
import com.example.ui.theme.SurfaceDeep
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.formatTimeMs
import com.example.ui.theme.pressScale
import com.example.ui.theme.staggeredEntrance
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private enum class EditorTab(val label: String) {
    TIMELINE("Timeline"),
    CAPTIONS("Captions"),
    STYLE("Style"),
    FX("FX & Fade"),
    CROP("Crop"),
    CLIPS("Clips");

    companion object {
        fun fromKey(key: String?): EditorTab = when (key?.uppercase()) {
            "CAPTIONS" -> CAPTIONS
            "STYLE" -> STYLE
            "FX" -> FX
            "CROP" -> CROP
            "CLIPS" -> CLIPS
            else -> TIMELINE
        }
    }
}

/**
 * Computes black fade overlay alpha (0f transparent .. 1f full black) for both
 * live Compose preview and Media3 export parity.
 */
fun computeTransitionBlackAlpha(
    positionVirtualMs: Long,
    totalDurationMs: Long,
    segmentBoundariesMs: List<Long>,
    effects: EditEffectsSpec,
    dipHalfWindowMs: Long = 125L
): Float {
    val safeTotal = totalDurationMs.coerceAtLeast(1L)
    var maxAlpha = 0f

    if (effects.fadeInMs > 0 && positionVirtualMs < effects.fadeInMs) {
        val ratio = 1f - (positionVirtualMs.toFloat() / effects.fadeInMs.toFloat())
        maxAlpha = maxOf(maxAlpha, ratio.coerceIn(0f, 1f))
    }

    if (effects.fadeOutMs > 0 && positionVirtualMs > safeTotal - effects.fadeOutMs) {
        val remaining = (safeTotal - positionVirtualMs).coerceAtLeast(0L)
        val ratio = 1f - (remaining.toFloat() / effects.fadeOutMs.toFloat())
        maxAlpha = maxOf(maxAlpha, ratio.coerceIn(0f, 1f))
    }

    if (effects.dipToBlack && dipHalfWindowMs > 0L) {
        for (boundary in segmentBoundariesMs) {
            val dist = kotlin.math.abs(positionVirtualMs - boundary)
            if (dist < dipHalfWindowMs) {
                val ratio = 1f - (dist.toFloat() / dipHalfWindowMs.toFloat())
                maxAlpha = maxOf(maxAlpha, ratio.coerceIn(0f, 1f))
            }
        }
    }

    return maxAlpha.coerceIn(0f, 1f)
}

@OptIn(UnstableApi::class)
@Composable
fun StudioEditorScreen(
    project: ProjectEntity?,
    clip: ClipEntity?,
    projectClips: List<ClipEntity>,
    segments: List<TimelineSegmentEntity>,
    cues: List<CaptionCueEntity>,
    style: CaptionStyle,
    editEffects: EditEffectsSpec,
    presets: List<CaptionPresetEntity>,
    filmstrip: List<android.graphics.Bitmap>,
    canUndo: Boolean,
    canRedo: Boolean,
    capabilities: DeviceCapabilities,
    exportState: ExportProgressState,
    defaultPrefer1080p: Boolean,
    defaultBurnCaptions: Boolean,
    showSafeZonesInitial: Boolean,
    initialTabKey: String? = null,
    openExportOnLaunch: Boolean = false,
    toastMessage: String?,
    onClearToast: () -> Unit,
    onBack: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSwitchClip: (Long) -> Unit,
    onTrimSegment: (Int, Long, Long) -> Unit,
    onSplitAtPlayhead: (Long) -> Unit,
    onDeleteSegment: (Int) -> Unit,
    onMoveSegment: (Int, Int) -> Unit,
    onAppendSegment: (Long, Long) -> Unit,
    onAddCue: (String, Long) -> Unit,
    onUpdateCue: (CaptionCueEntity, String, Long, Long) -> Unit,
    onNudgeCue: (CaptionCueEntity, Long) -> Unit,
    onSplitCue: (CaptionCueEntity) -> Unit,
    onMergeCueNext: (CaptionCueEntity) -> Unit,
    onDeleteCue: (Long) -> Unit,
    onBuildSrt: () -> String,
    onUpdateStyle: (CaptionStyle) -> Unit,
    onUpdateEditEffects: (EditEffectsSpec) -> Unit,
    onUpdateAspectAndCrop: (AspectRatioOption, Float, Float, Float) -> Unit,
    onStartExport: (Boolean, Boolean) -> Unit,
    onCancelExport: () -> Unit,
    onResetExport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var activeTab by remember(initialTabKey) { mutableStateOf(EditorTab.fromKey(initialTabKey)) }
    var showSafeZone by remember { mutableStateOf(showSafeZonesInitial) }
    var showExportSheet by remember(openExportOnLaunch) { mutableStateOf(openExportOnLaunch) }

    val totalVirtualMs = remember(segments) { TimelineEngine.totalDurationMs(segments).coerceAtLeast(500L) }
    var playheadVirtualMs by remember { mutableLongStateOf(0L) }
    var activeSegmentIdx by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(false) }

    val exoPlayer = remember(project?.sourceUri) {
        ExoPlayer.Builder(context).build().apply {
            project?.sourceUri?.let { uriStr ->
                setMediaItem(MediaItem.fromUri(Uri.parse(uriStr)))
                prepare()
            }
            repeatMode = Player.REPEAT_MODE_OFF
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Keep ExoPlayer synced to non-destructive segment list
    LaunchedEffect(isPlaying, segments) {
        while (isPlaying && segments.isNotEmpty()) {
            val currentSourceMs = exoPlayer.currentPosition
            val seg = segments.getOrNull(activeSegmentIdx)
            if (seg != null) {
                if (currentSourceMs >= seg.sourceEndMs - 40L) {
                    val nextIdx = activeSegmentIdx + 1
                    if (nextIdx < segments.size) {
                        activeSegmentIdx = nextIdx
                        exoPlayer.seekTo(segments[nextIdx].sourceStartMs)
                    } else {
                        exoPlayer.pause()
                        activeSegmentIdx = 0
                        exoPlayer.seekTo(segments.first().sourceStartMs)
                        playheadVirtualMs = 0L
                    }
                } else {
                    val prevDur = segments.take(activeSegmentIdx).sumOf { (it.sourceEndMs - it.sourceStartMs).coerceAtLeast(0L) }
                    val offset = (currentSourceMs - seg.sourceStartMs).coerceIn(0L, (seg.sourceEndMs - seg.sourceStartMs).coerceAtLeast(0L))
                    playheadVirtualMs = (prevDur + offset).coerceIn(0L, totalVirtualMs)
                }
            }
            delay(33L) // ~30 Hz smooth animated caption overlay sync
        }
    }

    fun seekVirtual(targetMs: Long) {
        val clamped = targetMs.coerceIn(0L, totalVirtualMs)
        playheadVirtualMs = clamped
        TimelineEngine.virtualToSourcePosition(segments, clamped)?.let { (idx, sourceMs) ->
            activeSegmentIdx = idx
            exoPlayer.seekTo(sourceMs)
        }
    }

    fun togglePlayPause() {
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            if (segments.isNotEmpty() && playheadVirtualMs >= totalVirtualMs - 80L) {
                seekVirtual(0L)
            } else if (segments.isNotEmpty()) {
                val seg = segments.getOrNull(activeSegmentIdx) ?: segments.first()
                if (exoPlayer.currentPosition !in seg.sourceStartMs..seg.sourceEndMs) {
                    exoPlayer.seekTo(seg.sourceStartMs)
                }
            }
            exoPlayer.play()
        }
    }

    val aspectRatioOption = AspectRatioOption.fromLabel(clip?.targetAspectRatio ?: "9:16")

    Column(modifier = modifier.fillMaxSize()) {
        // Top Studio Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    exoPlayer.pause()
                    onBack()
                },
                modifier = Modifier.testTag("editor_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = clip?.title ?: "Studio Editor",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${aspectRatioOption.label} • ${formatTimeMs(totalVirtualMs, true)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            IconButton(onClick = onUndo, enabled = canUndo, modifier = Modifier.testTag("editor_undo_button")) {
                Icon(
                    Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "Undo",
                    tint = if (canUndo) TextPrimary else TextMuted.copy(alpha = 0.4f)
                )
            }
            IconButton(onClick = onRedo, enabled = canRedo, modifier = Modifier.testTag("editor_redo_button")) {
                Icon(
                    Icons.AutoMirrored.Filled.Redo,
                    contentDescription = "Redo",
                    tint = if (canRedo) TextPrimary else TextMuted.copy(alpha = 0.4f)
                )
            }
            Spacer(Modifier.width(4.dp))
            Button(
                onClick = {
                    exoPlayer.pause()
                    onResetExport()
                    showExportSheet = true
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("editor_export_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SignalCoral,
                    contentColor = CanvasVoid
                ),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp)
            ) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.editor_export))
            }
        }

        // Toast notice
        if (toastMessage != null) {
            LaunchedEffect(toastMessage) {
                delay(2400L)
                onClearToast()
            }
            Snackbar(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                containerColor = SurfaceElevated,
                contentColor = TextPrimary
            ) {
                Text(toastMessage)
            }
        }

        // Canonical adaptive phone / tablet layout
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isWide = maxWidth >= 700.dp

            val previewBlock: @Composable (Modifier) -> Unit = { mod ->
                Column(
                    modifier = mod.padding(horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .aspectRatio(aspectRatioOption.ratio.coerceIn(0.5f, 1.85f))
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.Black)
                                .border(1.dp, HairlineWhite, RoundedCornerShape(18.dp))
                                .clickable { togglePlayPause() }
                        ) {
                            AndroidView(
                                factory = { ctx ->
                                    PlayerView(ctx).apply {
                                        useController = false
                                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                        player = exoPlayer
                                        layoutParams = FrameLayout.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT
                                        )
                                    }
                                },
                                update = { view ->
                                    if (view.player !== exoPlayer) view.player = exoPlayer
                                },
                                modifier = Modifier.fillMaxSize()
                            )

                            val segmentJoins = remember(segments) {
                                buildList {
                                    var acc = 0L
                                    for (i in 0 until segments.lastIndex) {
                                        acc += (segments[i].sourceEndMs - segments[i].sourceStartMs).coerceAtLeast(0L)
                                        add(acc)
                                    }
                                }
                            }
                            val reducedMotion = LocalReducedMotion.current
                            val targetFilterTint = when (editEffects.filterPreset) {
                                VideoFilterPreset.ORIGINAL -> Color.Transparent
                                VideoFilterPreset.CINEMA_WARM -> Color(0xFFFFA95B).copy(alpha = 0.14f)
                                VideoFilterPreset.CRISP_CONTRAST -> Color(0xFF090A0D).copy(alpha = 0.12f)
                                VideoFilterPreset.MUTED_MATTE -> Color(0xFF9EA5B1).copy(alpha = 0.18f)
                                VideoFilterPreset.NOIR_BW -> Color(0xFF808080).copy(alpha = 0.42f)
                            }
                            val animatedFilterTint by animateColorAsState(
                                targetValue = targetFilterTint,
                                animationSpec = MomentraMotion.gentleTween(reducedMotion, 260),
                                label = "preview_filter_tint"
                            )
                            if (animatedFilterTint.alpha > 0.004f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(animatedFilterTint)
                                )
                            }

                            // Live transition preview scrim (Fade-In / Fade-Out / Dip-to-Black parity)
                            val transitionAlpha = computeTransitionBlackAlpha(
                                positionVirtualMs = playheadVirtualMs,
                                totalDurationMs = totalVirtualMs,
                                segmentBoundariesMs = segmentJoins,
                                effects = editEffects
                            )
                            if (transitionAlpha > 0.01f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = transitionAlpha))
                                )
                            }

                            // Optional 9:16 creator safe-zone guide
                            if (showSafeZone) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 14.dp, vertical = 22.dp)
                                        .border(1.dp, SoftCoral.copy(alpha = 0.30f), RoundedCornerShape(8.dp))
                                )
                            }

                            // Live WYSIWYG Animated Caption Overlay
                            LiveCaptionOverlay(
                                cues = cues,
                                positionMs = playheadVirtualMs,
                                style = style,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    // Tier 1 Floating Glass Playback Transport Pill
                    FloatingGlassBar(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp),
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${formatTimeMs(playheadVirtualMs, true)} / ${formatTimeMs(totalVirtualMs, true)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary,
                                modifier = Modifier.padding(start = 4.dp)
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { seekVirtual(playheadVirtualMs - 1000L) },
                                    modifier = Modifier.testTag("editor_seek_back_1s")
                                ) {
                                    Icon(
                                        Icons.Default.Replay5,
                                        contentDescription = "Back 1 second",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { togglePlayPause() },
                                    modifier = Modifier.testTag("editor_play_pause_button")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(SignalCoral),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                            contentDescription = if (isPlaying) "Pause" else "Play",
                                            tint = CanvasVoid,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { seekVirtual(playheadVirtualMs + 1000L) },
                                    modifier = Modifier.testTag("editor_seek_fwd_1s")
                                ) {
                                    Icon(
                                        Icons.Default.Forward5,
                                        contentDescription = "Forward 1 second",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { showSafeZone = !showSafeZone },
                                    modifier = Modifier.testTag("editor_safe_zone_toggle")
                                ) {
                                    Icon(
                                        Icons.Default.GridOn,
                                        contentDescription = "Toggle safe zone guides",
                                        tint = if (showSafeZone) SoftCoral else TextMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                StatusPill(text = aspectRatioOption.label, color = SoftCoral)
                            }
                        }
                    }
                }
            }

            val inspectorBlock: @Composable (Modifier) -> Unit = { mod ->
                Column(
                    modifier = mod
                        .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                        .background(SurfaceDeep)
                        .border(1.dp, HairlineWhite, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                ) {
                    val reducedMotion = LocalReducedMotion.current
                    // Tool Rail Tabs with staggered reveal, fluid color transition & spring press feedback
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EditorTab.entries.forEachIndexed { index, tab ->
                            val selected = activeTab == tab
                            val interaction = remember { MutableInteractionSource() }
                            val colorSpec = MomentraMotion.gentleTween<Color>(reducedMotion, 200)
                            val bgColor by animateColorAsState(
                                targetValue = if (selected) SignalCoral.copy(alpha = 0.20f) else Color.Transparent,
                                animationSpec = colorSpec,
                                label = "tool_tab_bg"
                            )
                            val borderColor by animateColorAsState(
                                targetValue = if (selected) SignalCoral.copy(alpha = 0.62f) else HairlineWhite,
                                animationSpec = colorSpec,
                                label = "tool_tab_border"
                            )
                            val iconTint by animateColorAsState(
                                targetValue = if (selected) SignalCoral else TextSecondary,
                                animationSpec = colorSpec,
                                label = "tool_tab_icon"
                            )
                            val labelTint by animateColorAsState(
                                targetValue = if (selected) TextPrimary else TextSecondary,
                                animationSpec = colorSpec,
                                label = "tool_tab_label"
                            )
                            val icon = when (tab) {
                                EditorTab.TIMELINE -> Icons.Default.ContentCut
                                EditorTab.CAPTIONS -> Icons.Default.Subtitles
                                EditorTab.STYLE -> Icons.Default.Style
                                EditorTab.FX -> Icons.Default.Tune
                                EditorTab.CROP -> Icons.Default.Crop
                                EditorTab.CLIPS -> Icons.Default.MovieFilter
                            }
                            Row(
                                modifier = Modifier
                                    .height(48.dp)
                                    .staggeredEntrance(index = index, offsetXDp = 10f, offsetYDp = 0f, scaleFrom = 0.95f)
                                    .pressScale(
                                        interactionSource = interaction,
                                        pressedScale = 0.93f,
                                        selectedScaleBoost = if (selected && !reducedMotion) 1.02f else 1f
                                    )
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(bgColor)
                                    .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                                    .clickable(
                                        interactionSource = interaction,
                                        indication = androidx.compose.material3.ripple(color = SignalCoral.copy(alpha = 0.22f))
                                    ) { activeTab = tab }
                                    .padding(horizontal = 12.dp)
                                    .testTag("editor_tab_${tab.name.lowercase()}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    icon,
                                    contentDescription = null,
                                    tint = iconTint,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = labelTint,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Active Dock Content with direction-aware smooth crossfade & slide
                    AnimatedContent(
                        targetState = activeTab,
                        transitionSpec = {
                            if (reducedMotion) {
                                fadeIn(snap()) togetherWith fadeOut(snap())
                            } else {
                                val forward = targetState.ordinal >= initialState.ordinal
                                val dir = if (forward) 1 else -1
                                (fadeIn(tween(220)) + slideInHorizontally(
                                    initialOffsetX = { fullWidth -> dir * (fullWidth / 12) },
                                    animationSpec = MomentraMotion.fluidSpring(false)
                                )) togetherWith (fadeOut(tween(150)) + slideOutHorizontally(
                                    targetOffsetX = { fullWidth -> -dir * (fullWidth / 14) },
                                    animationSpec = tween(150)
                                ))
                            }
                        },
                        label = "editor_dock_content",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) { tab ->
                        when (tab) {
                            EditorTab.TIMELINE -> EditorTimelineTab(
                                segments = segments,
                                cues = cues,
                                filmstrip = filmstrip,
                                waveformCsv = project?.waveformCsv.orEmpty(),
                                sourceDurationMs = project?.durationMs ?: totalVirtualMs,
                                playheadVirtualMs = playheadVirtualMs,
                                totalVirtualMs = totalVirtualMs,
                                onSeek = { seekVirtual(it) },
                                onTrimSegment = onTrimSegment,
                                onSplitAtPlayhead = { onSplitAtPlayhead(playheadVirtualMs) },
                                onDeleteSegment = onDeleteSegment,
                                onMoveSegment = onMoveSegment,
                                onAppendSegment = onAppendSegment
                            )
                            EditorTab.CAPTIONS -> EditorCaptionsTab(
                                cues = cues,
                                playheadVirtualMs = playheadVirtualMs,
                                onSeek = { seekVirtual(it) },
                                onAddCue = { text -> onAddCue(text, playheadVirtualMs) },
                                onUpdateCue = onUpdateCue,
                                onNudgeCue = onNudgeCue,
                                onSplitCue = onSplitCue,
                                onMergeCueNext = onMergeCueNext,
                                onDeleteCue = onDeleteCue,
                                onBuildSrt = onBuildSrt
                            )
                            EditorTab.STYLE -> EditorStyleTab(
                                style = style,
                                presets = presets,
                                onUpdateStyle = onUpdateStyle
                            )
                            EditorTab.FX -> EditorFxTab(
                                effects = editEffects,
                                segmentCount = segments.size,
                                onUpdateEffects = onUpdateEditEffects
                            )
                            EditorTab.CROP -> EditorCropTab(
                                currentRatio = aspectRatioOption,
                                sourceWidth = project?.width ?: 1080,
                                sourceHeight = project?.height ?: 1920,
                                onApplyAspectAndCrop = onUpdateAspectAndCrop
                            )
                            EditorTab.CLIPS -> EditorClipsTab(
                                clips = projectClips,
                                currentClipId = clip?.id ?: -1L,
                                onSwitchClip = { targetId ->
                                    exoPlayer.pause()
                                    onSwitchClip(targetId)
                                }
                            )
                        }
                    }
                }
            }

            if (isWide) {
                Row(modifier = Modifier.fillMaxSize()) {
                    previewBlock(Modifier.weight(0.50f).fillMaxHeight())
                    inspectorBlock(Modifier.weight(0.50f).fillMaxHeight())
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    previewBlock(Modifier.weight(0.46f).fillMaxWidth())
                    inspectorBlock(Modifier.weight(0.54f).fillMaxWidth())
                }
            }
        }
    }

    if (showExportSheet) {
        ExportBottomSheet(
            clipTitle = clip?.title ?: "Moment",
            aspectRatio = aspectRatioOption,
            durationMs = totalVirtualMs,
            cueCount = cues.size,
            capabilities = capabilities,
            exportState = exportState,
            defaultPrefer1080p = defaultPrefer1080p,
            defaultBurnCaptions = defaultBurnCaptions,
            onStartExport = onStartExport,
            onCancelExport = onCancelExport,
            onDismiss = {
                if (!exportState.isExporting) {
                    showExportSheet = false
                    onResetExport()
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveCaptionOverlay(
    cues: List<CaptionCueEntity>,
    positionMs: Long,
    style: CaptionStyle,
    modifier: Modifier = Modifier
) {
    val activeCue = CaptionUtils.findActiveCue(cues, positionMs) ?: return
    val words = CaptionUtils.getOrInterpolateWords(activeCue)
    val activeWordIdx = CaptionUtils.findActiveWordIndex(words, positionMs)
    val elapsed = (positionMs - activeCue.startMs).coerceAtLeast(0L)
    val reducedMotion = LocalReducedMotion.current

    val fadeAlpha by animateFloatAsState(
        targetValue = if (style.animation == CaptionAnimation.FADE) (elapsed / 200f).coerceIn(0.25f, 1f) else 1f,
        animationSpec = if (reducedMotion) snap() else spring(),
        label = "cap_fade"
    )
    val slideY = if (style.animation == CaptionAnimation.SLIDE_UP && !reducedMotion) {
        ((1f - (elapsed / 220f).coerceIn(0f, 1f)) * 18f).roundToInt()
    } else 0

    val fontFamily = when (CaptionFontOption.fromKey(style.fontKey)) {
        CaptionFontOption.SERIF -> InstrumentSerifFamily
        CaptionFontOption.DISPLAY -> OswaldFamily
        CaptionFontOption.MONO -> JetBrainsMonoFamily
        CaptionFontOption.SANS -> PlusJakartaSansFamily
    }
    val baseColor = parseHexColor(style.textColorHex, TextPrimary)
    val highlightColor = parseHexColor(style.highlightColorHex, SignalCoral)
    val strokeColor = parseHexColor(style.strokeColorHex, CanvasVoid)
    val boxColor = parseHexColor(style.boxColorHex, CanvasVoid).copy(alpha = style.boxAlpha)

    BoxWithConstraints(modifier = modifier) {
        val yFraction = style.verticalPositionFraction.coerceIn(0.12f, 0.88f)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(top = maxHeight * (yFraction - 0.08f).coerceAtLeast(0.05f), start = 14.dp, end = 14.dp)
                .offset { IntOffset(0, slideY) }
                .alpha(fadeAlpha),
            contentAlignment = Alignment.Center
        ) {
            FlowRow(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(boxColor)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                words.forEachIndexed { idx, w ->
                    val isActive = idx == activeWordIdx &&
                        (style.animation == CaptionAnimation.KARAOKE_GLOW || style.animation == CaptionAnimation.POP)
                    val popScale by animateFloatAsState(
                        targetValue = if (isActive && style.animation == CaptionAnimation.POP && !reducedMotion) 1.12f else 1f,
                        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.6f, stiffness = 550f),
                        label = "word_pop"
                    )
                    Text(
                        text = if (style.uppercase) w.word.uppercase() else w.word,
                        style = TextStyle(
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = (style.fontSizeSp * 0.68f).coerceIn(12f, 24f).sp,
                            color = if (isActive) highlightColor else baseColor,
                            shadow = if (style.strokeWidthDp > 0.5f) {
                                Shadow(color = strokeColor, blurRadius = style.strokeWidthDp * 1.4f)
                            } else null
                        ),
                        modifier = Modifier.scale(popScale)
                    )
                }
            }
        }
    }
}
