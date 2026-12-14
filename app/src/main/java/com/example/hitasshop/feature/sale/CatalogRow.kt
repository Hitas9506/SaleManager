package com.example.hitasshop.feature.sale

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.hitasshop.ui.components.FilterChip
import com.example.hitasshop.ui.components.HitasCard
import com.example.hitasshop.ui.components.ProductThumbnail
import com.example.hitasshop.ui.components.StatusDot
import com.example.hitasshop.ui.theme.HitasColors
import com.example.hitasshop.ui.theme.TabularNumberStyle

@Composable
fun CatalogRow(
    item: CatalogItemUi,
    onTap: () -> Unit,
    onStep: (Int) -> Unit,
    onQtyText: (String) -> Unit,
    onUnit: (String) -> Unit,
    selected: Boolean = false,
    selectionMode: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    val id = item.product.id
    var showQtyDialog by remember { mutableStateOf(false) }
    var qtyDraft by remember(item.cartCount) { mutableStateOf(item.cartCount ?: "") }

    HitasCard(
        selected = selected,
        onClick = onTap,
        onLongClick = onLongClick,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        modifier = Modifier.testTag("row_$id"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selectionMode) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(if (selected) HitasColors.Accent else androidx.compose.ui.graphics.Color.Transparent)
                        .border(
                            width = 1.5.dp,
                            color = if (selected) HitasColors.Accent else HitasColors.Border,
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Đã chọn",
                            tint = HitasColors.OnAccent,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }

            ProductThumbnail(
                productId = item.product.id,
                name = item.product.name,
                category = item.product.category,
                aliases = item.product.aliases,
                size = 54.dp,
                cornerRadius = 14.dp,
            )

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = item.product.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatusDot(
                        color = if (item.outOfStock) HitasColors.Danger else HitasColors.Positive,
                        size = 6.dp,
                    )
                    Text(
                        text = if (item.outOfStock) "Hết hàng" else "Còn ${item.stockText}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = if (item.outOfStock) HitasColors.Danger else HitasColors.Ink,
                            fontWeight = if (item.outOfStock) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = item.priceText,
                    style = TabularNumberStyle.copy(
                        color = HitasColors.Ink,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (item.cartCount == null) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("plus_$id")
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClickLabel = "Thêm ${item.product.name}", onClick = onTap),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(HitasColors.AccentTint),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "+",
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = HitasColors.Accent,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    SmallStepButton("−", Modifier.testTag("minus_$id"), description = "Giảm ${item.product.name}") { onStep(-1) }
                    Text(
                        text = item.cartCount,
                        style = TabularNumberStyle.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier
                            .testTag("qty_$id")
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                qtyDraft = item.cartCount
                                showQtyDialog = true
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                    SmallStepButton("+", Modifier.testTag("plus_$id"), description = "Tăng ${item.product.name}") { onStep(+1) }
                }
            }
        }

        if (item.cartLineIndex != null && item.units.size > 1) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item.units.forEach { u ->
                    FilterChip(
                        text = u.name,
                        selected = u.id == item.cartUnitId,
                        onClick = { onUnit(u.id) },
                        isGlass = false,
                    )
                }
            }
        }
    }

    if (showQtyDialog) {
        AlertDialog(
            onDismissRequest = { showQtyDialog = false },
            containerColor = HitasColors.Background,
            title = { Text("Số lượng (${item.cartUnitName.orEmpty()})") },
            text = {
                OutlinedTextField(
                    value = qtyDraft,
                    onValueChange = { qtyDraft = it },
                    label = { Text("Số lượng (vd: 1,5)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onQtyText(qtyDraft)
                    showQtyDialog = false
                }) { Text("Xong", color = HitasColors.Accent) }
            },
            dismissButton = {
                TextButton(onClick = { showQtyDialog = false }) { Text("Hủy") }
            },
        )
    }
}

@Composable
private fun SmallStepButton(
    symbol: String,
    modifier: Modifier = Modifier,
    description: String = symbol,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(HitasColors.SurfaceMuted),
            contentAlignment = Alignment.Center,
        ) {
            Text(symbol, style = MaterialTheme.typography.titleMedium)
        }
    }
}
