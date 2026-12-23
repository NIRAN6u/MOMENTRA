package com.example.ui.theme

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.Locale

/**
 * CompositionLocal reflecting the Android system animator duration scale.
 * When true, motion transitions snap cleanly for accessibility / battery saving.
 */
val LocalReducedMotion = compositionLocalOf { false }

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        try {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            scale <= 0.05f
        } catch (_: Exception) {
            false
        }
    }
}

/**
 * Determines whether native RenderEffect blur is safe to enable (Android 12+ and non-low-RAM).
 */
fun canUseNativeGlassBlur(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
    return try {
        val am = context.getSystemService(ActivityManager::class.java)
        am != null && !am.isLowRamDevice
    } catch (_: Exception) {
        false
    }
}

/**
 * Deep cinematic backdrop (#090A0D) with ultra-restrained charcoal & top-right coral atmosphere.
 */
@Composable
fun AmbientStudioBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0E1015), CanvasVoid, DeepVoid)
                )
            )
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(AmbientCharcoalTop.copy(alpha = 0.58f), Color.Transparent),
                        center = Offset(size.width * 0.16f, size.height * 0.03f),
                        radius = size.maxDimension * 0.48f
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(SignalCoralGlow.copy(alpha = 0.11f), Color.Transparent),
                        center = Offset(size.width * 0.92f, size.height * 0.12f),
                        radius = size.maxDimension * 0.34f
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(AmbientCharcoalSide.copy(alpha = 0.42f), Color.Transparent),
                        center = Offset(size.width * 0.08f, size.height * 0.92f),
                        radius = size.maxDimension * 0.42f
                    )
                )
            },
        content = content
    )
}

/**
 * Tier 1 Floating Glass Chrome (used selectively for bottom nav, floating playback pill,
 * contextual toolbars, and AI overlay strips). Applies controlled native RenderEffect blur
 * layer on Android 12+ non-low-RAM devices with a crisp translucent charcoal fallback.
 */
@Composable
fun FloatingGlassBar(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    borderAccent: Color? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val context = LocalContext.current
    val useNativeBlur = remember(context) { canUseNativeGlassBlur(context) }
    val fillAlpha = if (useNativeBlur) 0.72f else 0.90f
    val borderBrush = Brush.verticalGradient(
        colors = listOf(
            (borderAccent ?: Color.White).copy(alpha = if (borderAccent != null) 0.42f else 0.18f),
            HairlineWhite.copy(alpha = 0.06f)
        )
    )

    Box(
        modifier = modifier
            .shadow(elevation = 14.dp, shape = shape, ambientColor = Color.Black.copy(alpha = 0.65f), spotColor = Color.Black.copy(alpha = 0.65f))
            .clip(shape)
    ) {
        // Subtle frosted backdrop layer strictly behind the bar content so icons/text remain razor sharp.
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    if (useNativeBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val blur: RenderEffect = android.graphics.RenderEffect
                            .createBlurEffect(28f, 28f, android.graphics.Shader.TileMode.CLAMP)
                            .asComposeRenderEffect()
                        renderEffect = blur
                    }
                }
                .background(SurfaceElevated.copy(alpha = fillAlpha))
        )
        // Sharp foreground glass sheen & hairline border
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.06f), Color.Transparent)
                    )
                )
                .border(BorderStroke(1.dp, borderBrush), shape)
        )
        Box(modifier = Modifier.padding(contentPadding), content = content)
    }
}

/**
 * Tier 2 Editorial Bento Panel — crisp layered charcoal surface with hairline border
 * and zero per-card blur for rock-solid 60 fps scrolling.
 */
@Composable
fun GlassBentoCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(18.dp),
    containerAlpha: Float = 0.90f,
    borderColor: Color = HairlineWhite,
    accentTopGlow: Color? = null,
    elevated: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null && !reducedMotion) 0.985f else 1f,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.80f, stiffness = 500f),
        label = "bento_press_scale"
    )
    val baseSurface = if (elevated) SurfaceElevated else SurfaceDeep
    val borderBrush = Brush.verticalGradient(
        colors = listOf(
            (accentTopGlow ?: Color.White).copy(alpha = if (accentTopGlow != null) 0.44f else 0.13f),
            borderColor.copy(alpha = 0.06f)
        )
    )
    val clickMod = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = androidx.compose.material3.ripple(color = SignalCoral.copy(alpha = 0.22f)),
            onClick = onClick
        )
    } else Modifier

    Surface(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .border(BorderStroke(1.dp, borderBrush), shape)
            .then(clickMod),
        color = baseSurface.copy(alpha = containerAlpha),
        shape = shape,
        tonalElevation = 0.dp
    ) {
        Box(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.035f), Color.Transparent)
                    )
                )
                .padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(50)
    val clickMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    Row(
        modifier = modifier
            .clip(shape)
            .background(color.copy(alpha = 0.13f))
            .border(1.dp, color.copy(alpha = 0.34f), shape)
            .then(clickMod)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(12.dp)
            )
            Spacer(Modifier.width(5.dp))
        } else {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1
        )
    }
}

@Composable
fun GlassIconBadge(
    icon: ImageVector,
    tint: Color,
    size: Dp = 38.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(tint.copy(alpha = 0.12f))
            .border(1.dp, tint.copy(alpha = 0.28f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(size * 0.50f)
        )
    }
}

fun formatTimeMs(ms: Long, includeTenths: Boolean = false): String {
    val safe = ms.coerceAtLeast(0L)
    val totalSeconds = safe / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return if (includeTenths) {
        val tenths = (safe % 1000L) / 100L
        String.format(Locale.US, "%02d:%02d.%d", minutes, seconds, tenths)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

fun formatRelativeTime(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    val diff = (nowMs - timestampMs).coerceAtLeast(0L)
    val minutes = diff / 60_000L
    val hours = diff / 3_600_000L
    val days = diff / 86_400_000L
    return when {
        minutes < 1 -> "Just now"
        minutes < 60 -> "${minutes}m ago"
        hours < 24 -> "${hours}h ago"
        days < 7 -> "${days}d ago"
        else -> "${days / 7}w ago"
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        else -> String.format(Locale.US, "%.0f KB", kb)
    }
}
