package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CallMerge
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.CaptionCueEntity
import com.example.ui.theme.CoolSilver
import com.example.ui.theme.EditorialIndigo
import com.example.ui.theme.FilmGold
import com.example.ui.theme.GlassBentoCard
import com.example.ui.theme.GlassSurfaceHigh
import com.example.ui.theme.MintSignal
import com.example.ui.theme.MutedCoral
import com.example.ui.theme.ObsidianMidnight
import com.example.ui.theme.PureIvory
import com.example.ui.theme.StatusPill
import com.example.ui.theme.formatTimeMs

@Composable
fun EditorCaptionsTab(
    cues: List<CaptionCueEntity>,
    playheadVirtualMs: Long,
    onSeek: (Long) -> Unit,
    onAddCue: (String) -> Unit,
    onUpdateCue: (CaptionCueEntity, String, Long, Long) -> Unit,
    onNudgeCue: (CaptionCueEntity, Long) -> Unit,
    onSplitCue: (CaptionCueEntity) -> Unit,
    onMergeCueNext: (CaptionCueEntity) -> Unit,
    onDeleteCue: (Long) -> Unit,
    onBuildSrt: () -> String
) {
    val context = LocalContext.current
    var showAddDialog by remember { mutableStateOf(false) }
    var editingCue by remember { mutableStateOf<CaptionCueEntity?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { showAddDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("add_caption_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EditorialIndigo,
                        contentColor = ObsidianMidnight
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Caption")
                }
                OutlinedButton(
                    onClick = {
                        val srt = onBuildSrt()
                        if (srt.isNotBlank()) {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "MOMENTRA Subtitles (.srt)")
                                putExtra(Intent.EXTRA_TEXT, srt)
                            }
                            context.startActivity(Intent.createChooser(send, "Share SRT Subtitles"))
                        }
                    },
                    enabled = cues.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("share_srt_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export SRT", color = if (cues.isNotEmpty()) PureIvory else CoolSilver)
                }
            }
        }

        if (cues.isEmpty()) {
            item {
                GlassBentoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Hybrid Caption Editor Ready", style = MaterialTheme.typography.titleMedium, color = PureIvory)
                        Text(
                            text = "No captions yet. Tap Add Caption to write timed cues manually offline, or run AI Highlights for automatic Gemini transcription.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CoolSilver
                        )
                    }
                }
            }
        } else {
            val sorted = cues.sortedBy { it.startMs }
            itemsIndexed(sorted, key = { _, cue -> cue.id }) { idx, cue ->
                val isActive = playheadVirtualMs in cue.startMs..cue.endMs
                GlassBentoCard(
                    onClick = { onSeek(cue.startMs) },
                    accentTopGlow = if (isActive) FilmGold else null,
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${formatTimeMs(cue.startMs, true)} → ${formatTimeMs(cue.endMs, true)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isActive) FilmGold else CoolSilver
                            )
                            StatusPill(
                                text = cue.source,
                                color = if (cue.source == "GEMINI") MintSignal else EditorialIndigo
                            )
                        }
                        Text(
                            text = cue.fullText,
                            style = MaterialTheme.typography.bodyLarge,
                            color = PureIvory
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row {
                                IconButton(onClick = { onNudgeCue(cue, -100L) }) {
                                    Icon(Icons.Default.FastRewind, contentDescription = "Shift earlier 100ms", tint = CoolSilver, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onNudgeCue(cue, 100L) }) {
                                    Icon(Icons.Default.FastForward, contentDescription = "Shift later 100ms", tint = CoolSilver, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onSplitCue(cue) }) {
                                    Icon(Icons.Default.CallSplit, contentDescription = "Split caption", tint = CoolSilver, modifier = Modifier.size(18.dp))
                                }
                                if (idx < sorted.lastIndex) {
                                    IconButton(onClick = { onMergeCueNext(cue) }) {
                                        Icon(Icons.Default.CallMerge, contentDescription = "Merge with next", tint = CoolSilver, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            Row {
                                IconButton(onClick = { editingCue = cue }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit caption", tint = EditorialIndigo, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDeleteCue(cue.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete caption", tint = MutedCoral, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = GlassSurfaceHigh,
            title = { Text("Add Caption at ${formatTimeMs(playheadVirtualMs, true)}", color = PureIvory) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text("Type spoken line…", color = CoolSilver) },
                    modifier = Modifier.fillMaxWidth().testTag("caption_text_input"),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = PureIvory, unfocusedTextColor = PureIvory)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onAddCue(text)
                    showAddDialog = false
                }) { Text("Add", color = EditorialIndigo) }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel", color = CoolSilver) }
            }
        )
    }

    editingCue?.let { cue ->
        var text by remember(cue.id) { mutableStateOf(cue.fullText) }
        AlertDialog(
            onDismissRequest = { editingCue = null },
            containerColor = GlassSurfaceHigh,
            title = { Text("Edit Caption", color = PureIvory) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = PureIvory, unfocusedTextColor = PureIvory)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateCue(cue, text, cue.startMs, cue.endMs)
                    editingCue = null
                }) { Text("Save", color = EditorialIndigo) }
            },
            dismissButton = {
                TextButton(onClick = { editingCue = null }) { Text("Cancel", color = CoolSilver) }
            }
        )
    }
}
