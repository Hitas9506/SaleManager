package com.example.salemanager.feature.sale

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
import androidx.compose.ui.unit.sp
import com.example.salemanager.ui.components.FilterChip
import com.example.salemanager.ui.components.HitasCard
import com.example.salemanager.ui.components.ProductThumbnail
import com.example.salemanager.ui.components.StatusDot
import com.example.salemanager.ui.components.tealGradientSurface
import com.example.salemanager.ui.theme.GlassTokens
import com.example.salemanager.ui.theme.HitasColors
import com.example.salemanager.ui.theme.TabularNumberStyle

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
    onAvatarClick: (() -> Unit)? = null,
) {
    val id = item.product.id
    var showQtyDialog by remember { mutableStateOf(false) }
    var qtyDraft by remember(item.cartCount) { mutableStateOf(item.cartCount ?: "") }

    HitasCard(
        selected = selected,
        onClick = onTap,
        onLongClick = onLongClick,
        contentPadding = PaddingValues(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 12.dp),
        modifier = Modifier.testTag("row_$id"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(GlassTokens.InnerCardShape)
                    .then(
                        if (onAvatarClick != null) {
                            Modifier.clickable(
                                role = if (selectionMode) Role.Checkbox else Role.Button,
                                onClickLabel = if (selectionMode) "Chọn ${item.product.name}" else "Xem vị trí ${item.product.name}",
                                onClick = onAvatarClick,
                            )
                        } else {
                            Modifier
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                ProductThumbnail(
                    productId = item.product.id,
                    name = item.product.name,
                    category = item.product.category,
                    aliases = item.product.aliases,
                    size = 64.dp,
                    cornerRadius = GlassTokens.InnerCardCorner,
                )
                if (selected) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(HitasColors.Accent.copy(alpha = 0.86f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Đã chọn",
                            tint = HitasColors.OnAccent,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = item.product.name,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HitasColors.Ink,
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = item.priceText,
                    style = TabularNumberStyle.copy(
                        fontSize = 14.sp,
                        color = HitasColors.Ink,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    StatusDot(
                        color = if (item.outOfStock) HitasColors.Danger else HitasColors.Positive,
                        size = 6.dp,
                    )
                    Text(
                        text = if (item.outOfStock) "Hết hàng" else "Còn ${item.stockText}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 11.sp,
                            color = if (item.outOfStock) HitasColors.Danger else HitasColors.InkMuted,
                            fontWeight = if (item.outOfStock) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (item.cartCount == null) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("plus_$id")
                        .tealGradientSurface(shape = CircleShape, shadowElevation = 4.dp)
                        .clickable(role = Role.Button, onClickLabel = "Thêm ${item.product.name}", onClick = onTap),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "+",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 17.sp,
                            color = HitasColors.OnAccent,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    SmallStepButton(
                        symbol = "−",
                        isAccent = false,
                        modifier = Modifier.testTag("minus_$id"),
                        description = "Giảm ${item.product.name}",
                    ) { onStep(-1) }
                    Text(
                        text = item.cartCount,
                        style = TabularNumberStyle.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = HitasColors.Ink,
                        ),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .testTag("qty_$id")
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                qtyDraft = item.cartCount
                                showQtyDialog = true
                            }
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                    )
                    SmallStepButton(
                        symbol = "+",
                        isAccent = true,
                        modifier = Modifier.testTag("plus_$id"),
                        description = "Tăng ${item.product.name}",
                    ) { onStep(+1) }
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
            containerColor = MaterialTheme.colorScheme.background,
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
    isAccent: Boolean,
    modifier: Modifier = Modifier,
    description: String = symbol,
    onClick: () -> Unit,
) {
    val btnShape = GlassTokens.ControlShape
    Box(
        modifier = modifier
            .size(34.dp)
            .clip(btnShape)
            .clickable(role = Role.Button, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .then(
                    if (isAccent) {
                        Modifier.tealGradientSurface(shape = btnShape, shadowElevation = 3.dp)
                    } else {
                        Modifier
                            .clip(btnShape)
                            .background(HitasColors.SurfaceMuted)
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = symbol,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isAccent) HitasColors.OnAccent else HitasColors.Ink,
                ),
            )
        }
    }
}
