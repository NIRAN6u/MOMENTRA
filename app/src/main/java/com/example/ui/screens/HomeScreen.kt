package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ExportEntity
import com.example.data.local.ProjectEntity
import com.example.data.model.AnalysisStageState
import com.example.data.model.AnalysisStatus
import com.example.data.model.AspectRatioOption
import com.example.data.model.DeviceCapabilities
import com.example.data.model.ExportStatus
import com.example.data.model.StoryPreference
import com.example.ui.theme.AmberCaution
import com.example.ui.theme.CanvasVoid
import com.example.ui.theme.GlassBentoCard
import com.example.ui.theme.GlassIconBadge
import com.example.ui.theme.HairlineWhite
import com.example.ui.theme.MintSignal
import com.example.ui.theme.MutedCoral
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SoftCoral
import com.example.ui.theme.StatusPill
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.formatBytes
import com.example.ui.theme.formatRelativeTime
import com.example.ui.theme.formatTimeMs
import com.example.ui.viewmodel.ImportSetupState
import java.io.File

@Composable
fun HomeScreen(
    projects: List<ProjectEntity>,
    exports: List<ExportEntity>,
    totalClips: Int,
    analysisStage: AnalysisStageState,
    isOnline: Boolean,
    capabilities: DeviceCapabilities,
    defaultStoryPref: StoryPreference,
    defaultAspectRatio: AspectRatioOption,
    importState: ImportSetupState,
    onPickVideo: () -> Unit,
    onOpenProject: (Long) -> Unit,
    onOpenAiStudioTab: () -> Unit,
    onOpenProjectsTab: () -> Unit,
    onOpenExportsHistory: () -> Unit,
    onQuickTool: (String) -> Unit,
    onDismissImport: () -> Unit,
    onConfirmImport: (String, StoryPreference, AspectRatioOption, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val completedExports = remember(exports) { exports.count { it.status == ExportStatus.COMPLETED.name } }
    val analyzedCount = remember(projects) { projects.count { it.analysisStatus == AnalysisStatus.COMPLETE.name } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 860.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 118.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Editorial header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.displayMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = stringResource(R.string.tagline),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
                StatusPill(
                    text = if (isOnline) "AI READY" else "LOCAL",
                    color = if (isOnline) MintSignal else AmberCaution,
                    icon = if (isOnline) Icons.Default.AutoAwesome else Icons.Default.CloudOff
                )
            }
        }

        // SECTION A: HERO PANEL
        item {
            GlassBentoCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .testTag("hero_import_card"),
                shape = RoundedCornerShape(22.dp),
                accentTopGlow = SignalCoral,
                elevated = true,
                onClick = onPickVideo,
                contentPadding = PaddingValues(0.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.img_hero_coral),
                    contentDescription = "MOMENTRA cinematic editing studio backdrop",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    CanvasVoid.copy(alpha = 0.94f),
                                    CanvasVoid.copy(alpha = 0.70f),
                                    CanvasVoid.copy(alpha = 0.14f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            text = "UP TO 10 MIN • CHUNKED",
                            color = SoftCoral
                        )
                        StatusPill(
                            text = "${capabilities.recommendedResolutionLabel} / 30",
                            color = TextPrimary.copy(alpha = 0.85f)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Craft story-first clips",
                            style = MaterialTheme.typography.headlineLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "Import footage, detect hooks, build Open-Loop cuts, and render animated captions locally.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            modifier = Modifier.fillMaxWidth(0.86f)
                        )
                        Spacer(Modifier.height(2.dp))
                        Button(
                            onClick = onPickVideo,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("import_video_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SignalCoral,
                                contentColor = CanvasVoid
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Create Project",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }

        // SECTION B: ASYMMETRIC AI AUTOCLIP PANEL (1.35f) + STATUS MINI (0.65f)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlassBentoCard(
                    modifier = Modifier
                        .weight(1.35f)
                        .fillMaxHeight()
                        .testTag("bento_ai_autoclip_card"),
                    accentTopGlow = SignalCoral,
                    elevated = true,
                    onClick = onOpenAiStudioTab,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GlassIconBadge(Icons.Default.AutoAwesome, SignalCoral, 34.dp)
                            StatusPill(
                                text = if (analysisStage.isRunning) "SCANNING" else "$analyzedCount SCANNED",
                                color = if (analysisStage.isRunning) SignalCoral else MintSignal
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "AI AutoClip",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                            Text(
                                text = "Highlight detection, scene continuity & 8-factor hooks.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Open AI Studio",
                                style = MaterialTheme.typography.labelLarge,
                                color = SignalCoral
                            )
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Open AI Studio",
                                tint = SignalCoral,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                GlassBentoCard(
                    modifier = Modifier
                        .weight(0.65f)
                        .fillMaxHeight()
                        .testTag("bento_studio_status_mini"),
                    onClick = onOpenProjectsTab,
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.Memory, contentDescription = null, tint = SoftCoral, modifier = Modifier.size(18.dp))
                            Text(
                                text = "${capabilities.availableRamMb}M",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "$totalClips",
                                style = MaterialTheme.typography.headlineLarge,
                                color = TextPrimary
                            )
                            Text(
                                text = "Total Clips",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = "${projects.size} proj • $completedExports out",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // SECTION C: RECENT PROJECTS
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.recent_projects_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                if (projects.isNotEmpty()) {
                    Text(
                        text = "View all",
                        style = MaterialTheme.typography.labelLarge,
                        color = SignalCoral,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenProjectsTab)
                            .padding(horizontal = 10.dp, vertical = 12.dp)
                    )
                }
            }
        }

        if (projects.isEmpty()) {
            item {
                GlassBentoCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.img_empty_coral),
                            contentDescription = "Empty MOMENTRA film library",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(148.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, HairlineWhite, RoundedCornerShape(12.dp))
                        )
                        Text(
                            text = stringResource(R.string.empty_home_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = stringResource(R.string.empty_home_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        OutlinedButton(
                            onClick = onPickVideo,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("empty_import_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.cta_import_first), color = TextPrimary)
                        }
                    }
                }
            }
        } else {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(projects.take(8), key = { it.id }) { project ->
                        ProjectBentoMiniCard(
                            project = project,
                            onClick = { onOpenProject(project.id) }
                        )
                    }
                }
            }
        }

        // SECTION D: QUICK TOOLS LAUNCHPAD
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Quick Tools",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickToolBentoTile(
                        label = "Captions",
                        subtitle = "Animated",
                        icon = Icons.Default.Subtitles,
                        tint = SignalCoral,
                        testTag = "quick_tool_captions",
                        onClick = { onQuickTool("CAPTIONS") }
                    )
                    QuickToolBentoTile(
                        label = "Trim",
                        subtitle = "Multitrack",
                        icon = Icons.Default.ContentCut,
                        tint = SoftCoral,
                        testTag = "quick_tool_trim",
                        onClick = { onQuickTool("TIMELINE") }
                    )
                    QuickToolBentoTile(
                        label = "Transitions",
                        subtitle = "Dip & Fade",
                        icon = Icons.Default.AutoFixHigh,
                        tint = TextPrimary,
                        testTag = "quick_tool_transitions",
                        onClick = { onQuickTool("FX") }
                    )
                    QuickToolBentoTile(
                        label = "Filters",
                        subtitle = "Color Grade",
                        icon = Icons.Default.Palette,
                        tint = SoftCoral,
                        testTag = "quick_tool_filters",
                        onClick = { onQuickTool("FX") }
                    )
                    QuickToolBentoTile(
                        label = "Export",
                        subtitle = "${capabilities.recommendedResolutionLabel}/30",
                        icon = Icons.Default.Download,
                        tint = MintSignal,
                        testTag = "quick_tool_export",
                        onClick = { onQuickTool("EXPORT") }
                    )
                }
            }
        }

        // SECTION E: ACTIVITY PANEL (Live AI progress + recent exports)
        item {
            GlassBentoCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_activity_panel"),
                elevated = true,
                accentTopGlow = if (analysisStage.isRunning) SignalCoral else null,
                contentPadding = PaddingValues(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Studio Activity",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "View all",
                            style = MaterialTheme.typography.labelLarge,
                            color = SignalCoral,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onOpenExportsHistory)
                                .padding(horizontal = 8.dp, vertical = 12.dp)
                        )
                    }

                    if (analysisStage.isRunning) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = analysisStage.stepTitle.ifBlank { "Analyzing footage…" },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SignalCoral
                                )
                                Text(
                                    text = "${analysisStage.completedChunks}/${analysisStage.totalChunks.coerceAtLeast(1)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                            LinearProgressIndicator(
                                progress = {
                                    if (analysisStage.totalChunks <= 0) 0.12f
                                    else (analysisStage.completedChunks.toFloat() / analysisStage.totalChunks).coerceIn(0.06f, 1f)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = SignalCoral,
                                trackColor = HairlineWhite,
                                strokeCap = StrokeCap.Round
                            )
                        }
                    }

                    if (exports.isEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(CanvasVoid.copy(alpha = 0.55f))
                                .border(1.dp, HairlineWhite, RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.MovieCreation, contentDescription = null, tint = TextMuted, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Completed 1080p/720p renders will appear here with quick share access.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    } else {
                        exports.take(3).forEach { exp ->
                            val status = runCatching { ExportStatus.valueOf(exp.status) }.getOrDefault(ExportStatus.FAILED)
                            val pillColor = when (status) {
                                ExportStatus.COMPLETED -> MintSignal
                                ExportStatus.CANCELLED -> AmberCaution
                                ExportStatus.FAILED -> MutedCoral
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(CanvasVoid.copy(alpha = 0.55f))
                                    .border(1.dp, HairlineWhite, RoundedCornerShape(12.dp))
                                    .clickable(onClick = onOpenExportsHistory)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = exp.clipTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${exp.resolutionLabel} • ${formatTimeMs(exp.durationMs)} • ${formatRelativeTime(exp.exportedAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted,
                                        maxLines = 1
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                StatusPill(text = status.name, color = pillColor)
                            }
                        }
                    }
                }
            }
        }
    }

    // Import & Auto-Clip Setup Sheet
    if (importState.isProbing || importState.probe != null || importState.error != null) {
        ImportSetupBottomSheet(
            state = importState,
            isOnline = isOnline,
            defaultStoryPref = defaultStoryPref,
            defaultAspectRatio = defaultAspectRatio,
            onDismiss = onDismissImport,
            onConfirm = onConfirmImport
        )
    }
}

