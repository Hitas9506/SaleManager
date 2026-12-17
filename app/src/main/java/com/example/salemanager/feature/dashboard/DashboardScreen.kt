package com.example.salemanager.feature.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.salemanager.domain.Quantities
import com.example.salemanager.domain.VndFormat
import com.example.salemanager.domain.model.SaleInvoice
import com.example.salemanager.feature.common.HiddenItemsPrefs
import com.example.salemanager.feature.parties.PartiesViewModel
import com.example.salemanager.feature.settings.LocalOpenSettings
import com.example.salemanager.ui.components.ActionTone
import com.example.salemanager.ui.components.ConfirmActionDialog
import com.example.salemanager.ui.components.GalleryLineVector
import com.example.salemanager.ui.components.GlassCircleButton
import com.example.salemanager.ui.components.GlassSurface
import com.example.salemanager.ui.components.HitasAlertBanner
import com.example.salemanager.ui.components.HitasCard
import com.example.salemanager.ui.components.HitasSnackbarHost
import com.example.salemanager.ui.components.LocalHazeState
import com.example.salemanager.ui.components.LocalOpenInvoices
import com.example.salemanager.ui.components.LocalOpenPurchases
import com.example.salemanager.ui.components.StatusDot
import com.example.salemanager.ui.components.SwipeDeleteRow
import com.example.salemanager.ui.components.showUndoSnackbar
import com.example.salemanager.ui.theme.GlassTokens
import com.example.salemanager.ui.theme.HitasColors
import com.example.salemanager.ui.theme.TabularNumberStyle
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val timeFmt = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.of("Asia/Ho_Chi_Minh"))

