package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.local.CaptionPresetEntity
import com.example.data.local.ClipEntity
import com.example.data.model.AspectRatioOption
import com.example.data.model.CaptionAnimation
import com.example.data.model.CaptionFontOption
import com.example.data.model.CaptionStyle
import com.example.data.model.EditEffectsSpec
import com.example.data.model.StoryType
import com.example.data.model.VideoFilterPreset
import com.example.data.model.parseHexColor
import com.example.ui.theme.AnimatedMomentraFilterChip
import com.example.ui.theme.CoolSilver
import com.example.ui.theme.EditorialIndigo
import com.example.ui.theme.FilmGold
import com.example.ui.theme.GlassBentoCard
import com.example.ui.theme.HairlineWhite
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.MintSignal
import com.example.ui.theme.MomentraMotion
import com.example.ui.theme.PureIvory
import com.example.ui.theme.StatusPill

private val captionColorSwatches = listOf(
    "#F7F7F8", "#FF5A4E", "#FF7A70", "#FBBF24", "#34D399", "#FFFFFF", "#0F1012"
)

@Composable
fun EditorStyleTab(
    style: CaptionStyle,
    presets: List<CaptionPresetEntity>,
    onUpdateStyle: (CaptionStyle) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Caption Presets", style = MaterialTheme.typography.labelLarge, color = CoolSilver)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEachIndexed { index, preset ->
                    val pStyle = remember(preset.styleJson) { CaptionStyle.fromJson(preset.styleJson) }
                    val selected = style.presetName == preset.name
                    AnimatedMomentraFilterChip(
                        selected = selected,
                        onClick = { onUpdateStyle(pStyle.copy(verticalPositionFraction = style.verticalPositionFraction)) },
                        label = preset.name,
                        index = index,
                        modifier = Modifier.height(48.dp),
                        selectedContainerColor = EditorialIndigo.copy(alpha = 0.26f),
                        selectedLabelColor = PureIvory,
                        unselectedLabelColor = CoolSilver,
                        selectedBorderColor = EditorialIndigo.copy(alpha = 0.6f)
                    )
                }
            }
        }

        item {
            Text("Animation", style = MaterialTheme.typography.labelLarge, color = CoolSilver)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CaptionAnimation.entries.forEachIndexed { index, anim ->
                    AnimatedMomentraFilterChip(
                        selected = style.animation == anim,
                        onClick = { onUpdateStyle(style.copy(animation = anim)) },
                        label = anim.label,
                        index = index,
                        modifier = Modifier.height(48.dp),
                        selectedContainerColor = FilmGold.copy(alpha = 0.22f),
                        selectedLabelColor = FilmGold,
                        unselectedLabelColor = CoolSilver,
                        selectedBorderColor = FilmGold.copy(alpha = 0.55f)
                    )
                }
            }
        }

        item {
            Text("Font Family (Bundled Offline)", style = MaterialTheme.typography.labelLarge, color = CoolSilver)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CaptionFontOption.entries.forEachIndexed { index, font ->
                    AnimatedMomentraFilterChip(
                        selected = style.fontKey == font.key,
                        onClick = { onUpdateStyle(style.copy(fontKey = font.key)) },
                        label = font.label,
                        index = index,
                        modifier = Modifier.height(48.dp),
                        selectedContainerColor = EditorialIndigo.copy(alpha = 0.22f),
                        selectedLabelColor = PureIvory,
                        unselectedLabelColor = CoolSilver,
                        selectedBorderColor = EditorialIndigo.copy(alpha = 0.55f)
                    )
                }
            }
        }

        item {
            GlassBentoCard(contentPadding = PaddingValues(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Text Color", style = MaterialTheme.typography.labelLarge, color = CoolSilver)
                    ColorSwatchRow(
                        selectedHex = style.textColorHex,
                        onSelect = { onUpdateStyle(style.copy(textColorHex = it)) }
                    )
                    Text("Active Word Highlight", style = MaterialTheme.typography.labelLarge, color = CoolSilver)
                    ColorSwatchRow(
                        selectedHex = style.highlightColorHex,
                        onSelect = { onUpdateStyle(style.copy(highlightColorHex = it)) }
                    )
                }
            }
        }

        item {
            GlassBentoCard(contentPadding = PaddingValues(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Size • ${style.fontSizeSp.toInt()} sp", style = MaterialTheme.typography.labelMedium, color = PureIvory)
                    Slider(
                        value = style.fontSizeSp,
                        onValueChange = { onUpdateStyle(style.copy(fontSizeSp = it)) },
                        valueRange = 16f..36f,
                        colors = SliderDefaults.colors(thumbColor = EditorialIndigo, activeTrackColor = EditorialIndigo)
                    )

                    Text("Vertical Position • ${(style.verticalPositionFraction * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = PureIvory)
                    Slider(
                        value = style.verticalPositionFraction,
                        onValueChange = { onUpdateStyle(style.copy(verticalPositionFraction = it)) },
                        valueRange = 0.14f..0.88f,
                        colors = SliderDefaults.colors(thumbColor = FilmGold, activeTrackColor = FilmGold)
                    )

                    Text("Backdrop Box Opacity • ${(style.boxAlpha * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = PureIvory)
                    Slider(
                        value = style.boxAlpha,
                        onValueChange = { onUpdateStyle(style.copy(boxAlpha = it)) },
                        valueRange = 0f..0.9f
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Uppercase Display", style = MaterialTheme.typography.titleMedium, color = PureIvory)
                        Switch(
                            checked = style.uppercase,
                            onCheckedChange = { onUpdateStyle(style.copy(uppercase = it)) },
                            colors = SwitchDefaults.colors(checkedTrackColor = EditorialIndigo)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorSwatchRow(selectedHex: String, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        captionColorSwatches.forEach { hex ->
            val selected = selectedHex.equals(hex, ignoreCase = true)
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(parseHexColor(hex, Color.White))
                    .border(
                        width = if (selected) 3.dp else 1.dp,
                        color = if (selected) EditorialIndigo else HairlineWhite,
                        shape = CircleShape
                    )
                    .clickable { onSelect(hex) }
            )
        }
    }
}

@Composable
fun EditorCropTab(
    currentRatio: AspectRatioOption,
    sourceWidth: Int,
    sourceHeight: Int,
    onApplyAspectAndCrop: (AspectRatioOption, Float, Float, Float) -> Unit
) {
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var selectedRatio by remember(currentRatio) { mutableStateOf(currentRatio) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Aspect Ratio Conversion", style = MaterialTheme.typography.labelLarge, color = CoolSilver)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AspectRatioOption.entries.forEachIndexed { index, ratio ->
                    AnimatedMomentraFilterChip(
                        selected = selectedRatio == ratio,
                        onClick = {
                            selectedRatio = ratio
                            onApplyAspectAndCrop(ratio, panX, panY, zoom)
                        },
                        label = ratio.label,
                        index = index,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        selectedContainerColor = FilmGold.copy(alpha = 0.24f),
                        selectedLabelColor = FilmGold,
                        unselectedLabelColor = CoolSilver,
                        selectedBorderColor = FilmGold.copy(alpha = 0.55f)
                    )
                }
            }
        }

        item {
            GlassBentoCard(contentPadding = PaddingValues(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Source: ${sourceWidth}×${sourceHeight} → Output: ${selectedRatio.width1080}×${selectedRatio.height1080}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MintSignal
                    )
                    Text("Zoom • ${"%.2f".format(zoom)}×", style = MaterialTheme.typography.labelMedium, color = PureIvory)
                    Slider(
                        value = zoom,
                        onValueChange = { zoom = it },
                        onValueChangeFinished = { onApplyAspectAndCrop(selectedRatio, panX, panY, zoom) },
                        valueRange = 1f..2.2f,
                        colors = SliderDefaults.colors(thumbColor = EditorialIndigo, activeTrackColor = EditorialIndigo)
                    )
                    Text("Horizontal Frame Pan", style = MaterialTheme.typography.labelMedium, color = PureIvory)
                    Slider(
                        value = panX,
                        onValueChange = { panX = it },
                        onValueChangeFinished = { onApplyAspectAndCrop(selectedRatio, panX, panY, zoom) },
                        valueRange = -1f..1f
                    )
                    Text("Vertical Frame Pan", style = MaterialTheme.typography.labelMedium, color = PureIvory)
                    Slider(
                        value = panY,
                        onValueChange = { panY = it },
                        onValueChangeFinished = { onApplyAspectAndCrop(selectedRatio, panX, panY, zoom) },
                        valueRange = -1f..1f
                    )
                }
            }
        }
    }
}

@Composable
fun EditorClipsTab(
    clips: List<ClipEntity>,
    currentClipId: Long,
    onSwitchClip: (Long) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(clips, key = { it.id }) { item ->
            val selected = item.id == currentClipId
            val type = runCatching { StoryType.valueOf(item.storyType) }.getOrDefault(StoryType.MANUAL)
            val color = when (type) {
                StoryType.COMPLETE_STORY -> MintSignal
                StoryType.OPEN_LOOP -> FilmGold
                StoryType.MANUAL -> EditorialIndigo
            }
            GlassBentoCard(
                onClick = { if (!selected) onSwitchClip(item.id) },
                accentTopGlow = if (selected) color else null,
                contentPadding = PaddingValues(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(item.title, style = MaterialTheme.typography.titleMedium, color = PureIvory)
                        StatusPill(text = type.label.uppercase(), color = color)
                    }
                    if (selected) {
                        StatusPill("ACTIVE", EditorialIndigo)
                    }
                }
            }
        }
    }
}

