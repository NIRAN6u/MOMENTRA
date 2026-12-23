package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.MediaChunkEntity
import com.example.data.local.ProjectEntity
import com.example.data.model.AnalysisStageState
import com.example.data.model.ChunkStatus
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
import com.example.ui.theme.formatTimeMs

@Composable
fun AnalysisScreen(
    project: ProjectEntity?,
    chunks: List<MediaChunkEntity>,
    stage: AnalysisStageState,
    onStartOrRetry: () -> Unit,
    onCancel: () -> Unit,
    onOpenClipsDeck: () -> Unit,
    onOpenManualEditor: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(stage.isFinished) {
        if (stage.isFinished) {
            onOpenClipsDeck()
        }
    }

    val steps = listOf(
        1 to "Prepare compressed audio chunks",
        2 to "Sample keyframe visual context",
        3 to "Detect beats & transcribe via Gemini",
        4 to "Synthesize Complete-Story & Open-Loop clips"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = {
                if (stage.isRunning) onCancel()
                onBack()
            }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = PureIvory)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.analysis_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = PureIvory
                )
                Text(
                    text = project?.title ?: "Loading project…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CoolSilver
                )
            }
            if (stage.usedFallbackModel) {
                StatusPill("FLASH-LITE FALLBACK", FilmGold)
            }
        }

        // Main progress Bento card
        GlassBentoCard(
            modifier = Modifier.fillMaxWidth(),
            accentTopGlow = if (stage.errorMessage != null) MutedCoral else EditorialIndigo
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (stage.isRunning) {
                            CircularProgressIndicator(
                                color = EditorialIndigo,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(26.dp)
                            )
                        } else if (stage.errorMessage != null) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MutedCoral, modifier = Modifier.size(26.dp))
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = FilmGold, modifier = Modifier.size(26.dp))
                        }
                        Column {
                            Text(
                                text = stage.stepTitle.ifBlank { "Ready to analyze" },
                                style = MaterialTheme.typography.titleLarge,
                                color = PureIvory
                            )
                            Text(
                                text = stage.detail.ifBlank { "Keyless Firebase AI Logic • Spark free tier" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = CoolSilver
                            )
                        }
                    }
                }

                if (stage.totalChunks > 0) {
                    val progress = (stage.completedChunks.toFloat() / stage.totalChunks.coerceAtLeast(1)).coerceIn(0f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(
                            progress = { if (stage.isRunning && progress == 0f) 0.08f else progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50)),
                            color = EditorialIndigo,
                            trackColor = HairlineWhite,
                            strokeCap = StrokeCap.Round
                        )
                        Text(
                            text = "Chunk ${stage.completedChunks} / ${stage.totalChunks} checkpointed locally",
                            style = MaterialTheme.typography.labelSmall,
                            color = CoolSilver
                        )
                    }
                }

                // Stepper checklist
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    steps.forEach { (idx, label) ->
                        val isDone = stage.stepIndex > idx || stage.isFinished
                        val isCurrent = stage.stepIndex == idx && stage.isRunning
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isDone -> MintSignal.copy(alpha = 0.2f)
                                            isCurrent -> EditorialIndigo.copy(alpha = 0.24f)
                                            else -> HairlineWhite.copy(alpha = 0.08f)
                                        }
                                    )
                                    .border(
                                        1.dp,
                                        when {
                                            isDone -> MintSignal
                                            isCurrent -> EditorialIndigo
                                            else -> HairlineWhite
                                        },
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isDone) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = MintSignal, modifier = Modifier.size(13.dp))
                                } else if (isCurrent) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(EditorialIndigo)
                                    )
                                }
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isDone || isCurrent) PureIvory else CoolSilver
                            )
                        }
                    }
                }
            }
        }

        // Real error banner (never silent mocks!)
        if (stage.errorMessage != null) {
            GlassBentoCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = MutedCoral,
                accentTopGlow = MutedCoral
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "AI Request Notice",
                        style = MaterialTheme.typography.titleMedium,
                        color = MutedCoral
                    )
                    Text(
                        text = stage.errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = PureIvory
                    )
                    Text(
                        text = "Completed chunks are preserved in Room. You can retry later or jump straight into the offline studio editor.",
                        style = MaterialTheme.typography.labelSmall,
                        color = CoolSilver
                    )
                }
            }
        }

        // Saved chunk checkpoints
        if (chunks.isNotEmpty()) {
            Text("Segment Checkpoints", style = MaterialTheme.typography.titleMedium, color = PureIvory)
            chunks.forEach { chunk ->
                val cStatus = runCatching { ChunkStatus.valueOf(chunk.status) }.getOrDefault(ChunkStatus.PENDING)
                val pillColor = when (cStatus) {
                    ChunkStatus.DONE -> MintSignal
                    ChunkStatus.FAILED -> MutedCoral
                    ChunkStatus.PENDING -> CoolSilver
                }
                GlassBentoCard(contentPadding = PaddingValues(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Chunk ${chunk.chunkIndex + 1}",
                                style = MaterialTheme.typography.titleMedium,
                                color = PureIvory
                            )
                            Text(
                                text = "${formatTimeMs(chunk.startMs)} – ${formatTimeMs(chunk.endMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CoolSilver
                            )
                        }
                        StatusPill(text = cStatus.name, color = pillColor)
                    }
                }
            }
        }

        // Actions
        if (stage.isRunning) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("cancel_analysis_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.analysis_cancel))
            }
        } else {
            Button(
                onClick = onStartOrRetry,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("retry_analysis_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EditorialIndigo,
                    contentColor = ObsidianMidnight
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (stage.errorMessage != null) stringResource(R.string.analysis_retry) else "Run AI Analysis")
            }

            OutlinedButton(
                onClick = onOpenManualEditor,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("open_manual_editor_fallback"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(stringResource(R.string.open_manual_editor), color = PureIvory)
            }
        }
    }
}
