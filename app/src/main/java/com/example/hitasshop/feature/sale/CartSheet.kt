package com.example.hitasshop.feature.sale

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.example.hitasshop.domain.SaleOutcome
import com.example.hitasshop.domain.SaleWarning
import com.example.hitasshop.domain.VndFormat
import com.example.hitasshop.domain.model.PriceTier
import com.example.hitasshop.ui.components.HitasAlertBanner
import com.example.hitasshop.ui.components.HitasCard
import com.example.hitasshop.ui.components.HitasPrimaryButton
import com.example.hitasshop.ui.theme.HitasColors
import com.example.hitasshop.ui.theme.TabularNumberStyle
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartSheet(
    state: SaleUiState,
    onTierChange: (PriceTier) -> Unit = {},
    onPrice: (Int, Long?) -> Unit,
    onStep: (Int, Int) -> Unit,
    onPaid: (String) -> Unit,
    onCredit: (Boolean) -> Unit,
    onSubmit: () -> Unit,
    onClose: () -> Unit,
) {
    var editingPriceIndex by remember { mutableStateOf<Int?>(null) }
    var overrideText by remember { mutableStateOf("") }

    val belowCostIds = (state.preview as? SaleOutcome.Ok)
        ?.warnings
        ?.filterIsInstance<SaleWarning.BelowCost>()
        ?.map { it.productId }
        ?.toSet()
        .orEmpty()
    val productMap = remember(state.products) { state.products.associateBy { it.id } }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = sheetState,
        containerColor = HitasColors.Background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Thanh toán hóa đơn (${state.lineCount} dòng)",
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Loại khách hàng",
                    style = MaterialTheme.typography.bodySmall,
                    color = HitasColors.InkMuted,
                )
                TierSegmented(selected = state.tier, onSelect = onTierChange)
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 300.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(state.lines) { idx, line ->
                    val belowCost = line.productId in belowCostIds
                    HitasCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = line.productName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                            )
                            Text(
                                text = "${VndFormat.format(line.lineTotal)}đ",
                                style = TabularNumberStyle.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = if (belowCost) HitasColors.Warning else HitasColors.Ink,
                                ),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                SheetStepButton("−", "Giảm ${line.productName}") { onStep(idx, -1) }
                                Text(
                                    text = "${formatSheetQty(line.qtyBase, line.factor)} ${line.unitName}",
                                    style = TabularNumberStyle,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                SheetStepButton("+", "Tăng ${line.productName}") { onStep(idx, +1) }
                            }
                            Surface(
                                onClick = {
                                    editingPriceIndex = idx
                                    overrideText = line.unitPrice.toString()
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = HitasColors.AccentTint,
                                border = BorderStroke(0.5.dp, HitasColors.Accent),
                            ) {
                                Text(
                                    text = "${VndFormat.format(line.unitPrice)}đ/${line.unitName}",
                                    style = TabularNumberStyle.copy(
                                        color = HitasColors.OnAccentTint,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                        if (line.isOverridden) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Đã sửa giá · Niêm yết ${VndFormat.format(line.listPrice)}đ",
                                style = MaterialTheme.typography.bodySmall,
                                color = HitasColors.InkMuted,
                            )
                        }
                        if (belowCost) {
                            Spacer(Modifier.height(6.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = HitasColors.WarningTint,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "Giá thấp hơn giá vốn. Vẫn bán được.",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = HitasColors.OnWarningTint,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = "Chạm vào ô đơn giá để điều chỉnh trực tiếp giá từng món",
                style = MaterialTheme.typography.bodySmall,
                color = HitasColors.InkMuted,
            )

            if (state.preview is SaleOutcome.Rejected) {
                HitasAlertBanner(text = SaleErrorText.of(state.preview.error, productMap))
            }
            state.error?.let { HitasAlertBanner(text = it) }

            HitasPrimaryButton(
                text = "Bán · ${VndFormat.format(state.total)}đ",
                enabled = state.preview is SaleOutcome.Ok,
                onClick = onSubmit,
                modifier = Modifier
                    .testTag("submit_sale")
                    .padding(bottom = 12.dp),
            )
        }
    }

    editingPriceIndex?.let { idx ->
        AlertDialog(
            onDismissRequest = { editingPriceIndex = null },
            containerColor = HitasColors.Surface,
            title = { Text("Điều chỉnh giá") },
            text = {
                OutlinedTextField(
                    value = overrideText,
                    onValueChange = { overrideText = it },
                    label = { Text("Đơn giá mới (đ)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val parsed = overrideText.trim().replace(".", "").replace(",", "").toLongOrNull()
                    if (parsed != null && parsed >= 0L) {
                        onPrice(idx, parsed)
                    }
                    editingPriceIndex = null
                }) { Text("Áp dụng", color = HitasColors.Accent, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = {
                    onPrice(idx, null)
                    editingPriceIndex = null
                }) { Text("Về giá niêm yết", color = HitasColors.InkMuted) }
            },
        )
    }
}

@Composable
private fun SheetStepButton(symbol: String, description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(HitasColors.SurfaceMuted),
            contentAlignment = Alignment.Center,
        ) {
            Text(symbol, style = MaterialTheme.typography.titleMedium)
        }
    }
}

private fun formatSheetQty(qtyBase: Long, factor: Long): String =
    if (factor > 0L && qtyBase % factor == 0L) {
        (qtyBase / factor).toString()
    } else {
        BigDecimal.valueOf(qtyBase)
            .divide(BigDecimal.valueOf(factor.coerceAtLeast(1L)))
            .stripTrailingZeros()
            .toPlainString()
            .replace('.', ',')
    }
