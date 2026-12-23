package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import com.example.data.local.ClipEntity
import com.example.data.local.ProjectEntity
import com.example.data.model.StoryScoreBreakdown
import com.example.data.model.StoryType
import com.example.ui.theme.CoolSilver
import com.example.ui.theme.EditorialIndigo
import com.example.ui.theme.FilmGold
import com.example.ui.theme.GlassBentoCard
import com.example.ui.theme.HairlineWhite
import com.example.ui.theme.MintSignal
import com.example.ui.theme.MutedCoral
import com.example.ui.theme.ObsidianMidnight
import com.example.ui.theme.PureIvory
import com.example.ui.theme.StatusPill

@Composable
fun ClipsDeckScreen(
    project: ProjectEntity?,
    clips: List<ClipEntity>,
    onBack: () -> Unit,
    onRunAiAnalysis: () -> Unit,
    onCreateManualClip: () -> Unit,
    onOpenClipEditor: (Long) -> Unit,
    onDuplicateClip: (Long) -> Unit,
    onDeleteClip: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = PureIvory)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = project?.title ?: "Clips Deck",
                        style = MaterialTheme.typography.headlineLarge,
                        color = PureIvory,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${clips.size} clip cuts • ${project?.targetAspectRatio ?: "9:16"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CoolSilver
                    )
                }
            }
        }

        // Action bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onRunAiAnalysis,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("deck_analyze_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EditorialIndigo,
                        contentColor = ObsidianMidnight
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("AI Highlights", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onCreateManualClip,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("deck_manual_clip_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Manual Cut", color = PureIvory, maxLines = 1)
                }
            }
        }

        if (clips.isEmpty()) {
            item {
                GlassBentoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = FilmGold, modifier = Modifier.size(34.dp))
                        Text("No clips generated yet", style = MaterialTheme.typography.titleLarge, color = PureIvory)
                        Text(
                            text = "Run AI Highlights for Complete-Story & Open-Loop cuts, or start a Manual Cut offline.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CoolSilver
                        )
                    }
                }
            }
        } else {
            items(clips, key = { it.id }) { clip ->
                val storyType = runCatching { StoryType.valueOf(clip.storyType) }
                    .getOrDefault(StoryType.MANUAL)
                val accentColor = when (storyType) {
                    StoryType.COMPLETE_STORY -> MintSignal
                    StoryType.OPEN_LOOP -> FilmGold
                    StoryType.MANUAL -> EditorialIndigo
                }

                GlassBentoCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("clip_card_${clip.id}"),
                    accentTopGlow = accentColor,
                    onClick = { onOpenClipEditor(clip.id) }
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(text = storyType.label.uppercase(), color = accentColor)
                                Text(
                                    text = clip.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = PureIvory
                                )
                            }
                            if (clip.hookScore > 0) {
                                HookScoreRing(score = clip.hookScore, accent = accentColor)
                            }
                        }

                        if (clip.hookLine.isNotBlank()) {
                            Text(
                                text = "“${clip.hookLine}”",
                                style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
                                color = PureIvory.copy(alpha = 0.9f)
                            )
                        }
                        val breakdown = remember(clip.reasoning) { StoryScoreBreakdown.decode(clip.reasoning) }
                        val displaySummary = remember(clip.reasoning) {
                            StoryScoreBreakdown.extractDisplaySummary(clip.reasoning)
                        }
                        var showScores by remember(clip.id) { mutableStateOf(false) }

                        if (displaySummary.isNotBlank()) {
                            Text(
                                text = displaySummary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CoolSilver
                            )
                        }
                        if (breakdown != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showScores = !showScores }
                                    .padding(vertical = 8.dp, horizontal = 4.dp)
                                    .testTag("toggle_breakdown_${clip.id}"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "8-Factor Story Rubric (${breakdown.compositeScore}/100)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = accentColor
                                )
                                Icon(
                                    imageVector = if (showScores) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = if (showScores) "Hide score breakdown" else "Show score breakdown",
                                    tint = accentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            AnimatedVisibility(visible = showScores) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                                ) {
                                    breakdown.asDisplayRows().forEach { (label, score) ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CoolSilver,
                                                modifier = Modifier.width(106.dp),
                                                maxLines = 1
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(6.dp)
                                                    .clip(CircleShape)
                                                    .background(HairlineWhite)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth(score.coerceIn(0, 100) / 100f)
                                                        .height(6.dp)
                                                        .clip(CircleShape)
                                                        .background(accentColor)
                                                )
                                            }
                                            Text(
                                                text = "$score",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = PureIvory,
                                                modifier = Modifier.width(26.dp)
                                            )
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
                            StatusPill(text = clip.targetAspectRatio, color = CoolSilver)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { onDuplicateClip(clip.id) }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate clip", tint = CoolSilver, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDeleteClip(clip.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete clip", tint = MutedCoral, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(4.dp))
                                Button(
                                    onClick = { onOpenClipEditor(clip.id) },
                                    modifier = Modifier.height(48.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = accentColor,
                                        contentColor = ObsidianMidnight
                                    ),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Edit")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HookScoreRing(score: Int, accent: androidx.compose.ui.graphics.Color) {
    Box(modifier = Modifier.size(56.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawArc(
                color = HairlineWhite,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = accent,
                startAngle = -90f,
                sweepAngle = 360f * (score.coerceIn(0, 100) / 100f),
                useCenter = false,
                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$score",
                style = MaterialTheme.typography.titleMedium,
                color = PureIvory
            )
            Text(
                text = "HOOK",
                style = MaterialTheme.typography.labelSmall,
                color = CoolSilver
            )
        }
    }
}
