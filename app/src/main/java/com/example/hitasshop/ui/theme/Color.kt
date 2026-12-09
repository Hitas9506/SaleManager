package com.example.hitasshop.ui.theme

import androidx.compose.ui.graphics.Color

object HitasColors {
    // Base (soft off-white neutral ramp — crisp white cards lift cleanly off background)
    val Background = Color(0xFFF3F6F9)
    val Surface = Color(0xFFFFFFFF)
    val SurfaceMuted = Color(0xFFEBF0F5)
    val SurfaceSubtle = Color(0xFFE2E8F0)
    val Ink = Color(0xFF0F172A)
    val InkMuted = Color(0xFF5B6678)
    val IconInactive = Color(0xFF94A3B8)
    val Border = Color(0xFFD4DCE6)

    // Glass (liquid glass tokens - only for floating controls)
    val Glass = Color(0xFFFFFFFF).copy(alpha = 0.24f)
    val GlassStrong = Color(0xFFFFFFFF).copy(alpha = 0.34f)
    val GlassBorder = Color(0xFFFFFFFF).copy(alpha = 0.22f)
    val GlassTintRed = Color(0xFF0891B2).copy(alpha = 0.92f)
    val GlassTintBlack = Color(0xFF0F172A).copy(alpha = 0.88f)
    val Shadow = Color(0xFF0F172A).copy(alpha = 0.10f)
    val ShadowStrong = Color(0xFF0F172A).copy(alpha = 0.22f)

    // Accent (Cyan primary brand)
    val Accent = Color(0xFF0891B2)
    val OnAccent = Color(0xFFFFFFFF)
    val AccentTint = Color(0xFFE0F7FA)
    val OnAccentTint = Color(0xFF0E7490)

    // Danger (Red - semantic errors & out-of-stock alerts only)
    val Danger = Color(0xFFDC2626)
    val DangerTint = Color(0xFFFEE2E2)
    val OnDangerTint = Color(0xFFB91C1C)

    // Positive (Green - in stock)
    val Positive = Color(0xFF16A34A)
    val PositiveTint = Color(0xFFE6F6EC)
    val OnPositiveTint = Color(0xFF166534)

    // Warning (Amber - low stock / below cost)
    val Warning = Color(0xFFB45309)
    val WarningTint = Color(0xFFFEF3C7)
    val OnWarningTint = Color(0xFF92400E)

    // Info (Blue)
    val Info = Color(0xFF0284C7)
    val InfoTint = Color(0xFFE0F2FE)
    val OnInfoTint = Color(0xFF075985)

    // Quick-action & fallback tints
    val PinkTint = Color(0xFFFCE7F3)
    val PurpleTint = Color(0xFFEDE9FE)
    val GlassFallbackSurface = Color(0xFFFFFFFF)
    val GlassOuterBorder = Color(0xFF0F172A).copy(alpha = 0.08f)
}
