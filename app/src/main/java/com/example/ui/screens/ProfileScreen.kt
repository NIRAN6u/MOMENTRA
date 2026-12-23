package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ExportEntity
import com.example.data.local.StudioPreferences
import com.example.data.model.AspectRatioOption
import com.example.data.model.DeviceCapabilities
import com.example.data.model.ExportStatus
import com.example.data.model.StoryPreference
import com.example.ui.theme.AmberCaution
import com.example.ui.theme.CanvasVoid
import com.example.ui.theme.GlassBentoCard
import com.example.ui.theme.HairlineWhite
import com.example.ui.theme.MintSignal
import com.example.ui.theme.MutedCoral
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SoftCoral
import com.example.ui.theme.StatusPill
import com.example.ui.theme.SurfaceDeep
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.formatBytes
import com.example.ui.theme.formatTimeMs
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ProfileSection(val label: String) {
    EXPORTS("Exports"),
    SETTINGS("Settings")
}

@Composable
fun ProfileScreen(
    initialSection: ProfileSection = ProfileSection.EXPORTS,
    projectCount: Int,
    clipCount: Int,
    exports: List<ExportEntity>,
    preferences: StudioPreferences,
    capabilities: DeviceCapabilities,
    isOnline: Boolean,
    cacheBytes: Long,
    onDeleteExport: (Long) -> Unit,
    onUpdateAspectRatio: (AspectRatioOption) -> Unit,
    onUpdateStoryPreference: (StoryPreference) -> Unit,
    onUpdatePrefer1080p: (Boolean) -> Unit,
    onUpdateBurnCaptions: (Boolean) -> Unit,
    onUpdateSafeZone: (Boolean) -> Unit,
    onClearCache: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val dateFmt = remember { SimpleDateFormat("MMM d • HH:mm", Locale.US) }
    var activeSection by remember(initialSection) { mutableStateOf(initialSection) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 118.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text("Profile & Studio", style = MaterialTheme.typography.displayMedium, color = TextPrimary)
                Text("${stringResource(R.string.app_name)} • ${stringResource(R.string.version_label)}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
        }

        // Studio Overview Bento Card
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
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Local Creator Workspace", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                            Text("No paid billing • Zero API keys in APK", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        StatusPill(
                            text = if (isOnline) "ONLINE" else "LOCAL",
                            color = if (isOnline) MintSignal else AmberCaution
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ProfileStatTile("Projects", "$projectCount", Modifier.weight(1f))
                        ProfileStatTile("Clips", "$clipCount", Modifier.weight(1f))
                        ProfileStatTile("Renders", "${exports.count { it.status == ExportStatus.COMPLETED.name }}", Modifier.weight(1f))
                    }
                }
            }
        }

        // Segmented glass switcher (Exports | Settings)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceDeep)
                    .border(1.dp, HairlineWhite, RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ProfileSection.entries.forEach { section ->
                    val selected = activeSection == section
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) SignalCoral else androidx.compose.ui.graphics.Color.Transparent)
                            .clickable { activeSection = section }
                            .testTag("profile_tab_${section.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (section == ProfileSection.EXPORTS) "${section.label} (${exports.size})" else section.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) CanvasVoid else TextSecondary
                        )
                    }
                }
            }
        }

        if (activeSection == ProfileSection.EXPORTS) {
            if (exports.isEmpty()) {
                item {
                    GlassBentoCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, tint = SoftCoral, modifier = Modifier.size(34.dp))
                            Text("No exports yet", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                            Text(
                                text = stringResource(R.string.export_history_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
            } else {
                items(exports, key = { it.id }) { exp ->
                    val status = runCatching { ExportStatus.valueOf(exp.status) }.getOrDefault(ExportStatus.FAILED)
                    val color = when (status) {
                        ExportStatus.COMPLETED -> MintSignal
                        ExportStatus.CANCELLED -> AmberCaution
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
                                    Text(exp.clipTitle, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text(
                                        text = "${exp.projectTitle} • ${dateFmt.format(Date(exp.exportedAt))}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                                StatusPill(text = status.name, color = color)
                            }
                            Text(
                                text = "${exp.resolutionLabel} • ${exp.fps} FPS • ${formatTimeMs(exp.durationMs)} • ${formatBytes(exp.fileSizeBytes)}" +
                                    if (exp.captionsBurnedIn) " • Captions" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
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
                                        Icon(Icons.Default.Share, contentDescription = "Share export", tint = SignalCoral)
                                    }
                                }
                                IconButton(onClick = { onDeleteExport(exp.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove export history", tint = MutedCoral)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Settings section
            item {
                GlassBentoCard(accentTopGlow = MintSignal) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.Security, contentDescription = null, tint = MintSignal, modifier = Modifier.size(18.dp))
                            Text("Keyless AI & App Check", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        Text(
                            text = if (isOnline) "Firebase AI Logic (Spark no-billing tier). App Check uses reCAPTCHA Essentials (10,000 free monthly org assessments) now, with Play Integrity API for Play Store release."
                            else "Offline — local editing, captioning, transitions, and Media3 export stay available.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Text(
                            text = stringResource(R.string.ai_privacy_notice),
                            style = MaterialTheme.typography.labelSmall,
                            color = SoftCoral
                        )
                    }
                }
            }

            item {
                GlassBentoCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Default Studio Preferences", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text("ASPECT RATIO", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AspectRatioOption.entries.forEach { ratio ->
                                FilterChip(
                                    selected = preferences.defaultAspectRatio == ratio,
                                    onClick = { onUpdateAspectRatio(ratio) },
                                    label = { Text(ratio.label) },
                                    modifier = Modifier.height(48.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SignalCoral.copy(alpha = 0.22f),
                                        selectedLabelColor = TextPrimary
                                    )
                                )
                            }
                        }
                        Text("STORY MODE", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StoryPreference.entries.forEach { pref ->
                                FilterChip(
                                    selected = preferences.defaultStoryPreference == pref,
                                    onClick = { onUpdateStoryPreference(pref) },
                                    label = { Text(pref.label.substringBefore(" ")) },
                                    modifier = Modifier.height(48.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SignalCoral.copy(alpha = 0.22f),
                                        selectedLabelColor = TextPrimary
                                    )
                                )
                            }
                        }
                        ProfileToggleRow("Prefer 1080p • 30 FPS export", preferences.prefer1080p, onUpdatePrefer1080p)
                        ProfileToggleRow("Burn captions into exports", preferences.burnCaptionsByDefault, onUpdateBurnCaptions)
                        ProfileToggleRow("Show safe-zone guides", preferences.showSafeZoneGuides, onUpdateSafeZone)
                    }
                }
            }

            item {
                GlassBentoCard {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.Memory, contentDescription = null, tint = SoftCoral, modifier = Modifier.size(18.dp))
                            Text("Hardware Encoder & Thermal Probe", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        Text("Encoder: ${capabilities.encoderName}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Text("1080p/30fps AVC: ${if (capabilities.supportsAvc1080p30) "Supported" else "Fallback to 720p"}", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                        Text("Available RAM: ${capabilities.availableRamMb} MB • Thermal: ${capabilities.thermalStatusLabel}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
            }

            item {
                GlassBentoCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Temporary Cache", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("${formatBytes(cacheBytes)} audio chunks & staging", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        OutlinedButton(
                            onClick = onClearCache,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("clear_cache_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Clear", color = TextPrimary)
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
                    Icon(Icons.Outlined.Info, contentDescription = null, tint = TextMuted, modifier = Modifier.size(14.dp))
                    Text("All projects & edits remain private on-device via Room.", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
            }
        }
    }
}

@Composable
private fun ProfileStatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(CanvasVoid.copy(alpha = 0.65f))
            .border(1.dp, HairlineWhite, RoundedCornerShape(12.dp))
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}

@Composable
private fun ProfileToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = SignalCoral)
        )
    }
}
