package com.example.salemanager.feature.sale

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.salemanager.domain.SaleDraftLine
import com.example.salemanager.domain.VndFormat
import com.example.salemanager.domain.catalog.StockFilter
import com.example.salemanager.core.AppNotificationBus
import com.example.salemanager.domain.model.Product
import com.example.salemanager.feature.purchase.SubmitResult
import com.example.salemanager.feature.slip.PendingSaleLines
import com.example.salemanager.ui.components.ActiveFilterStrip
import com.example.salemanager.ui.components.CatalogFilterSheet
import com.example.salemanager.ui.components.FilterActionButton
import com.example.salemanager.ui.components.GlassCircleButton
import com.example.salemanager.ui.components.GlassDialogContainer
import com.example.salemanager.ui.components.HitasCard
import com.example.salemanager.ui.components.HitasDropdownMenu
import com.example.salemanager.ui.components.HitasDropdownMenuItem
import com.example.salemanager.ui.components.LocalHazeState
import com.example.salemanager.ui.components.LocalOpenInvoices
import com.example.salemanager.ui.components.LocalOpenPurchases
import com.example.salemanager.ui.components.OutlinedPillButton
import com.example.salemanager.ui.components.ProductImageStore
import com.example.salemanager.ui.components.SearchField
import com.example.salemanager.ui.theme.GlassTokens
import com.example.salemanager.ui.theme.HitasColors
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    var locationPreviewProduct by remember { mutableStateOf<Product?>(null) }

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
    val onOpenInvoices = LocalOpenInvoices.current
    val onOpenPurchases = LocalOpenPurchases.current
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
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = HitasColors.Ink,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (onOpenScan != null) {
                    Box {
                        GlassCircleButton(
                            onClick = { menuOpen = true },
                            icon = Icons.Default.MoreVert,
                            contentDescription = "Tùy chọn",
                            size = 44.dp,
                        )
                        HitasDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            HitasDropdownMenuItem(
                                text = "Quét phiếu",
                                onClick = {
                                    menuOpen = false
                                    onOpenScan()
                                },
                            )
                            if (onOpenInvoices != null) {
                                HitasDropdownMenuItem(
                                    text = "Quản lý hóa đơn",
                                    onClick = {
                                        menuOpen = false
                                        onOpenInvoices()
                                    },
                                )
                            }
                            if (onOpenPurchases != null) {
                                HitasDropdownMenuItem(
                                    text = "Quản lý phiếu nhập",
                                    onClick = {
                                        menuOpen = false
                                        onOpenPurchases()
                                    },
                                )
                            }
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
                contentPadding = PaddingValues(bottom = navBottom + 196.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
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
                            onAvatarClick = { locationPreviewProduct = item.product },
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
                .padding(start = 14.dp, end = 14.dp, bottom = 92.dp),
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
                        AppNotificationBus.post(
                            if (state.onCredit) "Đã lưu đơn ghi nợ ${res.number}"
                            else "Đã tạo hóa đơn bán ${res.number}"
                        )
                    } else if (res is SubmitResult.Failed) {
                        AppNotificationBus.post(res.message)
                    }
                }
            },
            onSubmitWithDetails = { name, isCredit, prepayment ->
                scope.launch {
                    val res = viewModel.submitWithDetails(name, isCredit, prepayment)
                    if (res is SubmitResult.Saved) {
                        cartOpen = false
                        lastSavedNumber = res.number
                        AppNotificationBus.post(
                            if (isCredit) "Đã lưu đơn ghi nợ ${res.number}"
                            else "Đã tạo hóa đơn bán ${res.number}"
                        )
                    } else if (res is SubmitResult.Failed) {
                        AppNotificationBus.post(res.message)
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

    locationPreviewProduct?.let { product ->
        ProductLocationPreviewDialog(
            product = product,
            onDismiss = { locationPreviewProduct = null },
        )
    }
}

@Composable
private fun ProductLocationPreviewDialog(
    product: Product,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val locationBitmap by produceState<ImageBitmap?>(
        initialValue = null,
        product.id,
        product.locationImageKey,
    ) {
        value = withContext(Dispatchers.IO) {
            ProductImageStore.loadLocationBitmap(context, product.id)
        }
    }
    val hasLocationText = product.location.isNotBlank()

    GlassDialogContainer(onDismissRequest = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = product.name,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = HitasColors.Ink,
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (product.category.isNotBlank()) {
                Text(
                    text = product.category,
                    style = MaterialTheme.typography.bodySmall.copy(color = HitasColors.InkMuted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        val bmp = locationBitmap
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = "Ảnh vị trí ${product.name}",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 160.dp, max = 300.dp)
                    .clip(GlassTokens.InnerCardShape)
                    .background(HitasColors.DarkImageBg),
            )
        } else {
            Surface(
                shape = GlassTokens.InnerCardShape,
                color = HitasColors.SurfaceMuted,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp, horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Chưa có ảnh vị trí sản phẩm",
                        style = MaterialTheme.typography.bodyMedium.copy(color = HitasColors.InkMuted),
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (hasLocationText) HitasColors.AccentTint else HitasColors.SurfaceMuted,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Vị trí trong tiệm",
                    style = MaterialTheme.typography.labelSmall.copy(color = HitasColors.InkMuted),
                )
                Text(
                    text = if (hasLocationText) product.location else "Chưa ghi mô tả vị trí",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = if (hasLocationText) HitasColors.Accent else HitasColors.InkMuted,
                    ),
                )
            }
        }

        OutlinedPillButton(
            text = "Đóng",
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
