package com.example.hitasshop.ui.theme

import androidx.compose.ui.graphics.Color

object HitasColors {
    // Base (soft off-white cool-mist ramp so Liquid Glass cards refract cleanly)
    val Background = Color(0xFFEEF3F8)
    val Surface = Color(0xFFFFFFFF)
    val SurfaceMuted = Color(0xFFE6EEF5)
    val SurfaceSubtle = Color(0xFFDCE5EF)
    val Ink = Color(0xFF0B1220)
    val InkMuted = Color(0xFF2C3648)
    val IconInactive = Color(0xFF526074)
    val Border = Color(0xFFC8D6E5)

    // Glass (Liquid Glass translucent tokens)
    val Glass = Color(0xFFFFFFFF).copy(alpha = 0.70f)
    val GlassStrong = Color(0xFFFFFFFF).copy(alpha = 0.84f)
    val GlassBorder = Color(0xFFFFFFFF).copy(alpha = 0.90f)
    val GlassTintRed = Color(0xFF0891B2).copy(alpha = 0.86f)
    val GlassTintBlack = Color(0xFF0B1220).copy(alpha = 0.82f)
    val Shadow = Color(0xFF0F172A).copy(alpha = 0.14f)
    val ShadowStrong = Color(0xFF0F172A).copy(alpha = 0.24f)

    // Accent (Cyan primary brand)
    val Accent = Color(0xFF0891B2)
    val OnAccent = Color(0xFFFFFFFF)
    val AccentTint = Color(0xFFDDF6FA)
    val OnAccentTint = Color(0xFF0E7490)

    // Danger (Red - semantic delete & errors)
    val Danger = Color(0xFFDC2626)
    val DangerTint = Color(0xFFFEE2E2)
    val OnDangerTint = Color(0xFFB91C1C)

    // Positive (Green - payment confirm & in-stock)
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
    val GlassFallbackSurface = Color(0xFFFFFFFF).copy(alpha = 0.90f)
    val GlassOuterBorder = Color(0xFF0F172A).copy(alpha = 0.12f)
}
