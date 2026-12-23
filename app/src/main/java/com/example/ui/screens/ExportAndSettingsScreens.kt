package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ExportEntity
import com.example.data.local.StudioPreferences
import com.example.data.model.AspectRatioOption
import com.example.data.model.DeviceCapabilities
import com.example.data.model.ExportProgressState
import com.example.data.model.ExportStatus
import com.example.data.model.StoryPreference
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
import com.example.ui.theme.formatBytes
import com.example.ui.theme.formatTimeMs
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportBottomSheet(
    clipTitle: String,
    aspectRatio: AspectRatioOption,
    durationMs: Long,
    cueCount: Int,
    capabilities: DeviceCapabilities,
    exportState: ExportProgressState,
    defaultPrefer1080p: Boolean,
    defaultBurnCaptions: Boolean,
    onStartExport: (Boolean, Boolean) -> Unit,
    onCancelExport: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var use1080p by remember { mutableStateOf(defaultPrefer1080p && capabilities.supportsAvc1080p30) }
    var burnCaptions by remember { mutableStateOf(defaultBurnCaptions && cueCount > 0) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF171A21),
        contentColor = PureIvory
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.export_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = PureIvory
                )
                StatusPill(
                    text = "${capabilities.recommendedResolutionLabel} READY",
                    color = MintSignal
                )
            }

            if (exportState.isExporting) {
                GlassBentoCard(accentTopGlow = EditorialIndigo) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(exportState.statusLabel, style = MaterialTheme.typography.titleMedium, color = PureIvory)
                        LinearProgressIndicator(
                            progress = { (exportState.progressPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50)),
                            color = EditorialIndigo,
                            trackColor = HairlineWhite,
                            strokeCap = StrokeCap.Round
                        )
                        Text(
                            text = "${exportState.progressPercent}% • H.264 / AAC • 30 FPS",
                            style = MaterialTheme.typography.labelSmall,
                            color = CoolSilver
                        )
                        exportState.thermalWarning?.let { warning ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = FilmGold, modifier = Modifier.size(16.dp))
                                Text(warning, style = MaterialTheme.typography.labelSmall, color = FilmGold)
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = onCancelExport,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("cancel_export_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(stringResource(R.string.export_cancel), color = MutedCoral)
                }
            } else if (exportState.completedMediaStoreUri != null) {
                val uri = Uri.parse(exportState.completedMediaStoreUri)
                GlassBentoCard(accentTopGlow = MintSignal) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MintSignal, modifier = Modifier.size(34.dp))
                        Column {
                            Text(stringResource(R.string.export_done_title), style = MaterialTheme.typography.titleMedium, color = PureIvory)
                            Text(
                                text = "${if (use1080p) "1080p" else "720p"} • 30 FPS • ${formatBytes(exportState.completedFileSize)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CoolSilver
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            val play = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(uri, "video/mp4")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            runCatching { context.startActivity(play) }
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MintSignal, contentColor = ObsidianMidnight),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.export_play))
                    }
                    OutlinedButton(
                        onClick = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "video/mp4"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            runCatching { context.startActivity(Intent.createChooser(share, "Share clip")) }
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.export_share), color = PureIvory)
                    }
                }
            } else {
                Text(
                    text = "$clipTitle • ${aspectRatio.label} • ${formatTimeMs(durationMs, true)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CoolSilver
                )

                if (exportState.errorMessage != null) {
                    GlassBentoCard(borderColor = MutedCoral, accentTopGlow = MutedCoral) {
                        Text(exportState.errorMessage, style = MaterialTheme.typography.bodyMedium, color = MutedCoral)
                    }
                }

                Text("Output Quality (30 FPS Hardware)", style = MaterialTheme.typography.labelLarge, color = CoolSilver)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = use1080p,
                        enabled = capabilities.supportsAvc1080p30,
                        onClick = { use1080p = true },
                        label = {
                            Text(if (capabilities.supportsAvc1080p30) "1080p • 30 FPS" else "1080p (Unsupported)")
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EditorialIndigo.copy(alpha = 0.25f),
                            selectedLabelColor = PureIvory
                        )
                    )
                    FilterChip(
                        selected = !use1080p,
                        onClick = { use1080p = false },
                        label = { Text("720p • 30 FPS") },
                        modifier = Modifier.weight(1f).height(48.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MintSignal.copy(alpha = 0.22f),
                            selectedLabelColor = MintSignal
                        )
                    )
                }

                GlassBentoCard(contentPadding = PaddingValues(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Burn In Animated Captions", style = MaterialTheme.typography.titleMedium, color = PureIvory)
                            Text(
                                text = if (cueCount > 0) "$cueCount cues styled onto video frames" else "No captions added to this clip",
                                style = MaterialTheme.typography.labelSmall,
                                color = CoolSilver
                            )
                        }
                        Switch(
                            checked = burnCaptions,
                            enabled = cueCount > 0,
                            onCheckedChange = { burnCaptions = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = EditorialIndigo)
                        )
                    }
                }

                Text(
                    text = "Encoder: ${capabilities.encoderName} • Thermal: ${capabilities.thermalStatusLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CoolSilver
                )

                Button(
                    onClick = { onStartExport(use1080p, burnCaptions) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("start_render_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EditorialIndigo,
                        contentColor = ObsidianMidnight
                    ),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.export_start))
                }
            }
        }
    }
}

