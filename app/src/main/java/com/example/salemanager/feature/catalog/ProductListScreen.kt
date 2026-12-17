package com.example.salemanager.feature.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.salemanager.domain.PriceResolver
import com.example.salemanager.domain.VndFormat
import com.example.salemanager.domain.catalog.DefaultUnit
import com.example.salemanager.domain.catalog.StockFilter
import com.example.salemanager.domain.model.PriceTier
import com.example.salemanager.domain.model.Product
import com.example.salemanager.ui.components.ActionTone
import com.example.salemanager.ui.components.ActiveFilterStrip
import com.example.salemanager.ui.components.CatalogFilterSheet
import com.example.salemanager.ui.components.ConfirmActionDialog
import com.example.salemanager.ui.components.FilterActionButton
import com.example.salemanager.ui.components.GlassCircleButton
import com.example.salemanager.ui.components.GlassSurface
import com.example.salemanager.ui.components.HitasCard
import com.example.salemanager.ui.components.HitasSnackbarHost
import com.example.salemanager.ui.components.ProductImageStore
import com.example.salemanager.ui.components.LocalHazeState
import com.example.salemanager.ui.components.LocalSetSelectionMode
import com.example.salemanager.ui.components.ProductThumbnail
import com.example.salemanager.ui.components.SearchField
import com.example.salemanager.ui.components.StatusDot
import com.example.salemanager.ui.components.SwipeDeleteRow
import com.example.salemanager.ui.components.showUndoSnackbar
import com.example.salemanager.ui.components.stockFilterLabel
import com.example.salemanager.ui.theme.GlassTokens
import com.example.salemanager.ui.theme.HitasColors
import com.example.salemanager.ui.theme.TabularNumberStyle
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.launch

val LocalOpenCsvImport = staticCompositionLocalOf<(() -> Unit)?> { null }
val LocalBulkPurchaseProducts = staticCompositionLocalOf<((List<Product>) -> Unit)?> { null }

