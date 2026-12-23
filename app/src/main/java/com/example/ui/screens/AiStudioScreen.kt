package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ClipEntity
import com.example.data.local.ProjectEntity
import com.example.data.model.AnalysisStageState
import com.example.data.model.AnalysisStatus
import com.example.data.model.CaptionFontOption
import com.example.data.model.StoryScoreBreakdown
import com.example.data.model.StoryType
import com.example.data.model.parseHexColor
import com.example.data.repository.BuiltInPresets
import com.example.ui.theme.AmberCaution
import com.example.ui.theme.CanvasVoid
import com.example.ui.theme.GlassBentoCard
import com.example.ui.theme.HairlineWhite
import com.example.ui.theme.InstrumentSerifFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MintSignal
import com.example.ui.theme.MutedCoral
import com.example.ui.theme.OswaldFamily
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SoftCoral
import com.example.ui.theme.StatusPill
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.formatRelativeTime
import com.example.ui.theme.formatTimeMs

@Composable
fun AiStudioScreen(
    projects: List<ProjectEntity>,
    allClips: List<ClipEntity>,
    isOnline: Boolean,
    stage: AnalysisStageState,
    onPickVideo: () -> Unit,
    onRunAnalysis: (Long) -> Unit,
    onCancelAnalysis: () -> Unit,
    onOpenFullAnalysis: (Long) -> Unit,
    onOpenClipEditor: (Long, String?) -> Unit,
    onCreateManualClip: (Long) -> Unit,
    onDuplicateClip: (Long) -> Unit,
    onDeleteClip: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedProjectId by remember(projects) {
        mutableLongStateOf(projects.firstOrNull()?.id ?: -1L)
    }
    val activeProject = projects.firstOrNull { it.id == selectedProjectId } ?: projects.firstOrNull()
    val projectClips = remember(allClips, activeProject?.id) {
        if (activeProject == null) emptyList()
        else allClips.filter { it.projectId == activeProject.id }.sortedByDescending { it.hookScore }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 118.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AI Studio",
                        style = MaterialTheme.typography.displayMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Controlled autonomy — you approve every cut",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
                StatusPill(
                    text = if (isOnline) "AI READY" else "OFFLINE",
                    color = if (isOnline) MintSignal else AmberCaution,
                    icon = if (isOnline) Icons.Default.AutoAwesome else Icons.Default.CloudOff
                )
            }
        }

        if (projects.isEmpty()) {
            item {
                GlassBentoCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentTopGlow = SignalCoral,
                    elevated = true
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = SignalCoral, modifier = Modifier.size(36.dp))
                        Text("Import a video to unlock AutoClip", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                        Text(
                            text = "Gemini detects dialogue context, hooks, Q&A turns, and generates editable Complete-Story or Open-Loop cuts.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Button(
                            onClick = onPickVideo,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("ai_studio_import_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = SignalCoral, contentColor = CanvasVoid),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Create Project")
                        }
                    }
                }
            }
        } else {
            // Project context selector strip
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("ACTIVE PROJECT", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        projects.forEach { proj ->
                            val selected = activeProject?.id == proj.id
                            FilterChip(
                                selected = selected,
                                onClick = { selectedProjectId = proj.id },
                                label = {
                                    Text(
                                        text = proj.title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.height(48.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SignalCoral.copy(alpha = 0.20f),
                                    selectedLabelColor = TextPrimary
                                )
                            )
                        }
                    }
                }
            }

            // Featured AI AutoClip Action Card
            activeProject?.let { proj ->
                val status = runCatching { AnalysisStatus.valueOf(proj.analysisStatus) }
                    .getOrDefault(AnalysisStatus.NONE)
                item {
                    GlassBentoCard(
                        modifier = Modifier.fillMaxWidth(),
                        accentTopGlow = SignalCoral,
                        elevated = true
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("AI AutoClip Engine", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                                    Text(
                                        text = "${formatTimeMs(proj.durationMs)} • ${proj.targetAspectRatio} • Edited ${formatRelativeTime(proj.updatedAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                                StatusPill(
                                    text = status.label.uppercase(),
                                    color = when (status) {
                                        AnalysisStatus.COMPLETE -> MintSignal
                                        AnalysisStatus.RUNNING -> SignalCoral
                                        AnalysisStatus.PARTIAL -> AmberCaution
                                        AnalysisStatus.FAILED -> MutedCoral
                                        AnalysisStatus.NONE -> TextSecondary
                                    }
                                )
                            }

                            Text(
                                text = "Adaptive AAC chunking extracts dialogue beats, emotional turns, and scene continuity — nothing edits your timeline without approval.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onRunAnalysis(proj.id) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("ai_studio_analyze_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = SignalCoral, contentColor = CanvasVoid),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (status == AnalysisStatus.PARTIAL) "Resume Scan" else "Detect Highlights", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { onCreateManualClip(proj.id) },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("ai_studio_manual_cut"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Manual", color = TextPrimary)
                                }
                            }
                        }
                    }
                }

                // Live AI Processing Card
                if (stage.isRunning || stage.errorMessage != null) {
                    item {
                        GlassBentoCard(
                            modifier = Modifier.fillMaxWidth(),
                            accentTopGlow = if (stage.errorMessage != null) MutedCoral else SignalCoral
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (stage.isRunning) {
                                            CircularProgressIndicator(color = SignalCoral, strokeWidth = 2.5.dp, modifier = Modifier.size(18.dp))
                                        } else {
                                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MutedCoral, modifier = Modifier.size(18.dp))
                                        }
                                        Text(
                                            text = stage.stepTitle.ifBlank { "AI Task Status" },
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TextPrimary
                                        )
                                    }
                                    if (stage.isRunning) {
                                        IconButton(onClick = onCancelAnalysis) {
                                            Icon(Icons.Default.Close, contentDescription = "Cancel AI analysis", tint = TextSecondary, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                                if (stage.totalChunks > 0) {
                                    val frac = (stage.completedChunks.toFloat() / stage.totalChunks.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    LinearProgressIndicator(
                                        progress = { if (stage.isRunning && frac == 0f) 0.08f else frac },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(50)),
                                        color = SignalCoral,
                                        trackColor = HairlineWhite,
                                        strokeCap = StrokeCap.Round
                                    )
                                }
                                Text(
                                    text = stage.errorMessage ?: stage.detail,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (stage.errorMessage != null) MutedCoral else TextSecondary
                                )
                                OutlinedButton(
                                    onClick = { onOpenFullAnalysis(proj.id) },
                                    modifier = Modifier.height(48.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("View Full Pipeline", color = TextPrimary)
                                }
                            }
                        }
                    }
                }
            }

            // Editable Caption Style Preview Strip
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Caption Presets", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        StatusPill("ANIMATED", SoftCoral, icon = Icons.Default.Subtitles)
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(BuiltInPresets.all, key = { it.presetName }) { preset ->
                            val previewFont = when (CaptionFontOption.fromKey(preset.fontKey)) {
                                CaptionFontOption.SERIF -> InstrumentSerifFamily
                                CaptionFontOption.DISPLAY -> OswaldFamily
                                CaptionFontOption.MONO -> JetBrainsMonoFamily
                                CaptionFontOption.SANS -> PlusJakartaSansFamily
                            }
                            GlassBentoCard(
                                modifier = Modifier.width(152.dp),
                                contentPadding = PaddingValues(12.dp),
                                onClick = {
                                    projectClips.firstOrNull()?.let { firstClip ->
                                        onOpenClipEditor(firstClip.id, "STYLE")
                                    } ?: activeProject?.let { onCreateManualClip(it.id) }
                                }
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(CanvasVoid)
                                            .border(1.dp, HairlineWhite, RoundedCornerShape(10.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (preset.uppercase) "HOOK LINE" else "Hook line",
                                            fontFamily = previewFont,
                                            fontWeight = FontWeight.Bold,
                                            color = parseHexColor(preset.highlightColorHex, SignalCoral),
                                            maxLines = 1
                                        )
                                    }
                                    Text(preset.presetName, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1)
                                    Text(preset.animation.label, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            // Generated Suggestions Feed
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Clip Suggestions (${projectClips.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Text("User-approved", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
            }

            if (projectClips.isEmpty()) {
                item {
                    GlassBentoCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("No generated cuts for this project yet", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                text = "Run Detect Highlights above to propose Complete-Story & Open-Loop clips scored on 8 narrative factors.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
            } else {
                items(projectClips, key = { it.id }) { clip ->
                    AiSuggestionCard(
                        clip = clip,
                        onOpen = { onOpenClipEditor(clip.id, null) },
                        onDuplicate = { onDuplicateClip(clip.id) },
                        onDelete = { onDeleteClip(clip.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AiSuggestionCard(
    clip: ClipEntity,
    onOpen: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val storyType = runCatching { StoryType.valueOf(clip.storyType) }.getOrDefault(StoryType.MANUAL)
    val accent = when (storyType) {
        StoryType.COMPLETE_STORY -> MintSignal
        StoryType.OPEN_LOOP -> SoftCoral
        StoryType.MANUAL -> SignalCoral
    }
    val breakdown = remember(clip.reasoning) { StoryScoreBreakdown.decode(clip.reasoning) }
    val summary = remember(clip.reasoning) { StoryScoreBreakdown.extractDisplaySummary(clip.reasoning) }
    var expanded by remember(clip.id) { mutableStateOf(false) }

    GlassBentoCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_suggestion_${clip.id}"),
        accentTopGlow = accent,
        onClick = onOpen
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    StatusPill(text = storyType.label.uppercase(), color = accent)
                    Text(clip.title, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                }
                if (clip.hookScore > 0) {
                    Box(modifier = Modifier.size(50.dp), contentAlignment = Alignment.Center) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawArc(HairlineWhite, 0f, 360f, false, style = Stroke(3.5.dp.toPx(), cap = StrokeCap.Round))
                            drawArc(accent, -90f, 360f * (clip.hookScore.coerceIn(0, 100) / 100f), false, style = Stroke(3.5.dp.toPx(), cap = StrokeCap.Round))
                        }
                        Text("${clip.hookScore}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                }
            }

            if (clip.hookLine.isNotBlank()) {
                Text(
                    text = "“${clip.hookLine}”",
                    style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
                    color = TextPrimary.copy(alpha = 0.92f)
                )
            }
            if (summary.isNotBlank()) {
                Text(summary, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }

            if (breakdown != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { expanded = !expanded }
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("8-Factor Narrative Rubric", style = MaterialTheme.typography.labelLarge, color = accent)
                    Icon(
                        if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "Collapse rubric" else "Expand rubric",
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                AnimatedVisibility(visible = expanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        breakdown.asDisplayRows().forEach { (label, score) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary, modifier = Modifier.width(106.dp), maxLines = 1)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(5.dp)
                                        .clip(CircleShape)
                                        .background(SurfaceElevated)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(score.coerceIn(0, 100) / 100f)
                                            .height(5.dp)
                                            .clip(CircleShape)
                                            .background(accent)
                                    )
                                }
                                Text("$score", style = MaterialTheme.typography.labelSmall, color = TextPrimary, modifier = Modifier.width(24.dp))
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(clip.targetAspectRatio, TextSecondary)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDuplicate) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate suggestion", tint = TextSecondary, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Dismiss suggestion", tint = MutedCoral, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                    Button(
                        onClick = onOpen,
                        modifier = Modifier.height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = CanvasVoid),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Review & Edit")
                    }
                }
            }
        }
    }
}
