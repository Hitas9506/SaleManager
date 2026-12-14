package com.example.hitasshop.feature.sale

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.hitasshop.domain.SaleDraftLine
import com.example.hitasshop.domain.VndFormat
import com.example.hitasshop.domain.catalog.StockFilter
import com.example.hitasshop.feature.purchase.SubmitResult
import com.example.hitasshop.feature.slip.PendingSaleLines
import com.example.hitasshop.ui.components.ActiveFilterStrip
import com.example.hitasshop.ui.components.CatalogFilterSheet
import com.example.hitasshop.ui.components.FilterActionButton
import com.example.hitasshop.ui.components.HitasCard
import com.example.hitasshop.ui.components.LocalHazeState
import com.example.hitasshop.ui.components.OutlinedPillButton
import com.example.hitasshop.ui.components.SearchField
import com.example.hitasshop.ui.theme.HitasColors
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.launch

@Composable
fun SaleScreen(
    onAddCustomer: () -> Unit = {},
    onAddProduct: () -> Unit = {},
    onOpenScan: (() -> Unit)? = null,
    onSaved: (String) -> Unit = {},
    pendingSaleLines: PendingSaleLines? = null,
    viewModel: SaleViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val scope = rememberCoroutineScope()
    var cartOpen by remember { mutableStateOf(false) }
    var lastSavedNumber by remember { mutableStateOf<String?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var filterOpen by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, pendingSaleLines) {
        fun applyPending() {
            pendingSaleLines?.consume()?.let { payload ->
                viewModel.loadLines(payload.lines, payload.customerName)
                if (payload.lines.isNotEmpty()) {
                    cartOpen = true
                }
            }
        }
        applyPending()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                applyPending()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val hazeState = LocalHazeState.current
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val activeFilters = listOfNotNull(state.category)

    Box(
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .then(if (hazeState != null) Modifier.hazeSource(hazeState) else Modifier)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Bán hàng",
                    style = MaterialTheme.typography.headlineLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (onOpenScan != null) {
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Tùy chọn", tint = HitasColors.Ink)
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Quét phiếu") },
                                onClick = {
                                    menuOpen = false
                                    onOpenScan()
                                },
                            )
                        }
                    }
                }
            }

            lastSavedNumber?.let { number ->
                HitasCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Đã lưu hóa đơn $number",
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = HitasColors.Positive,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { onSaved(number) }) {
                            Text("Xem phiếu", color = HitasColors.Accent, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SearchField(
                    value = state.query,
                    onValueChange = viewModel::setQuery,
                    placeholder = "Tìm hàng còn trong kho",
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sale_search"),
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
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = navBottom + 184.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (state.catalog.isEmpty()) {
                    item {
                        HitasCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = if (state.query.isBlank() && state.category == null) {
                                        "Chưa có mặt hàng còn tồn để bán. Kiểm tra kho hoặc nhập hàng."
                                    } else {
                                        "Không thấy hàng phù hợp đang còn trong kho."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = HitasColors.InkMuted,
                                )
                                OutlinedPillButton(
                                    text = "Thêm hàng",
                                    onClick = onAddProduct,
                                )
                            }
                        }
                    }
                } else {
                    items(state.catalog, key = { it.product.id }) { item ->
                        CatalogRow(
                            item = item,
                            onTap = {
                                lastSavedNumber = null
                                viewModel.tap(item.product.id)
                            },
                            onStep = { delta ->
                                item.cartLineIndex?.let { viewModel.step(it, delta) }
                            },
                            onQtyText = { txt ->
                                item.cartLineIndex?.let { viewModel.setLineQty(it, txt) }
                            },
                            onUnit = { unitId ->
                                item.cartLineIndex?.let { viewModel.setLineUnit(it, unitId) }
                            },
                        )
                    }
                }
            }
        }

        CartBar(
            lineCount = state.lineCount,
            totalText = "${VndFormat.format(state.total)} đ",
            onOpen = { cartOpen = true },
            subtitle = "Chạm để xem giỏ và sửa giá",
            actionLabel = "Thanh toán",
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 104.dp),
        )
    }

    if (filterOpen) {
        CatalogFilterSheet(
            showStockFilter = false,
            selectedStock = StockFilter.IN_STOCK,
            onSelectStock = {},
            categories = state.categories,
            selectedCategory = state.category,
            onSelectCategory = viewModel::setCategory,
            onClearAll = { viewModel.setCategory(null) },
            onDismiss = { filterOpen = false },
        )
    }

    if (cartOpen) {
        CartSheet(
            state = state,
            onPrice = viewModel::overridePrice,
            onStep = viewModel::step,
            onPaid = viewModel::setPaid,
            onCredit = viewModel::setOnCredit,
            onSubmit = {
                scope.launch {
                    val res = viewModel.submit()
                    if (res is SubmitResult.Saved) {
                        cartOpen = false
                        lastSavedNumber = res.number
                    }
                }
            },
            onSubmitWithDetails = { name, isCredit, prepayment ->
                scope.launch {
                    val res = viewModel.submitWithDetails(name, isCredit, prepayment)
                    if (res is SubmitResult.Saved) {
                        cartOpen = false
                        lastSavedNumber = res.number
                    }
                }
            },
            onClose = { cartOpen = false },
            onRemoveLine = viewModel::removeLine,
            onRestoreLine = { line ->
                viewModel.loadLines(
                    listOf(
                        SaleDraftLine(
                            productId = line.productId,
                            unitId = line.unitId,
                            qtyBase = line.qtyBase,
                            overrideUnitPrice = if (line.isOverridden) line.unitPrice else null,
                        )
                    )
                )
            },
        )
    }
}
