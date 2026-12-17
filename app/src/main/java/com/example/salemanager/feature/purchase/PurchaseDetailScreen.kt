package com.example.salemanager.feature.purchase

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.salemanager.core.AppNotificationBus
import com.example.salemanager.domain.Quantities
import com.example.salemanager.domain.VndFormat
import com.example.salemanager.domain.model.PurchaseInvoice
import com.example.salemanager.domain.model.UnitDef
import com.example.salemanager.domain.repo.ProductRepository
import com.example.salemanager.domain.repo.PurchaseRepository
import com.example.salemanager.feature.invoice.InvoiceText
import com.example.salemanager.ui.components.ActionTone
import com.example.salemanager.ui.components.ConfirmActionDialog
import com.example.salemanager.ui.components.GlassCircleButton
import com.example.salemanager.ui.components.HitasCard
import com.example.salemanager.ui.components.HitasTintedButton
import com.example.salemanager.ui.components.StatusDot
import com.example.salemanager.ui.components.liquidGlassBackdrop
import com.example.salemanager.ui.theme.HitasColors
import com.example.salemanager.ui.theme.TabularNumberStyle
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject

data class PurchaseDetailUiState(
    val purchase: PurchaseInvoice? = null,
    val units: Map<String, List<UnitDef>> = emptyMap(),
    val loading: Boolean = true,
)

@HiltViewModel
class PurchaseDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val purchases: PurchaseRepository,
    products: ProductRepository,
) : ViewModel() {
    val purchaseId: String = savedStateHandle["purchaseId"] ?: ""
    private val _state = MutableStateFlow(PurchaseDetailUiState())
    val state: StateFlow<PurchaseDetailUiState> = _state

    init {
        viewModelScope.launch {
            val inv = purchases.getPurchase(purchaseId)
            val units = products.observeAll().first().associate { it.id to it.units }
            _state.value = PurchaseDetailUiState(inv, units, loading = false)
        }
    }

    suspend fun deletePurchase(number: String): Boolean =
        runCatching { purchases.deletePurchase(number) }.isSuccess
}

private val purchaseDetailTimeFmt = DateTimeFormatter
    .ofPattern("dd/MM/yyyy · HH:mm")
    .withZone(ZoneId.systemDefault())

@Composable
fun PurchaseDetailScreen(
    onBack: () -> Unit,
    viewModel: PurchaseDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmDelete by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .liquidGlassBackdrop()
            .navigationBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassCircleButton(onClick = onBack)
                Text(
                    text = "Chi tiết phiếu nhập",
                    style = MaterialTheme.typography.headlineMedium,
                    color = HitasColors.Ink,
                )
            }

            when {
                state.loading -> HitasCard {
                    Text(
                        text = "Đang tải phiếu nhập...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = HitasColors.InkMuted,
                    )
                }
                state.purchase == null -> HitasCard {
                    Text(
                        text = "Không tìm thấy phiếu nhập này.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = HitasColors.InkMuted,
                    )
                }
                else -> {
                    val p = state.purchase!!
                    HitasCard(
                        modifier = Modifier.weight(1f, fill = false),
                        contentPadding = PaddingValues(18.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = InvoiceText.STORE_NAME,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = HitasColors.Ink,
                                    ),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "PHIẾU NHẬP HÀNG",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = HitasColors.Accent,
                                        ),
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = HitasColors.PositiveTint,
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            StatusDot(color = HitasColors.Positive, size = 7.dp)
                                            Text(
                                                text = "Đã nhập kho",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    color = HitasColors.OnPositiveTint,
                                                    fontWeight = FontWeight.SemiBold,
                                                ),
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                }
                            }

                            Text(
                                text = p.number,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = HitasColors.Ink,
                                ),
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Thời gian",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = HitasColors.InkMuted,
                                )
                                Text(
                                    text = purchaseDetailTimeFmt.format(p.createdAt),
                                    style = TabularNumberStyle.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = HitasColors.Ink,
                                    ),
                                )
                            }

                            HorizontalDivider(color = HitasColors.Border)

                            Text(
                                text = "Chi tiết mặt hàng (${p.lines.size})",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = HitasColors.InkMuted,
                                ),
                            )

                            LazyColumn(
                                modifier = Modifier.weight(1f, fill = false),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                itemsIndexed(p.lines) { idx, line ->
                                    val qtyStr = if (line.factor > 0L && line.qtyBase % line.factor == 0L) {
                                        "${line.qtyBase / line.factor} ${line.unitName}"
                                    } else {
                                        Quantities.format(line.qtyBase, state.units[line.productId].orEmpty())
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(end = 10.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                            ) {
                                                Text(
                                                    text = line.productName,
                                                    style = MaterialTheme.typography.bodyLarge.copy(
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = HitasColors.Ink,
                                                    ),
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = "$qtyStr × ${VndFormat.format(line.unitCost)} đ",
                                                    style = TabularNumberStyle.copy(
                                                        fontSize = 13.sp,
                                                        color = HitasColors.InkMuted,
                                                    ),
                                                )
                                            }
                                            Text(
                                                text = "${VndFormat.format(line.lineTotal)} đ",
                                                style = TabularNumberStyle.copy(
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = HitasColors.Ink,
                                                ),
                                            )
                                        }
                                        if (idx < p.lines.lastIndex) {
                                            HorizontalDivider(color = HitasColors.Border)
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = HitasColors.Border)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Tổng vốn nhập",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = HitasColors.Ink,
                                    ),
                                )
                                Text(
                                    text = "${VndFormat.format(p.total)} đ",
                                    style = TabularNumberStyle.copy(
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = HitasColors.Ink,
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            state.purchase?.let { p ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HitasTintedButton(
                        text = "Xác nhận",
                        tintColor = HitasColors.Positive,
                        onClick = onBack,
                        height = 52.dp,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        HitasTintedButton(
                            text = "Chia sẻ PDF",
                            tintColor = HitasColors.Info,
                            onClick = {
                                val file = File(context.cacheDir, "${p.number}.pdf")
                                file.outputStream().use { PurchasePdfWriter().write(p, state.units, it) }
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/pdf"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(intent, "Chia sẻ phiếu nhập"))
                            },
                            height = 48.dp,
                            modifier = Modifier.weight(1f),
                        )

                        HitasTintedButton(
                            text = "Xóa",
                            tintColor = HitasColors.Danger,
                            onClick = { confirmDelete = true },
                            height = 48.dp,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        val p = state.purchase
        if (p != null) {
            ConfirmActionDialog(
                title = "Xóa phiếu nhập?",
                message = "Xóa vĩnh viễn phiếu nhập ${p.number} khỏi hệ thống? Thao tác này không thể hoàn tác.",
                confirmLabel = "Xóa phiếu",
                tone = ActionTone.DELETE,
                onConfirm = {
                    confirmDelete = false
                    scope.launch {
                        val deleted = viewModel.deletePurchase(p.number)
                        if (deleted) {
                            AppNotificationBus.post("Đã xóa phiếu nhập ${p.number}")
                            onBack()
                        } else {
                            AppNotificationBus.post("Không xóa được phiếu nhập.")
                        }
                    }
                },
                onDismiss = { confirmDelete = false },
            )
        }
    }
}
