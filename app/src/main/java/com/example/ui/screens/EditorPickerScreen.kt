package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ClipEntity
import com.example.data.local.ProjectEntity
import com.example.data.model.StoryType
import com.example.ui.theme.CanvasVoid
import com.example.ui.theme.GlassBentoCard
import com.example.ui.theme.HairlineWhite
import com.example.ui.theme.MintSignal
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SoftCoral
import com.example.ui.theme.StatusPill
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.formatRelativeTime
import com.example.ui.theme.formatTimeMs
import java.io.File

/**
 * Shown when the user taps the Editor bottom tab without an active clip selected.
 */
@Composable
fun EditorPickerScreen(
    projects: List<ProjectEntity>,
    clips: List<ClipEntity>,
    requestedToolHint: String?,
    onPickVideo: () -> Unit,
    onSelectClip: (Long) -> Unit,
    onCreateManualClipFromProject: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val projectMap = projects.associateBy { it.id }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 118.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Editor Workspace", style = MaterialTheme.typography.displayMedium, color = TextPrimary)
                    Text(
                        text = if (requestedToolHint != null) "Select a clip to open $requestedToolHint"
                        else "Choose any clip or project to start editing",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
                Button(
                    onClick = onPickVideo,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("editor_picker_import"),
                    colors = ButtonDefaults.buttonColors(containerColor = SignalCoral, contentColor = CanvasVoid),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New")
                }
            }
        }

        if (projects.isEmpty() && clips.isEmpty()) {
            item {
                GlassBentoCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentTopGlow = SignalCoral,
                    elevated = true
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.img_empty_coral),
                            contentDescription = "Empty MOMENTRA timeline",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, HairlineWhite, RoundedCornerShape(12.dp))
                        )
                        Text("No clips ready to edit", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                        Text(
                            text = "Import a video from your device to cut, add captions, grade colors, and export in 1080p.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Button(
                            onClick = onPickVideo,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SignalCoral, contentColor = CanvasVoid),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Import Video")
                        }
                    }
                }
            }
        }

        if (clips.isNotEmpty()) {
            item {
                Text("RECENT CLIPS", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }
            items(clips, key = { it.id }) { clip ->
                val parent = projectMap[clip.projectId]
                val type = runCatching { StoryType.valueOf(clip.storyType) }.getOrDefault(StoryType.MANUAL)
                val accent = when (type) {
                    StoryType.COMPLETE_STORY -> MintSignal
                    StoryType.OPEN_LOOP -> SoftCoral
                    StoryType.MANUAL -> SignalCoral
                }
                GlassBentoCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("picker_clip_${clip.id}"),
                    onClick = { onSelectClip(clip.id) },
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 78.dp, height = 56.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(SurfaceElevated)
                        ) {
                            if (!parent?.thumbnailCachePath.isNullOrBlank()) {
                                AsyncImage(
                                    model = File(parent!!.thumbnailCachePath!!),
                                    contentDescription = clip.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(Icons.Default.VideoFile, contentDescription = null, tint = TextMuted, modifier = Modifier.align(Alignment.Center))
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(clip.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "${parent?.title ?: "Project"} • ${formatRelativeTime(clip.updatedAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(type.label.uppercase(), accent)
                                StatusPill(clip.targetAspectRatio, TextSecondary)
                            }
                        }
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Open in editor", tint = TextSecondary, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        if (projects.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                Text("START A NEW CUT FROM PROJECT", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }
            items(projects, key = { "proj_${it.id}" }) { proj ->
                GlassBentoCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onCreateManualClipFromProject(proj.id) },
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(proj.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "${formatTimeMs(proj.durationMs)} • ${proj.width}×${proj.height} • Tap for manual cut",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Icon(Icons.Default.Add, contentDescription = "Create manual cut", tint = SignalCoral, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}
