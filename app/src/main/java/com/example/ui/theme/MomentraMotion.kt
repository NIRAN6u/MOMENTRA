package com.example.ui.theme

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Shared motion specs tuned for Reference Video 1's fluid spring behavior.
 * Automatically degrades to instant snap() when Android reduced motion is enabled.
 */
object MomentraMotion {
    const val FLUID_DAMPING = 0.74f
    const val FLUID_STIFFNESS = 360f
    const val PRESS_DAMPING = 0.70f
    const val PRESS_STIFFNESS = 520f
    const val STAGGER_STEP_MS = 38L

    fun <T> fluidSpring(reducedMotion: Boolean): FiniteAnimationSpec<T> =
        if (reducedMotion) snap()
        else spring(dampingRatio = FLUID_DAMPING, stiffness = FLUID_STIFFNESS)

    fun <T> pressSpring(reducedMotion: Boolean): FiniteAnimationSpec<T> =
        if (reducedMotion) snap()
        else spring(dampingRatio = PRESS_DAMPING, stiffness = PRESS_STIFFNESS)

    fun <T> gentleTween(reducedMotion: Boolean, durationMs: Int = 220): AnimationSpec<T> =
        if (reducedMotion) snap()
        else tween(durationMillis = durationMs)
}

/**
 * Smooth staggered fade + slight drift + subtle scale reveal using graphicsLayer only
 * so scrolling and parent layout measurements stay untouched at 60 FPS.
 */
fun Modifier.staggeredEntrance(
    index: Int,
    visible: Boolean = true,
    offsetYDp: Float = 8f,
    offsetXDp: Float = 0f,
    scaleFrom: Float = 0.96f
): Modifier = composed {
    val reducedMotion = LocalReducedMotion.current
    val density = LocalDensity.current
    var started by remember { mutableStateOf(reducedMotion || !visible) }

    LaunchedEffect(visible, reducedMotion) {
        if (reducedMotion) {
            started = true
        } else if (visible) {
            delay((index.coerceAtLeast(0).coerceAtMost(8)) * MomentraMotion.STAGGER_STEP_MS)
            started = true
        } else {
            started = false
        }
    }

    val spec = MomentraMotion.fluidSpring<Float>(reducedMotion)
    val alpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 220),
        label = "stagger_alpha"
    )
    val progress by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = spec,
        label = "stagger_progress"
    )

    val txPx = with(density) { (offsetXDp * (1f - progress)).dp.toPx() }
    val tyPx = with(density) { (offsetYDp * (1f - progress)).dp.toPx() }
    val scale = scaleFrom + (1f - scaleFrom) * progress

    this.graphicsLayer {
        this.alpha = alpha
        translationX = txPx
        translationY = tyPx
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Tactile spring press scale applied purely on the GPU render layer.
 */
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.94f,
    selectedScaleBoost: Float = 1f
): Modifier = composed {
    val reducedMotion = LocalReducedMotion.current
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) pressedScale else selectedScaleBoost,
        animationSpec = MomentraMotion.pressSpring(reducedMotion),
        label = "press_scale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Drop-in animated wrapper around Material 3 FilterChip keeping the exact existing
 * layout, colors, typography, and 48.dp touch target while adding fluid spring feedback,
 * smooth color interpolation, and an animated selection checkmark.
 */
@Composable
fun AnimatedMomentraFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    index: Int = 0,
    staggerHorizontal: Boolean = true,
    selectedContainerColor: Color = SignalCoral.copy(alpha = 0.22f),
    unselectedContainerColor: Color = Color.Transparent,
    selectedLabelColor: Color = TextPrimary,
    unselectedLabelColor: Color = TextSecondary,
    selectedBorderColor: Color = SignalCoral.copy(alpha = 0.55f),
    unselectedBorderColor: Color = HairlineWhite,
    showCheckmark: Boolean = true
) {
    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val colorSpec = MomentraMotion.gentleTween<Color>(reducedMotion, 200)

    val containerColor by animateColorAsState(
        targetValue = if (selected) selectedContainerColor else unselectedContainerColor,
        animationSpec = colorSpec,
        label = "chip_bg"
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) selectedLabelColor else unselectedLabelColor,
        animationSpec = colorSpec,
        label = "chip_label"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) selectedBorderColor else unselectedBorderColor,
        animationSpec = colorSpec,
        label = "chip_border"
    )
    val borderWidth by animateDpAsState(
        targetValue = 1.dp,
        animationSpec = if (reducedMotion) snap() else spring(stiffness = Spring.StiffnessMediumLow),
        label = "chip_border_w"
    )

    FilterChip(
        selected = selected,
        onClick = onClick,
        interactionSource = interactionSource,
        label = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showCheckmark) {
                    AnimatedVisibility(
                        visible = selected,
                        enter = if (reducedMotion) fadeIn(snap())
                        else fadeIn(tween(180)) +
                            scaleIn(initialScale = 0.55f, animationSpec = MomentraMotion.fluidSpring(false)) +
                            expandHorizontally(expandFrom = Alignment.Start, animationSpec = MomentraMotion.fluidSpring(false)),
                        exit = if (reducedMotion) fadeOut(snap())
                        else fadeOut(tween(130)) +
                            scaleOut(targetScale = 0.55f, animationSpec = tween(130)) +
                            shrinkHorizontally(shrinkTowards = Alignment.Start, animationSpec = tween(150))
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = labelColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                        }
                    }
                }
                Text(
                    text = label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = containerColor,
            labelColor = labelColor,
            selectedContainerColor = containerColor,
            selectedLabelColor = labelColor
        ),
        border = BorderStroke(borderWidth, borderColor),
        modifier = modifier
            .staggeredEntrance(
                index = index,
                offsetXDp = if (staggerHorizontal) 8f else 0f,
                offsetYDp = if (staggerHorizontal) 0f else 6f,
                scaleFrom = 0.95f
            )
            .pressScale(
                interactionSource = interactionSource,
                pressedScale = 0.93f,
                selectedScaleBoost = if (selected && !reducedMotion) 1.02f else 1f
            )
    )
}