@Composable
fun ProductListScreen(
    onAdd: () -> Unit = {},
    onEdit: (String) -> Unit,
    onOpenPurchase: () -> Unit = {},
    onOpenPriceImport: () -> Unit = {},
    onOpenStockImport: () -> Unit = {},
    onOpenCsvImport: () -> Unit = LocalOpenCsvImport.current ?: {},
    onBulkPurchase: (List<Product>) -> Unit = LocalBulkPurchaseProducts.current ?: { onOpenPurchase() },
    viewModel: ProductListViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showQuickAdd by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var filterOpen by remember { mutableStateOf(false) }
    var pendingDeleteIds by remember { mutableStateOf(emptySet<String>()) }
    var confirmDeleteProduct by remember { mutableStateOf<Product?>(null) }
    var selectedIds by remember { mutableStateOf(emptySet<String>()) }
    var confirmBulkDelete by remember { mutableStateOf(false) }

    val hazeState = LocalHazeState.current
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val visibleRows = remember(state.rows, pendingDeleteIds) {
        state.rows.filter { it.product.id !in pendingDeleteIds }
    }
    val inSelectionMode = selectedIds.isNotEmpty()
    val setSelectionMode = LocalSetSelectionMode.current
    DisposableEffect(inSelectionMode) {
        setSelectionMode(inSelectionMode)
        onDispose { setSelectionMode(false) }
    }

    val activeFilters = buildList {
        if (state.stock != StockFilter.ALL) add(stockFilterLabel(state.stock))
        state.category?.let { add(it) }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .then(if (hazeState != null) Modifier.hazeSource(hazeState) else Modifier),
        ) {
            if (inSelectionMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        GlassCircleButton(
                            onClick = { selectedIds = emptySet() },
                            icon = Icons.Default.Close,
                            contentDescription = "Hủy chọn",
                        )
                        Text(
                            text = "Đã chọn ${selectedIds.size}",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = HitasColors.Ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val allSelected = visibleRows.isNotEmpty() && visibleRows.all { it.product.id in selectedIds }
                    TextButton(
                        onClick = {
                            selectedIds = if (allSelected) emptySet() else visibleRows.map { it.product.id }.toSet()
                        },
                    ) {
                        Text(
                            text = if (allSelected) "Bỏ chọn" else "Chọn tất cả",
                            color = HitasColors.Accent,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Kho hàng",
                    style = MaterialTheme.typography.headlineLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    TextButton(onClick = onOpenPurchase) {
                        Text(
                            text = "Nhập hàng",
                            color = HitasColors.Accent,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    GlassCircleButton(
                        onClick = { showQuickAdd = true },
                        icon = Icons.Default.Add,
                        contentDescription = "Thêm hàng",
                    )
                    Box {
                        GlassCircleButton(
                            onClick = { menuOpen = true },
                            icon = Icons.Default.MoreVert,
                            contentDescription = "Khác",
                            size = 44.dp,
                            modifier = Modifier.testTag("stock_overflow"),
                        )
                        com.example.salemanager.ui.components.HitasDropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false },
                        ) {
                            com.example.salemanager.ui.components.HitasDropdownMenuItem(
                                text = "Nhập CSV",
                                onClick = {
                                    menuOpen = false
                                    onOpenCsvImport()
                                },
                            )
                        }
                    }
                }
            }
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
                    placeholder = "Tìm tên hàng, danh mục...",
                    modifier = Modifier.weight(1f),
                )
                FilterActionButton(
                    activeCount = activeFilters.size,
                    onClick = { filterOpen = true },
                    modifier = Modifier.testTag("stock_filter_button"),
                )
            }

            if (activeFilters.isNotEmpty()) {
                ActiveFilterStrip(
                    labels = activeFilters,
                    onClearAll = {
                        viewModel.setStockFilter(StockFilter.ALL)
                        viewModel.setCategory(null)
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            } else {
                Spacer(Modifier.height(10.dp))
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .testTag("product_list"),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = navBottom + if (inSelectionMode) 224.dp else 168.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                items(visibleRows, key = { it.product.id }) { row ->
                    val p = row.product
                    val isSelected = p.id in selectedIds
                    val defaultUnit = if (p.units.isNotEmpty()) DefaultUnit.pick(p, PriceTier.RETAIL) else null
                    val retailPrice = defaultUnit?.let { PriceResolver.defaultPrice(p, it.id) }
                    val priceLabel = when {
                        retailPrice != null ->
                            if (p.units.size > 1) "${VndFormat.format(retailPrice)} đ/${defaultUnit.name}"
                            else "${VndFormat.format(retailPrice)} đ"
                        p.currentCost != null -> {
                            val uName = p.units.find { it.id == p.currentCost.unitId }?.name
                            "${VndFormat.format(p.currentCost.amount)} đ" + (uName?.let { "/$it" } ?: "")
                        }
                        else -> "Chưa có giá"
                    }

                    val cardContent: @Composable () -> Unit = {
                        HitasCard(
                            selected = isSelected,
                            onClick = {
                                if (inSelectionMode) {
                                    selectedIds = if (isSelected) selectedIds - p.id else selectedIds + p.id
                                } else {
                                    onEdit(p.id)
                                }
                            },
                            onLongClick = { selectedIds = selectedIds + p.id },
                            contentPadding = PaddingValues(start = 8.dp, top = 8.dp, bottom = 8.dp, end = 10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(60.dp)
                                        .clip(GlassTokens.InnerCardShape)
                                        .clickable {
                                            selectedIds = if (isSelected) selectedIds - p.id else selectedIds + p.id
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    ProductThumbnail(
                                        productId = p.id,
                                        name = p.name,
                                        category = p.category,
                                        aliases = p.aliases,
                                        size = 60.dp,
                                        cornerRadius = GlassTokens.InnerCardCorner,
                                    )
                                    if (isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .matchParentSize()
                                                .background(HitasColors.Accent.copy(alpha = 0.86f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Đã chọn",
                                                tint = Color.White,
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                    }
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = p.name,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        color = HitasColors.Ink,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = priceLabel,
                                        style = TabularNumberStyle.copy(
                                            fontSize = 14.sp,
                                            color = HitasColors.Ink,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val locSuffix = if (p.location.isNotBlank()) " · ${p.location}" else ""
                                    when {
                                        row.negativeStock -> Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            StatusDot(color = HitasColors.Warning, size = 6.dp)
                                            Text(
                                                text = "Tồn âm: ${row.stockText}$locSuffix",
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontSize = 11.sp,
                                                    color = HitasColors.OnWarningTint,
                                                    fontWeight = FontWeight.Medium,
                                                ),
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        p.stockBase <= 0L -> Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            StatusDot(color = HitasColors.Danger, size = 6.dp)
                                            Text(
                                                text = "Hết hàng$locSuffix",
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontSize = 11.sp,
                                                    color = HitasColors.Danger,
                                                    fontWeight = FontWeight.Medium,
                                                ),
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        else -> Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            StatusDot(color = HitasColors.Positive, size = 6.dp)
                                            Text(
                                                text = "Tồn: ${row.stockText}$locSuffix",
                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                                color = HitasColors.InkMuted,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (inSelectionMode) {
                        cardContent()
                    } else {
                        SwipeDeleteRow(onRequestDelete = { confirmDeleteProduct = p }) {
                            cardContent()
                        }
                    }
                }
            }
        }

        if (inSelectionMode) {
            GlassSurface(
                shape = GlassTokens.CardShape,
                hazeState = hazeState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = navBottom + 96.dp, start = 16.dp, end = 16.dp)
                    .fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    com.example.salemanager.ui.components.HitasTintedButton(
                        text = "Nhập hàng (${selectedIds.size})",
                        tintColor = HitasColors.Positive,
                        onClick = {
                            val picked = visibleRows.map { it.product }.filter { it.id in selectedIds }
                            selectedIds = emptySet()
                            onBulkPurchase(picked)
                        },
                        height = 46.dp,
                        modifier = Modifier.weight(1f),
                    )
                    com.example.salemanager.ui.components.HitasTintedButton(
                        text = "Xóa (${selectedIds.size})",
                        tintColor = HitasColors.Danger,
                        onClick = { confirmBulkDelete = true },
                        height = 46.dp,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        HitasSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 10.dp, start = 16.dp, end = 16.dp),
        )
    }

    if (confirmBulkDelete && selectedIds.isNotEmpty()) {
        val count = selectedIds.size
        ConfirmActionDialog(
            title = "Xóa $count sản phẩm đã chọn?",
            message = "Xóa $count sản phẩm đang chọn khỏi kho hàng? Thao tác này không thể hoàn tác.",
            confirmLabel = "Xóa tất cả",
            tone = ActionTone.DELETE,
            onConfirm = {
                val toDelete = selectedIds.toList()
                confirmBulkDelete = false
                selectedIds = emptySet()
                scope.launch {
                    var deletedCount = 0
                    toDelete.forEach { id ->
                        if (viewModel.deleteProduct(id)) {
                            deletedCount++
                            ProductImageStore.deleteCustomImage(context, id)
                            ProductImageStore.deleteLocationImage(context, id)
                        }
                    }
                    snackbarHostState.showSnackbar(
                        message = if (deletedCount == count) {
                            "Đã xóa $deletedCount sản phẩm khỏi kho"
                        } else {
                            "Đã xóa $deletedCount/$count sản phẩm khỏi kho"
                        },
                        duration = SnackbarDuration.Short,
                    )
                }
            },
            onDismiss = { confirmBulkDelete = false },
        )
    }

    confirmDeleteProduct?.let { target ->
        ConfirmActionDialog(
            title = "Xóa sản phẩm?",
            message = "Bạn có chắc muốn xóa \"${target.name}\" khỏi kho hàng? Bạn có 5 giây để hoàn tác.",
            confirmLabel = "Xóa sản phẩm",
            tone = ActionTone.DELETE,
            onConfirm = {
                confirmDeleteProduct = null
                pendingDeleteIds = pendingDeleteIds + target.id
                scope.launch {
                    val deleted = viewModel.deleteProduct(target.id)
                    if (!deleted) {
                        pendingDeleteIds = pendingDeleteIds - target.id
                        snackbarHostState.showSnackbar(
                            message = "Không xóa được sản phẩm, kiểm tra kết nối.",
                            duration = SnackbarDuration.Short,
                        )
                        return@launch
                    }
                    showUndoSnackbar(
                        snackbarHostState = snackbarHostState,
                        message = "Đã xóa \"${target.name}\"",
                        onUndo = {
                            pendingDeleteIds = pendingDeleteIds - target.id
                            scope.launch { viewModel.restoreProduct(target) }
                        },
                        onCommit = {
                            pendingDeleteIds = pendingDeleteIds - target.id
                            ProductImageStore.deleteCustomImage(context, target.id)
                            ProductImageStore.deleteLocationImage(context, target.id)
                        },
                    )
                }
            },
            onDismiss = { confirmDeleteProduct = null },
        )
    }

    if (filterOpen) {
        CatalogFilterSheet(
            showStockFilter = true,
            selectedStock = state.stock,
            onSelectStock = viewModel::setStockFilter,
            categories = state.categories,
            selectedCategory = state.category,
            onSelectCategory = viewModel::setCategory,
            onClearAll = {
                viewModel.setStockFilter(StockFilter.ALL)
                viewModel.setCategory(null)
            },
            onDismiss = { filterOpen = false },
        )
    }

    if (showQuickAdd) {
        ProductQuickAddSheet(
            onSaved = { showQuickAdd = false },
            onDismiss = { showQuickAdd = false },
            onOpenFullEditor = {
                showQuickAdd = false
                onAdd()
            },
        )
    }
}
