package com.example.hitasshop.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class GlassTint {
    Neutral,
    Red,
    Black,
}

object GlassTokens {
    val BlurRadius = 20.dp
    val OuterBorderWidth = 0.6.dp
    val InnerHighlightWidth = 1.25.dp

    val NeutralGlassBackground = Color(0xFFFFFFFF).copy(alpha = 0.72f)
    val RedGlassBackground = Color(0xFF0891B2).copy(alpha = 0.86f)
    val BlackGlassBackground = Color(0xFF0B1220).copy(alpha = 0.82f)

    val FallbackNeutralBackground = HitasColors.GlassFallbackSurface
    val FallbackRedBackground = HitasColors.Accent
    val FallbackBlackBackground = HitasColors.Ink

    val InnerHighlightTop = Color(0xFFFFFFFF).copy(alpha = 0.94f)
    val InnerHighlightMid = Color(0xFFFFFFFF).copy(alpha = 0.34f)
    val InnerHighlightBottom = Color(0xFF0F172A).copy(alpha = 0.06f)
    val OuterBorderColor = HitasColors.GlassOuterBorder

    val TabBarHeight = 68.dp
    val TabBarCorner = 34.dp
    val TabBarPadding = 6.dp
    val TabItemCorner = 28.dp // 34 - 6 concentric
    val CenterScanSize = 56.dp

    val AddSheetCorner = 32.dp
    val AddSheetPadding = 12.dp
    val AddTileHeight = 84.dp
    val AddTileCorner = 20.dp // 32 - 12 concentric
    val AddTileIconSize = 40.dp
    val AddTileIconCorner = 13.dp

    val CircleButtonSize = 48.dp
    val SearchHeight = 52.dp
    val SearchCorner = 26.dp
    val ChipHeight = 40.dp
    val ChipCorner = 20.dp
    val SegmentHeight = 60.dp
    val SegmentCorner = 30.dp
    val SegmentPadding = 4.dp
    val SegmentInnerHeight = 52.dp
    val SegmentInnerCorner = 26.dp

    val BottomActionHeight = 56.dp
    val BottomActionCorner = 28.dp
    val SaleBarCorner = 36.dp
    val SaleBarPadding = 14.dp
    val SalePayButtonCorner = 22.dp // 36 - 14 concentric

    val CardShape = RoundedCornerShape(24.dp)
    val InputShape = RoundedCornerShape(20.dp)
}
