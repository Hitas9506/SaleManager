package com.example.hitasshop.feature.sale

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.hitasshop.ui.components.GlassSurface
import com.example.hitasshop.ui.components.LocalHazeState
import com.example.hitasshop.ui.components.StatusDot
import com.example.hitasshop.ui.theme.GlassTint
import com.example.hitasshop.ui.theme.HitasColors
import com.example.hitasshop.ui.theme.TabularNumberStyle

@Composable
fun CartBar(
    lineCount: Int,
    totalText: String,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actionLabel: String = "Bán",
) {
    if (lineCount == 0) return
    val shape = RoundedCornerShape(28.dp)
    GlassSurface(
        shape = shape,
        hazeState = LocalHazeState.current,
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("cart_bar")
            .clip(shape)
            .clickable(onClick = onOpen),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatusDot(color = HitasColors.Positive, size = 7.dp)
                    Text(
                        text = subtitle ?: "Giỏ hàng",
                        style = MaterialTheme.typography.bodySmall,
                        color = HitasColors.Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "$lineCount dòng · $totalText",
                    style = TabularNumberStyle.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = HitasColors.Ink,
                    ),
                    maxLines = 1,
                )
            }

            GlassSurface(
                shape = RoundedCornerShape(20.dp),
                tint = GlassTint.Red,
                modifier = Modifier.height(44.dp),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 22.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = HitasColors.OnAccent,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
        }
    }
}
