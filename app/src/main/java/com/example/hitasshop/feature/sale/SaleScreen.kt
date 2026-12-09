package com.example.hitasshop.feature.sale

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.graphics.Color
import com.example.hitasshop.ui.components.FilterChip
import com.example.hitasshop.ui.components.GlassSurface
import com.example.hitasshop.ui.components.HitasInputField
import com.example.hitasshop.ui.components.LocalHazeState
import com.example.hitasshop.ui.theme.GlassTint
import com.example.hitasshop.ui.theme.GlassTokens
import dev.chrisbanes.haze.hazeSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.hitasshop.domain.SaleError
import com.example.hitasshop.domain.SaleOutcome
import com.example.hitasshop.domain.SaleWarning
import com.example.hitasshop.domain.VndFormat
import com.example.hitasshop.domain.model.PriceTier
import com.example.hitasshop.domain.model.Product
import com.example.hitasshop.feature.purchase.SubmitResult
import com.example.hitasshop.ui.components.HitasAlertBanner
import com.example.hitasshop.ui.components.HitasCard
import com.example.hitasshop.ui.components.HitasDashedButton
import com.example.hitasshop.ui.components.HitasPrimaryButton
import com.example.hitasshop.ui.theme.HitasColors
import com.example.hitasshop.ui.theme.TabularNumberStyle
import kotlinx.coroutines.launch
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaleScreen(
    onAddCustomer: () -> Unit,
    onSaved: (String) -> Unit,
    viewModel: SaleViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val scope = rememberCoroutineScope()
    var showCustomerSheet by remember { mutableStateOf(false) }
    var showProductSheet by remember { mutableStateOf(false) }
    var editingPriceIndex by remember { mutableStateOf<Int?>(null) }
    var overrideText by remember { mutableStateOf("") }
    var editingQtyIndex by remember { mutableStateOf<Int?>(null) }
    var qtyEditText by remember { mutableStateOf("") }
    var showPaymentEdit by remember { mutableStateOf(false) }

    val selectedCustomer = state.customers.find { it.id == state.selectedCustomerId }
    val belowCostMap = (state.preview as? SaleOutcome.Ok)
        ?.warnings
        ?.filterIsInstance<SaleWarning.BelowCost>()
        ?.associateBy { it.productId }
        .orEmpty()

    val hazeState = LocalHazeState.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(HitasColors.Background),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .then(if (hazeState != null) Modifier.hazeSource(hazeState) else Modifier),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = statusTop + 56.dp,
                bottom = navBottom + 256.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                HitasCard(onClick = { showCustomerSheet = true }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Khách hàng", style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = selectedCustomer?.let { "${it.name} · ${tierShort(it.defaultTier)}" }
                                    ?: "Chạm để chọn khách hàng",
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = HitasColors.SurfaceSubtle,
                        ) {
                            Text(
                                text = "Giá ${tierShort(state.tier).lowercase()}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = HitasColors.Ink,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }

            itemsIndexed(state.lines) { idx, line ->
                val warning = belowCostMap[line.productId]
                val isBelowCost = warning != null && line.lineTotal < warning.costTotal
                HitasCard(isWarning = isBelowCost) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = line.productName,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { viewModel.removeLine(idx) },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Xóa dòng",
                                tint = HitasColors.InkMuted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            StepperButton("−") { viewModel.stepLineQty(idx, -1) }
                            Text(
                                text = formatLineQty(line.qtyBase, line.factor, line.unitName),
                                style = TabularNumberStyle,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        editingQtyIndex = idx
                                        qtyEditText = formatQtyRaw(line.qtyBase, line.factor)
                                    }
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                            )
                            StepperButton("+") { viewModel.stepLineQty(idx, 1) }
                        }
                        Text(
                            text = "${VndFormat.format(line.lineTotal)} đ",
                            style = TabularNumberStyle.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isBelowCost) HitasColors.Accent else HitasColors.Ink,
                            ),
                            textAlign = TextAlign.End,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    editingPriceIndex = idx
                                    overrideText = line.unitPrice.toString()
                                }
                                .padding(4.dp),
                        )
                    }
                    if (isBelowCost && warning != null) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    Icons.Default.Warning,
                                    contentDescription = "Dưới giá vốn",
                                    tint = HitasColors.Accent,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = "Dưới giá vốn (${VndFormat.format(warning.costTotal)} đ)",
                                    style = MaterialTheme.typography.bodySmall.copy(color = HitasColors.Accent),
                                )
                            }
                            Text(
                                text = "Sửa giá",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = HitasColors.Ink,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                modifier = Modifier
                                    .clickable {
                                        editingPriceIndex = idx
                                        overrideText = line.unitPrice.toString()
                                    }
                                    .padding(4.dp),
                            )
                        }
                    } else if (line.isOverridden) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Đã sửa giá · Niêm yết ${VndFormat.format(line.listPrice)} đ",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            item {
                HitasDashedButton(
                    text = "+ Thêm hàng",
                    onClick = { showProductSheet = true },
                )
            }

            if (state.preview is SaleOutcome.Rejected) {
                item {
                    val err = (state.preview as SaleOutcome.Rejected).error
                    val msg = when (err) {
                        is SaleError.InsufficientStock -> "Thiếu kho: cần ${err.requested}, còn ${err.available}"
                        SaleError.DebtWithoutCustomer -> "Khách vãng lai không được ghi nợ"
                        SaleError.PaidExceedsTotal -> "Tiền thu vượt quá tổng cộng"
                        is SaleError.NoPrice -> "Chưa có giá cho đơn vị này"
                        else -> err.toString()
                    }
                    HitasAlertBanner(text = msg)
                }
            }

            state.error?.let { errMsg ->
                item { HitasAlertBanner(text = errMsg) }
            }

            item { Spacer(Modifier.height(8.dp)) }
        }

        Text(
            text = "Hóa đơn bán",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        )

        GlassSurface(
            shape = RoundedCornerShape(GlassTokens.SaleBarCorner),
            tint = GlassTint.Neutral,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 104.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(GlassTokens.SaleBarPadding),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (showPaymentEdit) {
                    HitasInputField(
                        value = state.paidText,
                        onValueChange = viewModel::setPaid,
                        label = "Khách trả (đ)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showPaymentEdit = !showPaymentEdit },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Tổng cộng", style = MaterialTheme.typography.bodyMedium, color = HitasColors.InkMuted)
                        if (state.debt > 0L) {
                            Text(
                                text = "Ghi nợ: ${VndFormat.format(state.debt)} đ",
                                style = MaterialTheme.typography.bodySmall.copy(color = HitasColors.Accent),
                            )
                        } else if (state.selectedCustomerId != null) {
                            Text("Chạm để nhập trả thiếu", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Text(
                        text = "${VndFormat.format(state.total)} đ",
                        style = MaterialTheme.typography.displaySmall.copy(fontSize = 26.sp),
                        textAlign = TextAlign.End,
                    )
                }
                val payEnabled = state.preview is SaleOutcome.Ok
                val payShape = RoundedCornerShape(GlassTokens.SalePayButtonCorner)
                GlassSurface(
                    shape = payShape,
                    tint = GlassTint.Red,
                    enabled = payEnabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .minimumInteractiveComponentSize()
                        .clip(payShape)
                        .clickable(enabled = payEnabled) {
                            scope.launch {
                                val res = viewModel.submit()
                                if (res is SubmitResult.Saved) {
                                    showPaymentEdit = false
                                    onSaved(res.number)
                                }
                            }
                        },
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Thanh toán",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (payEnabled) Color.White else HitasColors.InkMuted,
                            ),
                        )
                    }
                }
            }
        }
    }

    if (showCustomerSheet) {
        var query by remember { mutableStateOf("") }
        ModalBottomSheet(
            onDismissRequest = { showCustomerSheet = false },
            containerColor = HitasColors.Background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Khách hàng & Mức giá", style = MaterialTheme.typography.headlineSmall)
                    TextButton(onClick = {
                        showCustomerSheet = false
                        onAddCustomer()
                    }) { Text("+ Thêm khách", color = HitasColors.Accent) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PriceTier.entries.forEach { t ->
                        FilterChip(
                            text = "Giá ${tierShort(t).lowercase()}",
                            selected = state.tier == t,
                            onClick = { viewModel.setTier(t) },
                            isGlass = false,
                        )
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Tìm tên hoặc SĐT...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                val filtered = state.customers.filter {
                    query.isBlank() || it.name.contains(query, ignoreCase = true) || it.phone.contains(query)
                }
                LazyColumn(modifier = Modifier.height(260.dp)) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.selectCustomer(null)
                                    showCustomerSheet = false
                                }
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Khách vãng lai", style = MaterialTheme.typography.titleMedium)
                            if (state.selectedCustomerId == null) Text("Đang chọn", color = HitasColors.Accent)
                        }
                        HorizontalDivider(color = HitasColors.Border)
                    }
                    items(filtered, key = { it.id }) { c ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.selectCustomer(c.id)
                                    showCustomerSheet = false
                                }
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(c.name, style = MaterialTheme.typography.titleMedium)
                                if (c.phone.isNotBlank()) Text(c.phone, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(tierShort(c.defaultTier), style = MaterialTheme.typography.bodySmall)
                        }
                        HorizontalDivider(color = HitasColors.Border)
                    }
                }
            }
        }
    }

    if (showProductSheet) {
        ProductPickerSheet(
            products = state.products,
            onPick = { productId, unitId, qty ->
                viewModel.addLine(productId, unitId, qty)
                showProductSheet = false
            },
            onDismiss = { showProductSheet = false },
        )
    }

    editingPriceIndex?.let { idx ->
        AlertDialog(
            onDismissRequest = { editingPriceIndex = null },
            containerColor = HitasColors.Background,
            title = { Text("Sửa giá dòng") },
            text = {
                OutlinedTextField(
                    value = overrideText,
                    onValueChange = { overrideText = it },
                    label = { Text("Đơn giá mới (đ)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.overridePrice(idx, overrideText.trim().toLongOrNull())
                    editingPriceIndex = null
                }) { Text("Áp dụng", color = HitasColors.Accent) }
            },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.overridePrice(idx, null)
                    editingPriceIndex = null
                }) { Text("Khôi phục") }
            },
        )
    }

    editingQtyIndex?.let { idx ->
        AlertDialog(
            onDismissRequest = { editingQtyIndex = null },
            containerColor = HitasColors.Background,
            title = { Text("Nhập số lượng") },
            text = {
                OutlinedTextField(
                    value = qtyEditText,
                    onValueChange = { qtyEditText = it },
                    label = { Text("Số lượng (vd: 1,5)") },
                    shape = RoundedCornerShape(12.dp),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setLineQty(idx, qtyEditText)
                    editingQtyIndex = null
                }) { Text("Xong", color = HitasColors.Accent) }
            },
            dismissButton = {
                TextButton(onClick = { editingQtyIndex = null }) { Text("Hủy") }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductPickerSheet(
    products: List<Product>,
    onPick: (productId: String, unitId: String, qtyText: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<Product?>(null) }
    var unitId by remember { mutableStateOf("") }
    var qtyText by remember { mutableStateOf("1") }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = HitasColors.Background) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Chọn hàng bán", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Tìm tên hàng...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            val filtered = products.filter {
                query.isBlank() || it.name.contains(query, ignoreCase = true)
            }
            LazyColumn(modifier = Modifier.height(220.dp)) {
                items(filtered, key = { it.id }) { p ->
                    val isPicked = selected?.id == p.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isPicked) HitasColors.SurfaceMuted else HitasColors.Background)
                            .clickable {
                                selected = p
                                unitId = p.units.firstOrNull()?.id.orEmpty()
                            }
                            .padding(horizontal = 8.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(p.name, style = MaterialTheme.typography.titleMedium)
                        Text(p.category, style = MaterialTheme.typography.bodySmall)
                    }
                    HorizontalDivider(color = HitasColors.Border)
                }
            }
            selected?.let { p ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    p.units.forEach { u ->
                        FilterChip(
                            text = u.name,
                            selected = unitId == u.id,
                            onClick = { unitId = u.id },
                            isGlass = false,
                        )
                    }
                }
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it },
                    label = { Text("Số lượng") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                HitasPrimaryButton(
                    text = "Thêm vào hóa đơn",
                    onClick = { onPick(p.id, unitId, qtyText) },
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun StepperButton(symbol: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(HitasColors.SurfaceMuted)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, style = MaterialTheme.typography.titleMedium)
    }
}

private fun tierShort(t: PriceTier): String = when (t) {
    PriceTier.RETAIL -> "Lẻ"
    PriceTier.CONTRACTOR -> "Thợ"
    PriceTier.WALK_IN -> "Vãng lai"
}

private fun formatQtyRaw(qtyBase: Long, factor: Long): String =
    if (factor > 0L && qtyBase % factor == 0L) {
        (qtyBase / factor).toString()
    } else {
        BigDecimal.valueOf(qtyBase)
            .divide(BigDecimal.valueOf(factor.coerceAtLeast(1L)))
            .stripTrailingZeros()
            .toPlainString()
            .replace('.', ',')
    }

private fun formatLineQty(qtyBase: Long, factor: Long, unitName: String): String =
    "${formatQtyRaw(qtyBase, factor)} $unitName"