@Composable
private fun QuickToolBentoTile(
    label: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    GlassBentoCard(
        modifier = Modifier
            .width(116.dp)
            .testTag(testTag),
        onClick = onClick,
        contentPadding = PaddingValues(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassIconBadge(icon = icon, tint = tint, size = 34.dp)
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ProjectBentoMiniCard(
    project: ProjectEntity,
    onClick: () -> Unit
) {
    val statusEnum = runCatching { AnalysisStatus.valueOf(project.analysisStatus) }
        .getOrDefault(AnalysisStatus.NONE)
    val badgeColor = when (statusEnum) {
        AnalysisStatus.COMPLETE -> MintSignal
        AnalysisStatus.RUNNING -> SignalCoral
        AnalysisStatus.PARTIAL -> AmberCaution
        AnalysisStatus.FAILED -> MutedCoral
        AnalysisStatus.NONE -> TextSecondary
    }

    GlassBentoCard(
        modifier = Modifier
            .width(214.dp)
            .testTag("recent_project_card_${project.id}"),
        onClick = onClick,
        contentPadding = PaddingValues(10.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(116.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceElevated)
            ) {
                if (!project.thumbnailCachePath.isNullOrBlank()) {
                    AsyncImage(
                        model = File(project.thumbnailCachePath),
                        contentDescription = project.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        Icons.Default.VideoFile,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier
                            .size(34.dp)
                            .align(Alignment.Center)
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(CanvasVoid.copy(alpha = 0.86f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = formatTimeMs(project.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(CanvasVoid.copy(alpha = 0.78f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = project.targetAspectRatio,
                        style = MaterialTheme.typography.labelSmall,
                        color = SoftCoral
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(badgeColor)
                        )
                        Text(
                            text = statusEnum.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeColor,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = formatRelativeTime(project.updatedAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ImportSetupBottomSheet(
    state: ImportSetupState,
    isOnline: Boolean,
    defaultStoryPref: StoryPreference,
    defaultAspectRatio: AspectRatioOption,
    onDismiss: () -> Unit,
    onConfirm: (String, StoryPreference, AspectRatioOption, Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceElevated,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Import & Story Setup",
                style = MaterialTheme.typography.headlineLarge,
                color = TextPrimary
            )

            when {
                state.isProbing -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(color = SignalCoral, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Text("Inspecting video metadata & encoder limits…", color = TextSecondary)
                    }
                }
                state.error != null -> {
                    GlassBentoCard(borderColor = MutedCoral, accentTopGlow = MutedCoral) {
                        Text(
                            text = state.error,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MutedCoral
                        )
                    }
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SignalCoral, contentColor = CanvasVoid)
                    ) {
                        Text("Close")
                    }
                }
                state.probe != null -> {
                    val probe = state.probe
                    var title by remember(probe.uriString) {
                        mutableStateOf(probe.displayName.substringBeforeLast('.').take(40))
                    }
                    var storyPref by remember { mutableStateOf(defaultStoryPref) }
                    var aspectRatio by remember { mutableStateOf(defaultAspectRatio) }
                    var runAiNow by remember { mutableStateOf(isOnline) }

                    GlassBentoCard(contentPadding = PaddingValues(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = probe.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${formatTimeMs(probe.durationMs)} • ${probe.effectiveWidth}×${probe.effectiveHeight} • ${formatBytes(probe.fileSizeBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                            if (!probe.hasAudio) {
                                StatusPill("NO AUDIO", AmberCaution)
                            } else if (probe.isHdrWarning) {
                                StatusPill("HDR→SDR", AmberCaution)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Project Title") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("import_title_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SignalCoral,
                            unfocusedBorderColor = HairlineWhite,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )

                    Text("STORY MODE", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StoryPreference.entries.forEach { pref ->
                            FilterChip(
                                selected = storyPref == pref,
                                onClick = { storyPref = pref },
                                label = { Text(pref.label.substringBefore(" ")) },
                                modifier = Modifier.height(48.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SignalCoral.copy(alpha = 0.22f),
                                    selectedLabelColor = TextPrimary
                                )
                            )
                        }
                    }

                    Text("TARGET ASPECT RATIO", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AspectRatioOption.entries.forEach { ratio ->
                            FilterChip(
                                selected = aspectRatio == ratio,
                                onClick = { aspectRatio = ratio },
                                label = { Text(ratio.label) },
                                modifier = Modifier.height(48.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SoftCoral.copy(alpha = 0.22f),
                                    selectedLabelColor = SoftCoral
                                )
                            )
                        }
                    }

                    GlassBentoCard(contentPadding = PaddingValues(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "AI Auto-Analyze & Transcribe",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = if (isOnline) "Online via Firebase AI Logic (free tier)" else "Offline — switch on when connected",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                            Switch(
                                checked = runAiNow,
                                onCheckedChange = { runAiNow = it },
                                colors = SwitchDefaults.colors(checkedTrackColor = SignalCoral)
                            )
                        }
                    }

                    AnimatedVisibility(visible = runAiNow) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.Info, contentDescription = null, tint = SoftCoral, modifier = Modifier.size(16.dp))
                            Text(
                                text = stringResource(R.string.ai_privacy_notice),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }

                    Button(
                        onClick = { onConfirm(title, storyPref, aspectRatio, runAiNow) },
                        enabled = !state.isCreatingProject,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("confirm_import_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SignalCoral,
                            contentColor = CanvasVoid
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (state.isCreatingProject) {
                            CircularProgressIndicator(
                                color = CanvasVoid,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Preparing project…")
                        } else {
                            Icon(
                                if (runAiNow) Icons.Default.AutoAwesome else Icons.Default.MovieCreation,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(if (runAiNow) "Analyze & Generate Clips" else "Open Local Studio")
                        }
                    }
                }
            }
        }
    }
}
