package com.example.hitasshop.feature.sale

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.hitasshop.domain.model.PriceTier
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
            .height(48.dp),
        shape = RoundedCornerShape(24.dp),
        color = HitasColors.SurfaceMuted,
        border = BorderStroke(0.5.dp, HitasColors.Border),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PriceTier.entries.forEach { tier ->
                val isSelected = tier == selected
                val itemShape = RoundedCornerShape(20.dp)
                Surface(
                    shape = itemShape,
                    color = if (isSelected) HitasColors.Surface else Color.Transparent,
                    shadowElevation = if (isSelected) 2.dp else 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .minimumInteractiveComponentSize()
                        .testTag("tier_${tier.name}")
                        .clip(itemShape)
                        .clickable { onSelect(tier) },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = tierLabel(tier),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (isSelected) HitasColors.Accent else HitasColors.InkMuted,
                            ),
                        )
                    }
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
