package com.example.hitasshop.feature.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import com.example.hitasshop.ui.components.LocalHazeState
import com.example.hitasshop.ui.theme.GlassTokens
import dev.chrisbanes.haze.hazeSource
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.hitasshop.domain.Quantities
import com.example.hitasshop.domain.VndFormat
import com.example.hitasshop.feature.parties.PartiesViewModel
import com.example.hitasshop.ui.components.HitasAlertBanner
import com.example.hitasshop.ui.components.HitasCard
import com.example.hitasshop.ui.theme.HitasColors
import com.example.hitasshop.ui.theme.TabularNumberStyle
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
    val review by viewModel.needsReview.collectAsState()
    val recentSales by viewModel.recentSales.collectAsState()
    val customersOwing by partiesViewModel.customersOwing.collectAsState()
    val suppliersOwed by partiesViewModel.suppliersOwed.collectAsState()
    val totalReceivable by partiesViewModel.totalReceivable.collectAsState()
    val totalPayable by partiesViewModel.totalPayable.collectAsState()

    val hazeState = LocalHazeState.current
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(HitasColors.Background)
            .then(if (hazeState != null) Modifier.hazeSource(hazeState) else Modifier)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = navBottom + 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column {
                Text(viewModel.dateLabel, style = MaterialTheme.typography.bodySmall)
                Text("Tổng quan", style = MaterialTheme.typography.headlineMedium)
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = GlassTokens.CardShape,
                color = HitasColors.Ink,
                shadowElevation = 6.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        HitasColors.Accent.copy(alpha = 0.42f),
                                        Color.Transparent,
                                    ),
                                    center = Offset(size.width * 0.92f, size.height * 0.12f),
                                    radius = size.maxDimension * 0.55f,
                                ),
                                radius = size.maxDimension * 0.55f,
                                center = Offset(size.width * 0.92f, size.height * 0.12f),
                            )
                        }
                        .padding(18.dp),
                ) {
                    Text(
                        text = "Doanh thu hôm nay",
                        style = MaterialTheme.typography.bodySmall.copy(color = Color.White.copy(alpha = 0.72f)),
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = VndFormat.format(today.revenue),
                            style = MaterialTheme.typography.displaySmall.copy(color = Color.White),
                        )
                        Text(
                            text = " đ",
                            style = MaterialTheme.typography.titleMedium.copy(color = Color.White.copy(alpha = 0.72f)),
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Lời gộp ${VndFormat.format(today.grossProfit)} đ",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = if (today.grossProfit >= 0L) Color(0xFF7CE0A3) else Color(0xFFFF8E94),
                                fontWeight = FontWeight.Medium,
                            ),
                        )
                        Text(
                            text = "${today.invoiceCount} hóa đơn",
                            style = MaterialTheme.typography.bodySmall.copy(color = Color.White.copy(alpha = 0.72f)),
                        )
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Truy cập nhanh", style = MaterialTheme.typography.titleMedium)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickActionCard("Nhập hàng", "Mua từ NCC", Icons.Default.ShoppingCart, HitasColors.PositiveTint, onOpenPurchase, Modifier.weight(1f))
                    QuickActionCard("Excel", "Import giá", Icons.Default.List, HitasColors.InfoTint, onImportExcel, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickActionCard("Công nợ", "Theo dõi", Icons.Default.Person, HitasColors.WarningTint, onOpenParties, Modifier.weight(1f))
                    QuickActionCard("Kho hàng", "Xem sản phẩm", Icons.Default.ShoppingCart, HitasColors.AccentTint, onOpenCatalog, Modifier.weight(1f))
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HitasCard(
                    modifier = Modifier.weight(1f),
                    onClick = onOpenParties,
                ) {
                    Text("Khách nợ", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${VndFormat.format(totalReceivable)} đ",
                        style = TabularNumberStyle.copy(
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (totalReceivable > 0L) HitasColors.Accent else HitasColors.Ink,
                        ),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text("${customersOwing.size} khách", style = MaterialTheme.typography.bodySmall)
                }
                HitasCard(
                    modifier = Modifier.weight(1f),
                    onClick = onOpenParties,
                ) {
                    Text("Nợ nhà cung cấp", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${VndFormat.format(totalPayable)} đ",
                        style = TabularNumberStyle.copy(fontSize = 19.sp, fontWeight = FontWeight.Bold),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text("${suppliersOwed.size} nhà cung cấp", style = MaterialTheme.typography.bodySmall)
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
            Text(
                text = "Hóa đơn gần đây",
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = HitasColors.InkMuted,
                    fontWeight = FontWeight.Medium,
                ),
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        item {
            if (recentSales.isEmpty()) {
                HitasCard {
                    Text("Chưa có hóa đơn nào hôm nay", style = MaterialTheme.typography.bodySmall)
                }
            } else {
                HitasCard(contentPadding = PaddingValues(0.dp)) {
                    recentSales.forEachIndexed { idx, inv ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenInvoice(inv.number) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = inv.customerName,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(2.dp))
                                val summary = inv.lines.joinToString(", ") { it.productName }
                                if (inv.debt > 0L) {
                                    Text(
                                        text = "${timeFmt.format(inv.createdAt)} · Còn nợ ${VndFormat.format(inv.debt)} đ",
                                        style = MaterialTheme.typography.bodySmall.copy(color = HitasColors.Accent),
                                    )
                                } else {
                                    Text(
                                        text = "${timeFmt.format(inv.createdAt)} · $summary",
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Text(
                                text = "${VndFormat.format(inv.total)} đ",
                                style = TabularNumberStyle.copy(fontWeight = FontWeight.Bold),
                                textAlign = TextAlign.End,
                                modifier = Modifier.padding(start = 12.dp),
                            )
                        }
                        if (idx < recentSales.lastIndex) {
                            HorizontalDivider(color = HitasColors.Border, thickness = 0.5.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionPill(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = HitasColors.SurfaceMuted,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = HitasColors.Ink,
                fontWeight = FontWeight.SemiBold,
            ),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}





@Composable
private fun QuickActionCard(label: String, sublabel: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: androidx.compose.ui.graphics.Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(108.dp),
        shape = GlassTokens.CardShape,
        color = HitasColors.Surface,
        border = BorderStroke(0.5.dp, HitasColors.Border),
        shadowElevation = 2.dp,
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Box(Modifier.size(40.dp).background(tint, RoundedCornerShape(13.dp)), contentAlignment = Alignment.Center) {
                androidx.compose.material3.Icon(icon, contentDescription = label, tint = HitasColors.Ink, modifier = Modifier.size(21.dp))
            }
            Column {
                Text(label, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                Text(sublabel, style = MaterialTheme.typography.bodySmall, color = HitasColors.InkMuted)
            }
        }
    }
}

