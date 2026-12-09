package com.example.hitasshop.ui.theme

import androidx.compose.ui.graphics.Color

object HitasColors {
    // Base
    val Background = Color(0xFFF5F0E6)
    val Surface = Color(0xFFFFFFFF)
    val SurfaceMuted = Color(0xFFF1EADD)
    val SurfaceSubtle = Color(0xFFE9E1D3)
    val Ink = Color(0xFF141414)
    val InkMuted = Color(0xFF6B6B76)
    val IconInactive = Color(0xFF9E9E9E)
    val Border = Color(0xFFD8D0C3)
    
    // Glass (liquid glass tokens - only for floating controls)
    val Glass = Color(0xFFFFFFFF).copy(alpha = 0.20f)
    val GlassStrong = Color(0xFFFFFFFF).copy(alpha = 0.28f)
    val GlassBorder = Color(0xFFFFFFFF).copy(alpha = 0.18f)
    val GlassTintRed = Color(0xFFC0232D).copy(alpha = 0.84f)
    val GlassTintBlack = Color(0xFF141414).copy(alpha = 0.84f)
    val Shadow = Color(0x1E2850).copy(alpha = 0.14f)
    val ShadowStrong = Color(0x1E2850).copy(alpha = 0.30f)

    // Accent (Red brand)
    val Accent = Color(0xFFC0232D)
    val OnAccent = Color(0xFFFFFFFF)
    val AccentTint = Color(0xFFFCE7E8)
    val OnAccentTint = Color(0xFFB3202A)

    // Positive (Green - in stock)
    val Positive = Color(0xFF2F7D4F)
    val PositiveTint = Color(0xFFE6F2EA)
    val OnPositiveTint = Color(0xFF23522F)

    // Warning (Amber - low stock)
    val Warning = Color(0xFFB45309)
    val WarningTint = Color(0xFFFBF1CC)
    val OnWarningTint = Color(0xFF92400E)

    // Info (Blue)
    val Info = Color(0xFF1D4ED8)
    val InfoTint = Color(0xFFE3ECFD)
    val OnInfoTint = Color(0xFF1E40AF)

    // Quick-action & fallback tints
    val PinkTint = Color(0xFFFBE6E7)
    val PurpleTint = Color(0xFFEDE6FB)
    val GlassFallbackSurface = Color(0xFFFFFFFF)
    val GlassOuterBorder = Color(0xFF141414).copy(alpha = 0.08f)
}

