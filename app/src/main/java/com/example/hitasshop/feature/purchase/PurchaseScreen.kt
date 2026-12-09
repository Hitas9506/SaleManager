package com.example.hitasshop.feature.purchase

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.hitasshop.domain.Quantities
import com.example.hitasshop.domain.VndFormat
import com.example.hitasshop.domain.catalog.StockFilter
import com.example.hitasshop.feature.sale.CartBar
import com.example.hitasshop.feature.sale.CatalogRow
import com.example.hitasshop.ui.components.ActionTone
import com.example.hitasshop.ui.components.ActiveFilterStrip
import com.example.hitasshop.ui.components.CatalogFilterSheet
import com.example.hitasshop.ui.components.ConfirmActionDialog
import com.example.hitasshop.ui.components.FilterActionButton
import com.example.hitasshop.ui.components.GlassCircleButton
import com.example.hitasshop.ui.components.GlassPillButton
import com.example.hitasshop.ui.components.HitasAlertBanner
import com.example.hitasshop.ui.components.HitasCard
import com.example.hitasshop.ui.components.HitasPrimaryButton
import com.example.hitasshop.ui.components.HitasSnackbarHost
import com.example.hitasshop.ui.components.SearchField
import com.example.hitasshop.ui.components.SwipeDeleteRow
import com.example.hitasshop.ui.components.VndVisualTransformation
import com.example.hitasshop.ui.components.liquidGlassBackdrop
import com.example.hitasshop.ui.components.showUndoSnackbar
import com.example.hitasshop.ui.theme.HitasColors
import com.example.hitasshop.ui.theme.TabularNumberStyle
import kotlinx.coroutines.launch
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseScreen(
    onAddSupplier: () -> Unit,
    onSaved: (String) -> Unit,
    onBack: () -> Unit = {},
    viewModel: PurchaseViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showSupplierSheet by remember { mutableStateOf(false) }
    var showCartSheet by remember { mutableStateOf(false) }
    var filterOpen by remember { mutableStateOf(false) }
    var confirmSubmitPurchase by remember { mutableStateOf(false) }
    var confirmDeleteLineIdx by remember { mutableStateOf<Pair<Int, String>?>(null) }
    val selectedSup = state.suppliers.find { it.id == state.selectedSupplierId }
    val activeFilters = listOfNotNull(state.category)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .liquidGlassBackdrop()
            .navigationBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlassCircleButton(onClick = onBack)
                Text(
                    text = "Nhập hàng",
                    style = MaterialTheme.typography.headlineMedium,
                    color = HitasColors.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                GlassPillButton(
                    text = selectedSup?.name ?: "Chọn NCC",
                    onClick = { showSupplierSheet = true },
                    textColor = if (selectedSup == null) HitasColors.Accent else HitasColors.Ink,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SearchField(
                    value = state.query,
                    onValueChange = viewModel::setQuery,
                    placeholder = "Tìm hàng nhập...",
                    modifier = Modifier.weight(1f),
                )
                if (state.categories.isNotEmpty()) {
                    FilterActionButton(
                        activeCount = activeFilters.size,
                        onClick = { filterOpen = true },
                    )
                }
            }

            if (activeFilters.isNotEmpty()) {
                ActiveFilterStrip(
                    labels = activeFilters,
                    onClearAll = { viewModel.setCategory(null) },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            } else {
                Spacer(Modifier.height(10.dp))
            }

            state.error?.let { err ->
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    HitasAlertBanner(text = err)
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(state.catalog, key = { it.product.id }) { item ->
                    CatalogRow(
                        item = item,
                        onTap = { viewModel.tap(item.product.id) },
                        onStep = { delta ->
                            item.cartLineIndex?.let { idx -> viewModel.step(idx, delta) }
                        },
                        onQtyText = { txt ->
                            val idx = item.cartLineIndex ?: return@CatalogRow
                            val line = state.lines.getOrNull(idx) ?: return@CatalogRow
                            val parsedBase = Quantities.parse(txt, line.factor) ?: return@CatalogRow
                            val currentUnits = (line.qtyBase / line.factor.coerceAtLeast(1L)).toInt()
                            val nextUnits = (parsedBase / line.factor.coerceAtLeast(1L)).toInt()
                            viewModel.step(idx, nextUnits - currentUnits)
                        },
                        onUnit = { /* Nhập hàng luôn dùng đơn vị nhập */ },
                    )
                }
            }
        }

        CartBar(
            lineCount = state.lineCount,
            totalText = "${VndFormat.format(state.total)}đ",
            onOpen = { showCartSheet = true },
            subtitle = selectedSup?.name ?: "Chưa chọn NCC",
            actionLabel = "Xem phiếu",
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        )
    }

    if (filterOpen) {
        CatalogFilterSheet(
            showStockFilter = false,
            selectedStock = StockFilter.ALL,
            onSelectStock = {},
            categories = state.categories,
            selectedCategory = state.category,
            onSelectCategory = viewModel::setCategory,
            onClearAll = { viewModel.setCategory(null) },
            onDismiss = { filterOpen = false },
        )
    }

    if (showSupplierSheet) {
        val supSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSupplierSheet = false },
            sheetState = supSheetState,
            containerColor = HitasColors.Surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Chọn nhà cung cấp", style = MaterialTheme.typography.headlineSmall, color = HitasColors.Ink)
                SearchField(
                    value = state.supplierQuery,
                    onValueChange = viewModel::setSupplierQuery,
                    placeholder = "Tìm hoặc nhập tên nhà cung cấp mới...",
                    modifier = Modifier.fillMaxWidth(),
                )
                if (state.canQuickAddSupplier) {
                    TextButton(
                        onClick = {
                            scope.launch {
                                viewModel.quickAddSupplier(state.supplierQuery)
                                showSupplierSheet = false
                            }
                        },
                    ) {
                        Text("+ Thêm \"${state.supplierQuery.trim()}\"", color = HitasColors.Accent)
                    }
                }
                LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
                    items(state.supplierMatches, key = { it.id }) { sup ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.selectSupplier(sup.id)
                                    showSupplierSheet = false
                                }
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(sup.name, style = MaterialTheme.typography.titleMedium, color = HitasColors.Ink)
                            if (sup.phone.isNotBlank()) {
                                Text(sup.phone, style = MaterialTheme.typography.bodySmall, color = HitasColors.InkMuted)
                            }
                        }
                        HorizontalDivider(color = HitasColors.Border)
                    }
                }
            }
        }
    }

    if (showCartSheet) {
        val cartSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showCartSheet = false },
            sheetState = cartSheetState,
            containerColor = HitasColors.Background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Phiếu nhập hàng",
                        style = MaterialTheme.typography.headlineSmall,
                        color = HitasColors.Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        onClick = { showSupplierSheet = true },
                        shape = RoundedCornerShape(16.dp),
                        color = HitasColors.AccentTint,
                        border = BorderStroke(0.5.dp, HitasColors.Accent),
                    ) {
                        Text(
                            text = selectedSup?.name ?: "Chọn NCC *",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = HitasColors.OnAccentTint,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(state.lines) { idx, line ->
                        val qtyLabel = BigDecimal.valueOf(line.qtyBase)
                            .divide(BigDecimal.valueOf(line.factor.coerceAtLeast(1L)))
                            .stripTrailingZeros()
                            .toPlainString()
                            .replace('.', ',')
                        SwipeDeleteRow(
                            onRequestDelete = { confirmDeleteLineIdx = idx to line.productName },
                        ) {
                        HitasCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = line.productName,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "$qtyLabel ${line.unitName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = HitasColors.InkMuted,
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        TextButton(onClick = { viewModel.step(idx, -1) }) {
                                            Text("−", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                        }
                                        TextButton(onClick = { viewModel.step(idx, +1) }) {
                                            Text("+", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                        }
                                        IconButton(onClick = { confirmDeleteLineIdx = idx to line.productName }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Default.Close, contentDescription = "Xóa", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    var costInput by remember(line.productId, line.unitId, idx) {
                                        mutableStateOf(if (line.unitCost > 0L) line.unitCost.toString() else "")
                                    }
                                    OutlinedTextField(
                                        value = costInput,
                                        onValueChange = {
                                            val digits = it.filter(Char::isDigit)
                                            costInput = digits
                                            viewModel.setCost(idx, digits)
                                        },
                                        label = { Text(if (line.needsCost) "Nhập giá nhập *" else "Giá nhập (đ)") },
                                        isError = line.needsCost,
                                        visualTransformation = VndVisualTransformation,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = "${VndFormat.format(line.lineTotal)} đ",
                                        style = TabularNumberStyle.copy(fontWeight = FontWeight.Bold, color = HitasColors.Ink),
                                        textAlign = TextAlign.End,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                        }
                    }
                }

                OutlinedTextField(
                    value = state.paidText,
                    onValueChange = { viewModel.setPaid(it.filter(Char::isDigit)) },
                    label = { Text("Đã trả nhà cung cấp (VNĐ)") },
                    visualTransformation = VndVisualTransformation,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                state.error?.let { HitasAlertBanner(text = it) }
                HitasSnackbarHost(hostState = snackbarHostState)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Tổng nhập", style = MaterialTheme.typography.bodyMedium, color = HitasColors.Ink)
                        if (state.debt > 0L) {
                            Text(
                                text = "Còn nợ NCC: ${VndFormat.format(state.debt)} đ",
                                style = MaterialTheme.typography.bodySmall.copy(color = HitasColors.Accent),
                            )
                        }
                    }
                    Text(
                        text = "${VndFormat.format(state.total)} đ",
                        style = TabularNumberStyle.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = HitasColors.Ink),
                        maxLines = 1,
                        softWrap = false,
                    )
                }

                HitasPrimaryButton(
                    text = "Lưu phiếu nhập",
                    enabled = state.lines.isNotEmpty() && state.lines.none { it.needsCost },
                    onClick = { confirmSubmitPurchase = true },
                )
            }
        }
    }

    if (confirmSubmitPurchase) {
        ConfirmActionDialog(
            title = "Xác nhận nhập hàng",
            message = "Xác nhận lưu phiếu nhập ${VndFormat.format(state.total)} đ từ ${selectedSup?.name ?: "nhà cung cấp"}?",
            confirmLabel = "Xác nhận lưu",
            tone = ActionTone.PAYMENT,
            onConfirm = {
                confirmSubmitPurchase = false
                scope.launch {
                    val res = viewModel.submit()
                    if (res is SubmitResult.Saved) {
                        showCartSheet = false
                        onSaved(res.number)
                    }
                }
            },
            onDismiss = { confirmSubmitPurchase = false },
        )
    }

    confirmDeleteLineIdx?.let { (idx, name) ->
        ConfirmActionDialog(
            title = "Xóa mặt hàng nhập?",
            message = "Xóa \"$name\" khỏi phiếu nhập hàng?",
            confirmLabel = "Xóa món",
            tone = ActionTone.DELETE,
            onConfirm = {
                val removedLine = state.lines.getOrNull(idx)
                confirmDeleteLineIdx = null
                viewModel.removeLine(idx)
                if (removedLine != null) {
                    scope.launch {
                        showUndoSnackbar(
                            snackbarHostState = snackbarHostState,
                            message = "Đã xóa \"$name\"",
                            onUndo = { viewModel.tap(removedLine.productId) },
                        )
                    }
                }
            },
            onDismiss = { confirmDeleteLineIdx = null },
        )
    }
}
