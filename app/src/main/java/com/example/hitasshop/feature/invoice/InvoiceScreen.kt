package com.example.hitasshop.feature.invoice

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.example.hitasshop.domain.Quantities
import com.example.hitasshop.domain.VndFormat
import com.example.hitasshop.domain.model.SaleInvoice
import com.example.hitasshop.domain.model.UnitDef
import com.example.hitasshop.domain.repo.ProductRepository
import com.example.hitasshop.domain.repo.SaleRepository
import com.example.hitasshop.feature.common.HiddenItemsPrefs
import com.example.hitasshop.ui.components.ActionTone
import com.example.hitasshop.ui.components.ConfirmActionDialog
import com.example.hitasshop.ui.components.GlassCircleButton
import com.example.hitasshop.ui.components.HitasCard
import com.example.hitasshop.ui.components.StatusDot
import com.example.hitasshop.ui.components.liquidGlassBackdrop
import com.example.hitasshop.ui.theme.HitasColors
import com.example.hitasshop.ui.theme.TabularNumberStyle
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject

data class InvoiceUiState(
    val invoice: SaleInvoice? = null,
    val units: Map<String, List<UnitDef>> = emptyMap(),
    val lines: List<String> = emptyList(),
)

private val invoiceTimeFmt = DateTimeFormatter
    .ofPattern("dd/MM/yyyy · HH:mm")
    .withZone(ZoneId.of("Asia/Ho_Chi_Minh"))

@HiltViewModel
class InvoiceViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    sales: SaleRepository,
    products: ProductRepository,
) : ViewModel() {
    private val invoiceId = savedStateHandle.get<String>("invoiceId").orEmpty()
    private val _state = MutableStateFlow(InvoiceUiState())
    val state: StateFlow<InvoiceUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val inv = sales.getSale(invoiceId)
            val units = products.observeAll().first().associate { it.id to it.units }
            _state.value = InvoiceUiState(
                invoice = inv,
                units = units,
                lines = inv?.let { InvoiceText.lines(it, units) } ?: emptyList(),
            )
        }
    }
}

@Composable
fun InvoiceScreen(
    onBack: () -> Unit,
    onConfirmToSale: () -> Unit = onBack,
    viewModel: InvoiceViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    var confirmDelete by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .liquidGlassBackdrop()
            .statusBarsPadding()
            .navigationBarsPadding(),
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
                text = "Chi tiết hóa đơn",
                style = MaterialTheme.typography.headlineMedium,
                color = HitasColors.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            HitasCard(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(20.dp),
            ) {
                val inv = state.invoice
                if (inv == null) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Đang tải thông tin hóa đơn...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = HitasColors.InkMuted,
                        )
                    }
                } else {
                    val isPaidFull = inv.debt <= 0L
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = InvoiceText.STORE_NAME,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = HitasColors.Ink,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "HÓA ĐƠN BÁN HÀNG",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            color = HitasColors.Accent,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isPaidFull) HitasColors.PositiveTint else HitasColors.WarningTint,
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            StatusDot(
                                                color = if (isPaidFull) HitasColors.Positive else HitasColors.Warning,
                                                size = 6.dp,
                                            )
                                            Text(
                                                text = if (isPaidFull) "Đã thanh toán" else "Còn nợ",
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    color = if (isPaidFull) HitasColors.OnPositiveTint else HitasColors.OnWarningTint,
                                                    fontWeight = FontWeight.SemiBold,
                                                ),
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = inv.number,
                                    style = TabularNumberStyle.copy(
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = HitasColors.Ink,
                                    ),
                                )
                                InvoiceMetaRow(label = "Khách hàng", value = inv.customerName)
                                InvoiceMetaRow(label = "Thời gian", value = invoiceTimeFmt.format(inv.createdAt))
                                Spacer(Modifier.height(2.dp))
                                HorizontalDivider(color = HitasColors.Border)
                            }
                        }

                        item {
                            Text(
                                text = "Chi tiết mặt hàng (${inv.lines.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = HitasColors.InkMuted,
                            )
                        }

                        itemsIndexed(inv.lines) { idx, line ->
                            val qtyStr = if (line.factor > 0L && line.qtyBase % line.factor == 0L) {
                                "${line.qtyBase / line.factor} ${line.unitName}"
                            } else {
                                Quantities.format(line.qtyBase, state.units[line.productId].orEmpty())
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = line.productName,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                color = HitasColors.Ink,
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "$qtyStr × ${VndFormat.format(line.unitPrice)} đ",
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                color = HitasColors.InkMuted,
                                            ),
                                        )
                                        if (line.unitPrice != line.listPrice) {
                                            Text(
                                                text = "Giá niêm yết ${VndFormat.format(line.listPrice)} đ",
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    color = HitasColors.InkMuted,
                                                ),
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${VndFormat.format(line.lineTotal)} đ",
                                        style = TabularNumberStyle.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = HitasColors.Ink,
                                        ),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                                if (idx < inv.lines.lastIndex) {
                                    HorizontalDivider(color = HitasColors.Border.copy(alpha = 0.5f))
                                }
                            }
                        }

                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                HorizontalDivider(color = HitasColors.Border)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Tổng cộng",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = HitasColors.Ink,
                                        ),
                                    )
                                    Text(
                                        text = "${VndFormat.format(inv.total)} đ",
                                        style = TabularNumberStyle.copy(
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = HitasColors.Ink,
                                        ),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                                InvoiceMetaRow(
                                    label = "Đã thu",
                                    value = "${VndFormat.format(inv.paid)} đ",
                                    valueColor = HitasColors.Positive,
                                )
                                InvoiceMetaRow(
                                    label = "Còn nợ",
                                    value = "${VndFormat.format(inv.debt)} đ",
                                    valueColor = if (inv.debt > 0L) HitasColors.Danger else HitasColors.InkMuted,
                                )
                            }
                        }
                    }
                }
            }

            state.invoice?.let { inv ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onConfirmToSale,
                        shape = RoundedCornerShape(26.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HitasColors.Positive,
                            contentColor = Color.White,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                    ) {
                        Text(
                            text = "Xác nhận",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = {
                                val file = File(context.cacheDir, "${inv.number}.pdf")
                                file.outputStream().use { InvoicePdfWriter().write(inv, state.units, it) }
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/pdf"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(intent, "Chia sẻ hóa đơn"))
                            },
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = HitasColors.Info,
                                contentColor = Color.White,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) {
                            Text(
                                text = "Chia sẻ PDF",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }

                        Button(
                            onClick = { confirmDelete = true },
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = HitasColors.Danger,
                                contentColor = Color.White,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) {
                            Text(
                                text = "Xóa",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }
    }

    val invToDelete = state.invoice
    if (confirmDelete && invToDelete != null) {
        ConfirmActionDialog(
            title = "Xóa hóa đơn?",
            message = "Xóa hóa đơn ${invToDelete.number} (${VndFormat.format(invToDelete.total)} đ) khỏi danh sách?",
            confirmLabel = "Xóa hóa đơn",
            tone = ActionTone.DELETE,
            onConfirm = {
                confirmDelete = false
                HiddenItemsPrefs.hide(context, HiddenItemsPrefs.KEY_INVOICES, invToDelete.number)
                onBack()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun InvoiceMetaRow(
    label: String,
    value: String,
    valueColor: Color = HitasColors.Ink,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = HitasColors.InkMuted,
        )
        Text(
            text = value,
            style = TabularNumberStyle.copy(
                fontWeight = FontWeight.SemiBold,
                color = valueColor,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
