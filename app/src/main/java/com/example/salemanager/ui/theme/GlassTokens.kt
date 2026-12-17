package com.example.salemanager.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class GlassTint {
    Neutral,
    Red,
    Black,
}

object GlassTokens {
    val BlurRadius = 24.dp
    val OuterBorderWidth = 1.dp
    val InnerHighlightWidth = 1.dp
    val LiquidBorderWidth = 0.85.dp

    val NeutralGlassBackground = HitasColors.Glass
    val RedGlassBackground = HitasColors.AccentTint
    val BlackGlassBackground = Color(0xFF0F172A).copy(alpha = 0.10f)

    val FallbackNeutralBackground = HitasColors.GlassFallbackSurface
    val FallbackRedBackground = HitasColors.AccentTint
    val FallbackBlackBackground = Color(0xFFE0E7EF)

    val InnerHighlightTop = HitasColors.GlassBorder
    val InnerHighlightMid = Color(0xFFFFFFFF).copy(alpha = 0.28f)
    val InnerHighlightBottom = Color(0xFF0F172A).copy(alpha = 0.06f)
    val OuterBorderColor = HitasColors.GlassOuterBorder

    val TabBarHeight = 68.dp
    val TabBarCorner = 34.dp
    val TabBarPadding = 6.dp
    val TabItemCorner = 28.dp // 34 - 6 concentric
    val CenterScanSize = 56.dp

    val AddSheetCorner = 22.dp
    val AddSheetPadding = 12.dp
    val AddTileHeight = 84.dp
    val AddTileCorner = 12.dp // concentric inner tile
    val AddTileIconSize = 40.dp
    val AddTileIconCorner = 8.dp

    val CircleButtonSize = 48.dp
    val SearchHeight = 48.dp
    val SearchCorner = 16.dp
    val ChipHeight = 40.dp
    val ChipCorner = 12.dp
    val SegmentHeight = 60.dp
    val SegmentCorner = 20.dp
    val SegmentPadding = 4.dp
    val SegmentInnerHeight = 52.dp
    val SegmentInnerCorner = 14.dp

    val BottomActionHeight = 56.dp
    val BottomActionCorner = 18.dp
    val SaleBarCorner = 20.dp
    val SaleBarPadding = 14.dp
    val SalePayButtonCorner = 12.dp

    val DialogCorner = 20.dp
    val CardCorner = 16.dp
    val InnerCardCorner = 10.dp
    val ControlCorner = 8.dp

    val CardShape = RoundedCornerShape(CardCorner)
    val InnerCardShape = RoundedCornerShape(InnerCardCorner)
    val ControlShape = RoundedCornerShape(ControlCorner)
    val InputShape = RoundedCornerShape(12.dp)
}
