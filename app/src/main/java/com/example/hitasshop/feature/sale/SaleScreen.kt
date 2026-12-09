package com.example.hitasshop.feature.sale

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.hitasshop.domain.VndFormat
import com.example.hitasshop.domain.catalog.StockFilter
import com.example.hitasshop.feature.purchase.SubmitResult
import com.example.hitasshop.feature.slip.PendingSaleLines
import com.example.hitasshop.ui.components.FilterChip
import com.example.hitasshop.ui.components.HitasCard
import com.example.hitasshop.ui.components.LocalHazeState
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
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, pendingSaleLines) {
        pendingSaleLines?.consume()?.let { payload ->
            viewModel.loadLines(payload.lines, payload.customerName)
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                pendingSaleLines?.consume()?.let { payload ->
                    viewModel.loadLines(payload.lines, payload.customerName)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val state by viewModel.state.collectAsState()
    val scope = rememberCoroutineScope()
    var cartOpen by remember { mutableStateOf(false) }
    var lastSavedNumber by remember { mutableStateOf<String?>(null) }
    var menuOpen by remember { mutableStateOf(false) }

    val selectedCustomer = state.customers.find { it.id == state.selectedCustomerId }
    val hazeState = LocalHazeState.current
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(HitasColors.Background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .then(if (hazeState != null) Modifier.hazeSource(hazeState) else Modifier)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Bán hàng", style = MaterialTheme.typography.headlineMedium)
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

            TierSegmented(selected = state.tier, onSelect = viewModel::setTier)

            CustomerPicker(
                selectedCustomer = selectedCustomer,
                customers = state.customers,
                customerQuery = state.customerQuery,
                customerMatches = state.customerMatches,
                canQuickAdd = state.canQuickAdd,
                onQueryChange = viewModel::setCustomerQuery,
                onSelect = viewModel::selectCustomer,
                onQuickAdd = { name -> scope.launch { viewModel.quickAddCustomer(name) } },
            )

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
                        )
                        TextButton(onClick = { onSaved(number) }) {
                            Text("Xem phiếu", color = HitasColors.Accent)
                        }
                    }
                }
            }

            SearchField(
                value = state.query,
                onValueChange = viewModel::setQuery,
                placeholder = "Tìm hàng theo tên hoặc mã",
                modifier = Modifier.testTag("sale_search"),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StockFilter.entries.forEach { sf ->
                    FilterChip(
                        text = stockFilterLabel(sf),
                        selected = state.stockFilter == sf,
                        onClick = { viewModel.setStockFilter(sf) },
                        isGlass = false,
                    )
                }
                state.categories.forEach { cat ->
                    val picked = state.category == cat
                    FilterChip(
                        text = cat,
                        selected = picked,
                        onClick = { viewModel.setCategory(if (picked) null else cat) },
                        isGlass = false,
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = navBottom + 180.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (state.catalog.isEmpty()) {
                    item {
                        HitasCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = if (state.query.isBlank()) {
                                        "Chưa có hàng. Thêm hàng đầu tiên."
                                    } else {
                                        "Không thấy \"${state.query}\". Thêm hàng này?"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                OutlinedButton(onClick = onAddProduct) {
                                    Text("Thêm hàng", color = HitasColors.Accent)
                                }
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

        val customerSummary = buildString {
            append(selectedCustomer?.name ?: "Khách vãng lai")
            append(" · ")
            append(if (state.onCredit && state.debt > 0L) "Nợ ${VndFormat.format(state.debt)}đ" else "Thu đủ")
        }
        CartBar(
            lineCount = state.lineCount,
            totalText = "${VndFormat.format(state.total)}đ",
            onOpen = { cartOpen = true },
            subtitle = customerSummary,
            actionLabel = "Xem giỏ",
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 104.dp),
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
            onClose = { cartOpen = false },
        )
    }
}

private fun stockFilterLabel(sf: StockFilter): String = when (sf) {
    StockFilter.ALL -> "Tất cả"
    StockFilter.IN_STOCK -> "Còn hàng"
    StockFilter.OUT_OF_STOCK -> "Hết hàng"
    StockFilter.NEGATIVE -> "Tồn âm"
}
