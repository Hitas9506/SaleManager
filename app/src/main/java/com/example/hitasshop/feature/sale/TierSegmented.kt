package com.example.hitasshop.feature.sale

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.hitasshop.domain.model.PriceTier
import com.example.hitasshop.ui.theme.GlassTokens
import com.example.hitasshop.ui.theme.HitasColors

@Composable
fun TierSegmented(
    selected: PriceTier,
    modifier: Modifier = Modifier,
    onSelect: (PriceTier) -> Unit,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(GlassTokens.SegmentHeight),
        shape = RoundedCornerShape(GlassTokens.SegmentCorner),
        color = HitasColors.SurfaceMuted,
        border = BorderStroke(1.dp, HitasColors.Border),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(GlassTokens.SegmentPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PriceTier.entries.forEach { tier ->
                val isSelected = tier == selected
                val itemShape = RoundedCornerShape(GlassTokens.SegmentInnerCorner)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(GlassTokens.SegmentInnerHeight)
                        .minimumInteractiveComponentSize()
                        .testTag("tier_${tier.name}")
                        .clip(itemShape)
                        .then(
                            if (isSelected) Modifier.background(HitasColors.Ink, itemShape) else Modifier,
                        )
                        .clickable { onSelect(tier) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tierLabel(tier),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSelected) HitasColors.OnAccent else HitasColors.InkMuted,
                        ),
                    )
                }
            }
        }
    }
}

internal fun tierLabel(tier: PriceTier): String = when (tier) {
    PriceTier.RETAIL -> "Lẻ"
    PriceTier.CONTRACTOR -> "Thợ"
    PriceTier.WALK_IN -> "Vãng lai"
}
