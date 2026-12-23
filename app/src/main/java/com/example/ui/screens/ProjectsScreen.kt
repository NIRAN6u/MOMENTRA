package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.ProjectEntity
import com.example.data.model.AnalysisStatus
import com.example.ui.theme.AmberCaution
import com.example.ui.theme.AnimatedMomentraFilterChip
import com.example.ui.theme.CanvasVoid
import com.example.ui.theme.GlassBentoCard
import com.example.ui.theme.HairlineWhite
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.MintSignal
import com.example.ui.theme.MomentraMotion
import com.example.ui.theme.MutedCoral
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

private enum class ProjectFilter(val label: String) {
    ALL("All"),
    ANALYZED("Analyzed"),
    LOCAL("Local"),
    PARTIAL("Partial")
}

@Composable
fun ProjectsScreen(
    projects: List<ProjectEntity>,
    onPickVideo: () -> Unit,
    onOpenProject: (Long) -> Unit,
    onRenameProject: (Long, String) -> Unit,
    onDeleteProject: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(ProjectFilter.ALL) }
    var renameTarget by remember { mutableStateOf<ProjectEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<ProjectEntity?>(null) }

    val filtered = remember(projects, query, activeFilter) {
        projects.filter { proj ->
            val matchesQuery = query.isBlank() || proj.title.contains(query, ignoreCase = true)
            val status = runCatching { AnalysisStatus.valueOf(proj.analysisStatus) }.getOrDefault(AnalysisStatus.NONE)
            val matchesFilter = when (activeFilter) {
                ProjectFilter.ALL -> true
                ProjectFilter.ANALYZED -> status == AnalysisStatus.COMPLETE
                ProjectFilter.LOCAL -> status == AnalysisStatus.NONE
                ProjectFilter.PARTIAL -> status == AnalysisStatus.PARTIAL || status == AnalysisStatus.FAILED || status == AnalysisStatus.RUNNING
            }
            matchesQuery && matchesFilter
        }
    }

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
                    Text("Projects", style = MaterialTheme.typography.displayMedium, color = TextPrimary)
                    Text(
                        text = "${projects.size} local ${if (projects.size == 1) "project" else "projects"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
                Button(
                    onClick = onPickVideo,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("projects_import_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SignalCoral,
                        contentColor = CanvasVoid
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Import")
                }
            }
        }

        if (projects.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search projects…", color = TextMuted) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("projects_search_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SignalCoral,
                            unfocusedBorderColor = HairlineWhite,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProjectFilter.entries.forEachIndexed { index, filter ->
                            AnimatedMomentraFilterChip(
                                selected = activeFilter == filter,
                                onClick = { activeFilter = filter },
                                label = filter.label,
                                index = index,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("projects_filter_${filter.name.lowercase()}"),
                                selectedContainerColor = SignalCoral.copy(alpha = 0.22f),
                                selectedLabelColor = TextPrimary,
                                unselectedLabelColor = TextSecondary
                            )
                        }
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                GlassBentoCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.VideoFile, contentDescription = null, tint = SignalCoral, modifier = Modifier.size(40.dp))
                        Text(
                            text = if (projects.isEmpty()) "Your studio library is empty" else "No matching projects",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = if (projects.isEmpty()) "Imported videos and their clips stay safely on-device."
                            else "Try clearing your search or switching the status filter.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { project ->
                val status = runCatching { AnalysisStatus.valueOf(project.analysisStatus) }
                    .getOrDefault(AnalysisStatus.NONE)
                val statusColor = when (status) {
                    AnalysisStatus.COMPLETE -> MintSignal
                    AnalysisStatus.RUNNING -> SignalCoral
                    AnalysisStatus.PARTIAL -> AmberCaution
                    AnalysisStatus.FAILED -> MutedCoral
                    AnalysisStatus.NONE -> TextSecondary
                }

                val reducedMotion = LocalReducedMotion.current
                GlassBentoCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem(
                            fadeInSpec = MomentraMotion.fluidSpring(reducedMotion),
                            placementSpec = MomentraMotion.fluidSpring(reducedMotion),
                            fadeOutSpec = MomentraMotion.fluidSpring(reducedMotion)
                        )
                        .testTag("project_row_${project.id}"),
                    onClick = { onOpenProject(project.id) },
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 104.dp, height = 74.dp)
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
                                    modifier = Modifier.align(Alignment.Center)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(4.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(CanvasVoid.copy(alpha = 0.86f))
                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = formatTimeMs(project.durationMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextPrimary
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = project.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${project.width}×${project.height} • ${project.targetAspectRatio} • ${formatRelativeTime(project.updatedAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(text = status.label.uppercase(), color = statusColor)
                                if (project.isHdrWarning) {
                                    StatusPill(text = "HDR", color = SoftCoral)
                                }
                            }
                        }
                        Column(verticalArrangement = Arrangement.Center) {
                            IconButton(
                                onClick = { renameTarget = project },
                                modifier = Modifier.testTag("rename_project_${project.id}")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Rename project", tint = TextSecondary, modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = { deleteTarget = project },
                                modifier = Modifier.testTag("delete_project_${project.id}")
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete project", tint = MutedCoral, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    renameTarget?.let { target ->
        var text by remember(target.id) { mutableStateOf(target.title) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = SurfaceElevated,
            title = { Text("Rename Project", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SignalCoral,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onRenameProject(target.id, text)
                    renameTarget = null
                }) { Text("Save", color = SignalCoral) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = SurfaceElevated,
            title = { Text("Delete Project?", color = TextPrimary) },
            text = {
                Text(
                    "Removes \"${target.title}\", its generated clips, and captions from this device. Exported gallery videos are kept.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteProject(target.id)
                    deleteTarget = null
                }) { Text("Delete", color = MutedCoral) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }
}