@Composable
fun EditorFxTab(
    effects: EditEffectsSpec,
    segmentCount: Int,
    onUpdateEffects: (EditEffectsSpec) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            val reducedMotion = LocalReducedMotion.current
            Text("Color Look (Media3 Native Effects)", style = MaterialTheme.typography.labelLarge, color = CoolSilver)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VideoFilterPreset.entries.forEachIndexed { index, preset ->
                    val selected = effects.filterPreset == preset
                    AnimatedMomentraFilterChip(
                        selected = selected,
                        onClick = { onUpdateEffects(effects.copy(filterPreset = preset)) },
                        label = preset.label,
                        index = index,
                        modifier = Modifier.height(48.dp),
                        selectedContainerColor = EditorialIndigo.copy(alpha = 0.25f),
                        selectedLabelColor = PureIvory,
                        unselectedLabelColor = CoolSilver,
                        selectedBorderColor = EditorialIndigo.copy(alpha = 0.58f)
                    )
                }
            }
            AnimatedContent(
                targetState = effects.filterPreset.description,
                transitionSpec = {
                    if (reducedMotion) fadeIn(snap()) togetherWith fadeOut(snap())
                    else (fadeIn(tween(200)) + slideInVertically(
                        initialOffsetY = { it / 2 },
                        animationSpec = MomentraMotion.fluidSpring(false)
                    )) togetherWith (fadeOut(tween(140)) + slideOutVertically(
                        targetOffsetY = { -it / 2 },
                        animationSpec = tween(140)
                    ))
                },
                label = "fx_filter_description",
                modifier = Modifier.padding(top = 4.dp)
            ) { description ->
                Text(
                    text = description,
                    style = MaterialTheme.typography.labelSmall,
                    color = CoolSilver
                )
            }
        }

        item {
            GlassBentoCard(contentPadding = PaddingValues(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Transitions", style = MaterialTheme.typography.labelLarge, color = CoolSilver)
                    Text("Fade-In from Black • ${effects.fadeInMs} ms", style = MaterialTheme.typography.labelMedium, color = PureIvory)
                    Slider(
                        value = effects.fadeInMs.toFloat(),
                        onValueChange = { onUpdateEffects(effects.copy(fadeInMs = it.toInt())) },
                        valueRange = 0f..1500f,
                        steps = 14,
                        colors = SliderDefaults.colors(thumbColor = EditorialIndigo, activeTrackColor = EditorialIndigo)
                    )
                    Text("Fade-Out to Black • ${effects.fadeOutMs} ms", style = MaterialTheme.typography.labelMedium, color = PureIvory)
                    Slider(
                        value = effects.fadeOutMs.toFloat(),
                        onValueChange = { onUpdateEffects(effects.copy(fadeOutMs = it.toInt())) },
                        valueRange = 0f..1500f,
                        steps = 14,
                        colors = SliderDefaults.colors(thumbColor = EditorialIndigo, activeTrackColor = EditorialIndigo)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Dip-to-Black Between Cuts", style = MaterialTheme.typography.titleMedium, color = PureIvory)
                            Text(
                                text = if (segmentCount > 1) "Smooth 250ms black dip at $segmentCount segment joins"
                                else "Split a segment to preview inter-cut dips",
                                style = MaterialTheme.typography.labelSmall,
                                color = CoolSilver
                            )
                        }
                        Switch(
                            checked = effects.dipToBlack,
                            onCheckedChange = { onUpdateEffects(effects.copy(dipToBlack = it)) },
                            colors = SwitchDefaults.colors(checkedTrackColor = EditorialIndigo)
                        )
                    }
                }
            }
        }

        item {
            GlassBentoCard(contentPadding = PaddingValues(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Fine Tone Trim", style = MaterialTheme.typography.labelLarge, color = CoolSilver)
                    Text(
                        text = "Contrast • ${"%+.0f%%".format(effects.contrast * 100f)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = PureIvory
                    )
                    Slider(
                        value = effects.contrast,
                        onValueChange = { onUpdateEffects(effects.copy(contrast = it)) },
                        valueRange = -0.5f..0.5f,
                        colors = SliderDefaults.colors(thumbColor = FilmGold, activeTrackColor = FilmGold)
                    )
                    Text(
                        text = "Saturation • ${"%+.0f%%".format(effects.saturation * 100f)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = PureIvory
                    )
                    Slider(
                        value = effects.saturation,
                        onValueChange = { onUpdateEffects(effects.copy(saturation = it)) },
                        valueRange = -1f..0.5f
                    )
                }
            }
        }
    }
}