@Composable
fun DashboardScreen(
    onImportExcel: () -> Unit = {},
    onOpenPurchase: () -> Unit = {},
    onOpenParties: () -> Unit = {},
    onOpenInvoice: (String) -> Unit = {},
    onOpenCatalog: () -> Unit = {},
    onSignOut: () -> Unit = {},
    viewModel: DashboardViewModel = hiltViewModel(),
    partiesViewModel: PartiesViewModel = hiltViewModel(),
) {
    val today by viewModel.today.collectAsState()
    val weeklyRevenue by viewModel.weeklyRevenue.collectAsState()
    val purchaseSpend by viewModel.purchaseSpend.collectAsState()
    val review by viewModel.needsReview.collectAsState()
    val recentSales by viewModel.recentSales.collectAsState()
    val customersOwing by partiesViewModel.customersOwing.collectAsState()
    val suppliersOwed by partiesViewModel.suppliersOwed.collectAsState()
    val totalReceivable by partiesViewModel.totalReceivable.collectAsState()
    val totalPayable by partiesViewModel.totalPayable.collectAsState()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val onOpenSettings = LocalOpenSettings.current
    val onOpenInvoices = LocalOpenInvoices.current
    val onOpenPurchases = LocalOpenPurchases.current
    var hiddenInvoices by remember {
        mutableStateOf(HiddenItemsPrefs.load(context, HiddenItemsPrefs.KEY_INVOICES))
    }
    var hiddenCustomers by remember {
        mutableStateOf(HiddenItemsPrefs.load(context, HiddenItemsPrefs.KEY_CUSTOMERS))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hiddenInvoices = HiddenItemsPrefs.load(context, HiddenItemsPrefs.KEY_INVOICES)
                hiddenCustomers = HiddenItemsPrefs.load(context, HiddenItemsPrefs.KEY_CUSTOMERS)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var confirmDeleteInvoice by remember { mutableStateOf<SaleInvoice?>(null) }
    val visibleSales = remember(recentSales, hiddenInvoices) {
        recentSales.filter { it.number !in hiddenInvoices }
    }
    val visibleCustomersOwing = remember(customersOwing, hiddenCustomers) {
        customersOwing.filter { it.id !in hiddenCustomers }
    }
    val visibleReceivable = remember(visibleCustomersOwing) {
        visibleCustomersOwing.sumOf { it.balance }
    }

    val hazeState = LocalHazeState.current
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .then(if (hazeState != null) Modifier.hazeSource(hazeState) else Modifier)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = navBottom + 168.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = viewModel.dateLabel,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 14.sp,
                            color = HitasColors.InkMuted,
                        ),
                    )
                    Text(
                        text = "Tổng quan",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            color = HitasColors.Ink,
                        ),
                    )
                }
                GlassCircleButton(
                    onClick = onOpenSettings,
                    icon = Icons.Default.Settings,
                    contentDescription = "Cài đặt chuyển khoản",
                    size = 48.dp,
                )
            }
        }

        item {
            HitasCard(
                onClick = onOpenInvoices,
                contentPadding = PaddingValues(20.dp),
            ) {
                Text(
                    text = "Doanh thu hôm nay",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 14.sp,
                        color = HitasColors.OnPositiveTint,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = VndFormat.format(today.revenue),
                        style = TabularNumberStyle.copy(
                            fontSize = 44.sp,
                            fontWeight = FontWeight.Bold,
                            color = HitasColors.OnPositiveTint,
                        ),
                    )
                    Text(
                        text = " đ",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 20.sp,
                            color = HitasColors.OnPositiveTint,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = HitasColors.PositiveTint,
                    ) {
                        Text(
                            text = "Lời gộp ${VndFormat.format(today.grossProfit)} đ",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 13.sp,
                                color = HitasColors.OnPositiveTint,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    Text(
                        text = "${today.invoiceCount} hóa đơn",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 13.sp,
                            color = HitasColors.Ink,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                }
                if (weeklyRevenue.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    RevenueSparklineChart(points = weeklyRevenue)
                }
            }
        }

        item {
            HitasCard(
                onClick = { onOpenPurchases?.invoke() ?: onOpenPurchase() },
                contentPadding = PaddingValues(18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Vốn nhập hàng hôm nay",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 14.sp,
                            color = HitasColors.InkMuted,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${purchaseSpend.todayCount} phiếu nhập",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 13.sp,
                            color = HitasColors.InkMuted,
                        ),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = VndFormat.format(purchaseSpend.todayTotal),
                        style = TabularNumberStyle.copy(
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Bold,
                            color = HitasColors.Ink,
                        ),
                    )
                    Text(
                        text = " đ",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 18.sp,
                            color = HitasColors.InkMuted,
                        ),
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = HitasColors.AccentTint,
                    ) {
                        Text(
                            text = "Tháng này ${VndFormat.format(purchaseSpend.monthTotal)} đ",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 13.sp,
                                color = HitasColors.OnAccentTint,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    Text(
                        text = "${purchaseSpend.monthCount} phiếu tháng",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 13.sp,
                            color = HitasColors.InkMuted,
                        ),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Truy cập nhanh",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = HitasColors.Ink,
                    ),
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickActionCard("Nhập hàng", "Nhập kho mới", Icons.Default.ShoppingCart, HitasColors.PositiveTint, HitasColors.OnPositiveTint, onOpenPurchase, Modifier.weight(1f))
                    QuickActionCard("Nhập CSV", "Nhập hàng loạt", GalleryLineVector, HitasColors.AccentTint, HitasColors.OnAccentTint, onImportExcel, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickActionCard("Công nợ", "Theo dõi", Icons.Default.Person, HitasColors.PeachTint, HitasColors.OnPeachTint, onOpenParties, Modifier.weight(1f))
                    QuickActionCard("Kho hàng", "Xem sản phẩm", Icons.AutoMirrored.Filled.List, HitasColors.AccentTint, HitasColors.Accent, onOpenCatalog, Modifier.weight(1f))
                }
            }
        }

        item {
            HitasCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = onOpenParties,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Khách đang nợ",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = HitasColors.InkMuted,
                            ),
                        )
                        Text(
                            text = "${VndFormat.format(visibleReceivable)} đ",
                            style = TabularNumberStyle.copy(
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                                color = HitasColors.Ink,
                            ),
                        )
                    }
                    Text(
                        text = "${visibleCustomersOwing.size} khách",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 13.sp,
                            color = HitasColors.InkMuted,
                        ),
                    )
                }
            }
        }

        if (review.isNotEmpty()) {
            item {
                val first = review.first()
                val text = if (review.size == 1) {
                    "${first.name} còn ${Quantities.format(first.stockBase, first.units)} — cần kiểm tra"
                } else {
                    "${review.size} mặt hàng tồn âm — cần kiểm tra"
                }
                HitasAlertBanner(text = text, onClick = onOpenCatalog)
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Hóa đơn gần đây",
                    style = MaterialTheme.typography.titleMedium,
                )
                if (onOpenInvoices != null) {
                    TextButton(onClick = onOpenInvoices) {
                        Text(
                            text = "Xem tất cả",
                            color = HitasColors.Accent,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }

        item {
            if (visibleSales.isEmpty()) {
                HitasCard {
                    Text("Chưa có hóa đơn nào hôm nay", style = MaterialTheme.typography.bodyMedium, color = HitasColors.Ink)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    visibleSales.forEach { inv ->
                        SwipeDeleteRow(
                            onRequestDelete = { confirmDeleteInvoice = inv },
                        ) {
                            HitasCard(
                                onClick = { onOpenInvoice(inv.number) },
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = inv.customerName,
                                            style = MaterialTheme.typography.titleMedium.copy(color = HitasColors.Ink),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(Modifier.height(3.dp))
                                        val summary = inv.lines.joinToString(", ") { it.productName }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            StatusDot(
                                                color = if (inv.debt > 0L) HitasColors.Accent else HitasColors.Positive,
                                                size = 6.dp,
                                            )
                                            if (inv.debt > 0L) {
                                                Text(
                                                    text = "${timeFmt.format(inv.createdAt)} · Còn nợ ${VndFormat.format(inv.debt)} đ",
                                                    style = MaterialTheme.typography.bodySmall.copy(color = HitasColors.Accent),
                                                )
                                            } else {
                                                Text(
                                                    text = "${timeFmt.format(inv.createdAt)} · $summary",
                                                    style = MaterialTheme.typography.bodySmall.copy(color = HitasColors.Ink),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "${VndFormat.format(inv.total)} đ",
                                        style = TabularNumberStyle.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = HitasColors.Ink,
                                        ),
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.padding(start = 12.dp),
                                    )
                                }
                            }
                        }
                    }
                }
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

    confirmDeleteInvoice?.let { inv ->
        ConfirmActionDialog(
            title = "Xóa hóa đơn khỏi danh sách?",
            message = "Xóa hóa đơn ${inv.number} (${VndFormat.format(inv.total)} đ) khỏi lịch sử hiển thị? Bạn có 5 giây để hoàn tác.",
            confirmLabel = "Xóa hóa đơn",
            tone = ActionTone.DELETE,
            onConfirm = {
                confirmDeleteInvoice = null
                hiddenInvoices = HiddenItemsPrefs.hide(context, HiddenItemsPrefs.KEY_INVOICES, inv.number)
                scope.launch {
                    showUndoSnackbar(
                        snackbarHostState = snackbarHostState,
                        message = "Đã xóa hóa đơn ${inv.number}",
                        onUndo = {
                            hiddenInvoices = HiddenItemsPrefs.unhide(context, HiddenItemsPrefs.KEY_INVOICES, inv.number)
                        },
                    )
                }
            },
            onDismiss = { confirmDeleteInvoice = null },
        )
    }
}

@Composable
private fun RevenueSparklineChart(
    points: List<DailyRevenuePoint>,
    modifier: Modifier = Modifier,
) {
    val maxVal = (points.maxOfOrNull { it.revenue } ?: 0L).coerceAtLeast(1L)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "Xu hướng 7 ngày gần nhất",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 13.sp,
                color = HitasColors.InkMuted,
                fontWeight = FontWeight.SemiBold,
            ),
        )
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp),
        ) {
            if (points.isEmpty()) return@Canvas
            val w = size.width
            val h = size.height
            val padTop = 8.dp.toPx()
            val padBottom = 6.dp.toPx()
            val usableH = (h - padTop - padBottom).coerceAtLeast(1f)
            val padX = 8.dp.toPx()
            val usableW = (w - padX * 2f).coerceAtLeast(1f)
            val stepX = if (points.size > 1) usableW / (points.size - 1) else 0f

            val coords = points.mapIndexed { idx, pt ->
                val x = padX + idx * stepX
                val ratio = pt.revenue.toFloat() / maxVal.toFloat()
                val y = padTop + usableH * (1f - ratio)
                Offset(x, y)
            }

            // Baseline guide
            drawLine(
                color = HitasColors.Positive.copy(alpha = 0.18f),
                start = Offset(padX, h - padBottom),
                end = Offset(w - padX, h - padBottom),
                strokeWidth = 1.dp.toPx(),
            )

            if (coords.size >= 2) {
                val strokePath = Path().apply {
                    moveTo(coords[0].x, coords[0].y)
                    for (i in 1 until coords.size) {
                        val prev = coords[i - 1]
                        val curr = coords[i]
                        val midX = (prev.x + curr.x) / 2f
                        cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                    }
                }
                val fillPath = Path().apply {
                    addPath(strokePath)
                    lineTo(coords.last().x, h - padBottom)
                    lineTo(coords.first().x, h - padBottom)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        0.0f to HitasColors.PositiveTint,
                        1.0f to Color.Transparent,
                    ),
                )
                drawPath(
                    path = strokePath,
                    color = HitasColors.Positive,
                    style = Stroke(
                        width = 3.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            }

            coords.forEachIndexed { idx, pt ->
                val isToday = idx == coords.lastIndex
                if (isToday) {
                    drawCircle(
                        color = HitasColors.Positive,
                        radius = 5.dp.toPx(),
                        center = pt,
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 2.dp.toPx(),
                        center = pt,
                    )
                } else {
                    drawCircle(
                        color = HitasColors.Positive.copy(alpha = 0.65f),
                        radius = 2.8.dp.toPx(),
                        center = pt,
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            points.forEachIndexed { idx, pt ->
                val isToday = idx == points.lastIndex
                Text(
                    text = pt.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 12.sp,
                        color = if (isToday) HitasColors.Ink else HitasColors.InkSubtle,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun QuickActionCard(
    label: String,
    sublabel: String,
    icon: ImageVector,
    tint: Color,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassSurface(
        modifier = modifier
            .heightIn(min = 66.dp)
            .clip(GlassTokens.CardShape)
            .clickable(onClick = onClick),
        shape = GlassTokens.CardShape,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(tint, GlassTokens.InnerCardShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = HitasColors.Ink,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = sublabel,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        color = HitasColors.InkMuted,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
