package com.example.salemanager.ui.theme

import androidx.compose.ui.graphics.Color

object HitasColors {
    // Base (clean luminous mist canvas behind opaque content cards)
    val Background = Color(0xFFE6EDF5)
    val Surface = Color(0xFFF1F5F9)
    val SurfaceMuted = Color(0xFFE2E8F0)
    val SurfaceSubtle = Color(0xFFD5DFEA)
    val Ink = Color(0xFF0F172A)
    val InkMuted = Color(0xFF334155)
    val InkSubtle = Color(0xFF475569)
    val IconInactive = Color(0xFF475569)
    val Border = Color(0xFF0F172A).copy(alpha = 0.10f)

    // Glass (Apple-style floating optical glass controls above opaque content)
    val Glass = Color(0xFFFFFFFF).copy(alpha = 0.56f)
    val GlassStrong = Color(0xFFFFFFFF).copy(alpha = 0.70f)
    val GlassActivePill = Color(0xFFFFFFFF).copy(alpha = 0.95f)
    val GlassOpaqueSurface = Color(0xF7FFFFFF)
    val GlassBorder = Color(0xFFFFFFFF).copy(alpha = 0.90f)
    val GlassSpecularTop = Color(0xFFFFFFFF).copy(alpha = 0.96f)
    val GlassSpecularMid = Color(0xFFFFFFFF).copy(alpha = 0.34f)
    val GlassSpecularBottom = Color(0xFFE0F2FE).copy(alpha = 0.62f)
    val GlassInnerSheen = Color(0xFFFFFFFF).copy(alpha = 0.30f)
    val GlassAmbientSky = Color(0xFF7DD3FC).copy(alpha = 0.22f)
    val GlassAmbientLavender = Color(0xFFA5B4FC).copy(alpha = 0.18f)
    val GlassAmbientMint = Color(0xFF6EE7B7).copy(alpha = 0.15f)
    val GlassAmbientPeach = Color(0xFFFDBA74).copy(alpha = 0.14f)
    val ContentCard = Color(0xFFFFFFFF)
    val ContentCardBorder = Color(0xFF0F172A).copy(alpha = 0.06f)
    val GlassTopHighlight = Color(0xFFFFFFFF)
    val GlassShadow = Color(0xFF1E3250).copy(alpha = 0.20f)
    val GlassTintRed = Color(0xFFD5ECF2)
    val GlassTintBlack = Color(0xFF0F172A).copy(alpha = 0.10f)
    val Shadow = Color(0xFF0F172A).copy(alpha = 0.08f)
    val ShadowStrong = Color(0xFF0F172A).copy(alpha = 0.15f)

    // Accent (Teal brand & gradient)
    val Accent = Color(0xFF0B6A80)
    val AccentGradientStart = Color(0xFF2A8CA3)
    val AccentGradientEnd = Color(0xFF0B6A80)
    val AccentCameraEnd = Color(0xFF0B5568)
    val OnAccent = Color(0xFFFFFFFF)
    val AccentTint = Color(0xFFD5ECF2)
    val OnAccentTint = Color(0xFF0B5568)

    // Positive (Green - payment confirm, revenue & in-stock)
    val Positive = Color(0xFF147A3C)
    val PositiveGradientStart = Color(0xFF1D9A50)
    val PositiveGradientEnd = Color(0xFF147A3C)
    val PositiveTint = Color(0xFFCDEBD6)
    val OnPositiveTint = Color(0xFF0F5B2C)

    // Danger (Red - semantic delete & errors)
    val Danger = Color(0xFFDC2626)
    val DangerGradientStart = Color(0xFFEF4444)
    val DangerGradientEnd = Color(0xFFB91C1C)
    val DangerTint = Color(0xFFDC2626).copy(alpha = 0.12f)
    val OnDangerTint = Color(0xFFB91C1C)

    // Peach (Debt quick action & warm icon tint)
    val PeachTint = Color(0xFFF3D9C4)
    val OnPeachTint = Color(0xFF7A3410)

    // Dark image placeholder background
    val DarkImageBg = Color(0xFF111827)

    // Warning (Amber - low stock / below cost)
    val Warning = Color(0xFFB45309)
    val WarningGradientStart = Color(0xFFD97706)
    val WarningGradientEnd = Color(0xFFB45309)
    val WarningTint = Color(0xFFB45309).copy(alpha = 0.12f)
    val OnWarningTint = Color(0xFF92400E)

    // Info (Blue)
    val Info = Color(0xFF0284C7)
    val InfoTint = Color(0xFF0284C7).copy(alpha = 0.12f)
    val OnInfoTint = Color(0xFF075985)

    // Quick-action & fallback tints
    val PinkTint = Color(0xFFEC4899).copy(alpha = 0.12f)
    val PurpleTint = Color(0xFF8B5CF6).copy(alpha = 0.12f)
    val GlassFallbackSurface = Color(0xFFFFFFFF).copy(alpha = 0.92f)
    val GlassOuterBorder = Color(0xFF1E3250).copy(alpha = 0.10f)

    // Flat theme tokens
    val FlatBackground = Color(0xFFF4F6F9)
    val FlatSurface = Color(0xFFFFFFFF)
    val FlatBorder = Color(0xFFD0D9E4)
    val FlatActiveTab = Color(0xFFD5ECF2)
}