@Composable
fun ExportsHistoryScreen(
    exports: List<ExportEntity>,
    onDeleteExport: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val dateFmt = remember { SimpleDateFormat("MMM d • HH:mm", Locale.US) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.saved_exports_title),
                style = MaterialTheme.typography.displayMedium,
                color = PureIvory
            )
        }

        if (exports.isEmpty()) {
            item {
                GlassBentoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, tint = FilmGold, modifier = Modifier.size(36.dp))
                        Text("No renders yet", style = MaterialTheme.typography.titleLarge, color = PureIvory)
                        Text(
                            text = stringResource(R.string.export_history_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = CoolSilver
                        )
                    }
                }
            }
        } else {
            items(exports, key = { it.id }) { exp ->
                val status = runCatching { ExportStatus.valueOf(exp.status) }.getOrDefault(ExportStatus.FAILED)
                val color = when (status) {
                    ExportStatus.COMPLETED -> MintSignal
                    ExportStatus.CANCELLED -> FilmGold
                    ExportStatus.FAILED -> MutedCoral
                }
                GlassBentoCard(contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(exp.clipTitle, style = MaterialTheme.typography.titleMedium, color = PureIvory)
                                Text(
                                    text = "${exp.projectTitle} • ${dateFmt.format(Date(exp.exportedAt))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CoolSilver
                                )
                            }
                            StatusPill(text = status.name, color = color)
                        }
                        Text(
                            text = "${exp.resolutionLabel} • ${exp.fps} FPS • ${formatTimeMs(exp.durationMs)} • ${formatBytes(exp.fileSizeBytes)}" +
                                if (exp.captionsBurnedIn) " • Captions" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = CoolSilver
                        )
                        exp.errorMessage?.let { msg ->
                            Text(msg, style = MaterialTheme.typography.labelSmall, color = MutedCoral)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (status == ExportStatus.COMPLETED && !exp.mediaStoreUri.isNullOrBlank()) {
                                val uri = Uri.parse(exp.mediaStoreUri)
                                IconButton(onClick = {
                                    val play = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(uri, "video/mp4")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    runCatching { context.startActivity(play) }
                                }) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = "Play export", tint = MintSignal)
                                }
                                IconButton(onClick = {
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "video/mp4"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    runCatching { context.startActivity(Intent.createChooser(share, "Share video")) }
                                }) {
                                    Icon(Icons.Default.Share, contentDescription = "Share export", tint = EditorialIndigo)
                                }
                            }
                            IconButton(onClick = { onDeleteExport(exp.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove history item", tint = MutedCoral)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    preferences: StudioPreferences,
    capabilities: DeviceCapabilities,
    isOnline: Boolean,
    cacheBytes: Long,
    onUpdateAspectRatio: (AspectRatioOption) -> Unit,
    onUpdateStoryPreference: (StoryPreference) -> Unit,
    onUpdatePrefer1080p: (Boolean) -> Unit,
    onUpdateBurnCaptions: (Boolean) -> Unit,
    onUpdateSafeZone: (Boolean) -> Unit,
    onClearCache: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.displayMedium, color = PureIvory)
                Text("${stringResource(R.string.app_name)} • ${stringResource(R.string.version_label)}", style = MaterialTheme.typography.bodyMedium, color = CoolSilver)
            }
        }

        // Security & AI Architecture card
        item {
            GlassBentoCard(accentTopGlow = EditorialIndigo) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Security, contentDescription = null, tint = MintSignal, modifier = Modifier.size(20.dp))
                        Text("Keyless AI Engine", style = MaterialTheme.typography.titleMedium, color = PureIvory)
                    }
                    Text(
                        text = if (isOnline) "Connected via Firebase AI Logic (Spark no-billing tier). App Check uses reCAPTCHA Essentials (free up to 10,000 monthly org assessments) now, with Google Play Integrity API planned for Play Store release. Zero API keys stored in the APK."
                        else "Offline — local timeline editing, caption styling, transitions, and Media3 export remain available.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CoolSilver
                    )
                    Text(
                        text = stringResource(R.string.ai_privacy_notice),
                        style = MaterialTheme.typography.labelSmall,
                        color = FilmGold
                    )
                }
            }
        }

        // Defaults card
        item {
            GlassBentoCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Default Studio Preferences", style = MaterialTheme.typography.titleMedium, color = PureIvory)
                    Text("Aspect Ratio", style = MaterialTheme.typography.labelSmall, color = CoolSilver)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AspectRatioOption.entries.forEach { ratio ->
                            FilterChip(
                                selected = preferences.defaultAspectRatio == ratio,
                                onClick = { onUpdateAspectRatio(ratio) },
                                label = { Text(ratio.label) },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                    Text("Storytelling Mode", style = MaterialTheme.typography.labelSmall, color = CoolSilver)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StoryPreference.entries.forEach { pref ->
                            FilterChip(
                                selected = preferences.defaultStoryPreference == pref,
                                onClick = { onUpdateStoryPreference(pref) },
                                label = { Text(pref.label.substringBefore(" ")) },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                    ToggleRow("Prefer 1080p • 30 FPS export", preferences.prefer1080p, onUpdatePrefer1080p)
                    ToggleRow("Burn captions into exports by default", preferences.burnCaptionsByDefault, onUpdateBurnCaptions)
                    ToggleRow("Show social safe-zone guides", preferences.showSafeZoneGuides, onUpdateSafeZone)
                }
            }
        }

        // Hardware Diagnostics
        item {
            GlassBentoCard {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Memory, contentDescription = null, tint = FilmGold, modifier = Modifier.size(20.dp))
                        Text("Device Encoder & Thermal Probe", style = MaterialTheme.typography.titleMedium, color = PureIvory)
                    }
                    Text("Encoder: ${capabilities.encoderName}", style = MaterialTheme.typography.labelSmall, color = CoolSilver)
                    Text("1080p/30fps AVC: ${if (capabilities.supportsAvc1080p30) "Supported" else "Fallback to 720p"}", style = MaterialTheme.typography.labelSmall, color = PureIvory)
                    Text("Available RAM: ${capabilities.availableRamMb} MB • Thermal: ${capabilities.thermalStatusLabel}", style = MaterialTheme.typography.labelSmall, color = CoolSilver)
                }
            }
        }

        // Cache Management
        item {
            GlassBentoCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Temporary Cache", style = MaterialTheme.typography.titleMedium, color = PureIvory)
                        Text(
                            text = "${formatBytes(cacheBytes)} of audio chunks & staging files",
                            style = MaterialTheme.typography.labelSmall,
                            color = CoolSilver
                        )
                    }
                    OutlinedButton(
                        onClick = onClearCache,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("clear_cache_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Clear", color = PureIvory)
                    }
                }
            }
        }

        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 4.dp)
            ) {
                Icon(Icons.Outlined.Info, contentDescription = null, tint = CoolSilver, modifier = Modifier.size(15.dp))
                Text(
                    text = "Local-only persistence via Room. Zero paid subscriptions or cloud accounts.",
                    style = MaterialTheme.typography.labelSmall,
                    color = CoolSilver
                )
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = PureIvory, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = EditorialIndigo)
        )
    }
}
