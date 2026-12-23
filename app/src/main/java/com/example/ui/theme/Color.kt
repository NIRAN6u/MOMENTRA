package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// MOMENTRA — Cinematic Dark Glassmorphism × Editorial Bento UI
val CanvasVoid = Color(0xFF090A0D)              // Primary background
val SurfaceDeep = Color(0xFF101217)             // Secondary surface / docks
val SurfaceElevated = Color(0xFF171A21)         // Elevated cards / sheets
val SurfaceBright = Color(0xFF212631)           // Active / hovered control surface

// Translucent Glass Surfaces
val GlassSurfaceLow = Color(0xCC101217)         // Secondary translucent layer
val GlassSurface = Color(0xD6171A21)            // Primary Bento panel fill
val GlassSurfaceHigh = Color(0xE81B1F28)        // Modal / floating bar surface
val GlassFloatingBlurFill = Color(0xBA171A21)   // Tier 1 floating glass fill (API 31+)
val HairlineWhite = Color(0x16FFFFFF)           // Subtle 1dp glass edge
val HairlineStrong = Color(0x2EFFFFFF)          // Focused border highlight

// Brand Accents — Signal Coral (used selectively)
val SignalCoral = Color(0xFFFF6B61)
val SoftCoral = Color(0xFFFF887F)
val SignalCoralDim = Color(0xFF3E1C1A)
val SignalCoralGlow = Color(0x2BFF6B61)

// Semantic Aliases (zero breakage across existing components)
val ObsidianMidnight = CanvasVoid
val DeepVoid = Color(0xFF050608)
val GlassSurfaceBright = SurfaceBright
val EditorialIndigo = SignalCoral
val EditorialIndigoDim = SignalCoralDim
val EditorialIndigoGlow = SignalCoralGlow
val FilmGold = SoftCoral
val FilmGoldDim = SignalCoralDim
val FilmGoldGlow = SignalCoralGlow

// Restrained Status Tokens (state only)
val MintSignal = Color(0xFF34D399)              // Completed / Ready
val MintSignalDim = Color(0xFF13362B)
val AmberCaution = Color(0xFFFBBF24)            // Warning / Partial
val MutedCoral = Color(0xFFEF4444)              // Destructive / Error
val MutedCoralDim = Color(0xFF421A1D)

// Typography Inks
val TextPrimary = Color(0xFFF5F5F7)
val TextSecondary = Color(0xFFA0A4AE)
val TextMuted = Color(0xFF686D78)
val PureIvory = TextPrimary
val CoolSilver = TextSecondary
val SlateMuted = TextMuted

// Subtle Ambient Radial Lighting (no bright neon or purple)
val AmbientCharcoalTop = Color(0xFF1B1E26)
val AmbientCharcoalSide = Color(0xFF14171E)
