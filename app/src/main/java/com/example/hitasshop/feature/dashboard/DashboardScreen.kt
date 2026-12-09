package com.example.hitasshop.feature.dashboard

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.hitasshop.domain.Quantities
import com.example.hitasshop.domain.VndFormat
import com.example.hitasshop.feature.parties.PartiesViewModel
import com.example.hitasshop.ui.components.GalleryLineVector
import com.example.hitasshop.ui.components.HitasAlertBanner
import com.example.hitasshop.ui.components.HitasCard
import com.example.hitasshop.ui.components.LocalHazeState
import com.example.hitasshop.ui.components.StatusDot
import com.example.hitasshop.ui.theme.GlassTokens
import com.example.hitasshop.ui.theme.HitasColors
import com.example.hitasshop.ui.theme.TabularNumberStyle
import dev.chrisbanes.haze.hazeSource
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
                    Text(viewModel.dateLabel, style = MaterialTheme.typography.bodySmall, color = HitasColors.InkMuted)
                    Text("Tổng quan", style = MaterialTheme.typography.headlineLarge)
                }
                TextButton(onClick = onSignOut) {
                    Text("Đăng xuất", color = HitasColors.InkMuted, fontWeight = FontWeight.Medium)
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = GlassTokens.CardShape,
                color = HitasColors.Ink,
                shadowElevation = 4.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                ) {
                    Text(
                        text = "Doanh thu hôm nay",
                        style = MaterialTheme.typography.bodySmall.copy(color = HitasColors.OnAccent.copy(alpha = 0.78f)),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = VndFormat.format(today.revenue),
                            style = TabularNumberStyle.copy(
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Bold,
                                color = HitasColors.OnAccent,
                            ),
                        )
                        Text(
                            text = " đ",
                            style = MaterialTheme.typography.titleMedium.copy(color = HitasColors.OnAccent.copy(alpha = 0.78f)),
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Lời gộp ${VndFormat.format(today.grossProfit)} đ",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = if (today.grossProfit >= 0L) HitasColors.PositiveTint else HitasColors.AccentTint,
                                fontWeight = FontWeight.Medium,
                            ),
                        )
                        Text(
                            text = "${today.invoiceCount} hóa đơn",
                            style = MaterialTheme.typography.bodySmall.copy(color = HitasColors.OnAccent.copy(alpha = 0.78f)),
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
                    QuickActionCard("Bảng giá", "Nhập Excel", GalleryLineVector, HitasColors.InfoTint, onImportExcel, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickActionCard("Công nợ", "Theo dõi", Icons.Default.Person, HitasColors.WarningTint, onOpenParties, Modifier.weight(1f))
                    QuickActionCard("Kho hàng", "Xem sản phẩm", Icons.AutoMirrored.Filled.List, HitasColors.AccentTint, onOpenCatalog, Modifier.weight(1f))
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
                    Text("Khách nợ", style = MaterialTheme.typography.bodySmall, color = HitasColors.InkMuted)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${VndFormat.format(totalReceivable)} đ",
                        style = TabularNumberStyle.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (totalReceivable > 0L) HitasColors.Accent else HitasColors.Ink,
                        ),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text("${customersOwing.size} khách", style = MaterialTheme.typography.bodySmall, color = HitasColors.InkMuted)
                }
                HitasCard(
                    modifier = Modifier.weight(1f),
                    onClick = onOpenParties,
                ) {
                    Text("Nợ nhà cung cấp", style = MaterialTheme.typography.bodySmall, color = HitasColors.InkMuted)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${VndFormat.format(totalPayable)} đ",
                        style = TabularNumberStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text("${suppliersOwed.size} nhà cung cấp", style = MaterialTheme.typography.bodySmall, color = HitasColors.InkMuted)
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
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        item {
            if (recentSales.isEmpty()) {
                HitasCard {
                    Text("Chưa có hóa đơn nào hôm nay", style = MaterialTheme.typography.bodyMedium, color = HitasColors.InkMuted)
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
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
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
private fun QuickActionCard(
    label: String,
    sublabel: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(84.dp),
        shape = RoundedCornerShape(20.dp),
        color = HitasColors.Surface,
        border = BorderStroke(0.5.dp, HitasColors.Border),
        shadowElevation = 2.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(tint, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = HitasColors.Ink, modifier = Modifier.size(20.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(label, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(sublabel, style = MaterialTheme.typography.bodySmall, color = HitasColors.InkMuted, maxLines = 1)
            }
        }
    }
}
