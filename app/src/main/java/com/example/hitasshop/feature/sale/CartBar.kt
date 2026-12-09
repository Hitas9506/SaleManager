package com.example.hitasshop.feature.sale

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.hitasshop.ui.components.GlassSurface
import com.example.hitasshop.ui.theme.GlassTint
import com.example.hitasshop.ui.theme.GlassTokens
import com.example.hitasshop.ui.theme.HitasColors
import com.example.hitasshop.ui.theme.TabularNumberStyle

@Composable
fun CartBar(
    lineCount: Int,
    totalText: String,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (lineCount == 0) return
    val shape = RoundedCornerShape(GlassTokens.SaleBarCorner)
    GlassSurface(
        shape = shape,
        tint = GlassTint.Black,
        modifier = modifier
            .fillMaxWidth()
            .height(GlassTokens.BottomActionHeight)
            .minimumInteractiveComponentSize()
            .testTag("cart_bar")
            .clip(shape)
            .clickable(onClick = onOpen),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(GlassTokens.BottomActionHeight)
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "$lineCount dòng · $totalText",
                style = TabularNumberStyle.copy(
                    color = HitasColors.OnAccent,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
            Text(
                text = "Xem giỏ",
                style = MaterialTheme.typography.labelLarge.copy(
                    color = HitasColors.OnAccent,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
    }
}
