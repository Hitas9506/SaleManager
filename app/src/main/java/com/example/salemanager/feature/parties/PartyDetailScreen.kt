package com.example.salemanager.feature.parties

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.salemanager.core.AppNotificationBus
import com.example.salemanager.domain.LedgerResult
import com.example.salemanager.domain.VndFormat
import com.example.salemanager.domain.model.PartyType
import com.example.salemanager.domain.model.Payment
import com.example.salemanager.feature.common.HiddenItemsPrefs
import com.example.salemanager.feature.settings.BankSettingsPrefs
import com.example.salemanager.ui.components.ActionTone
import com.example.salemanager.ui.components.ConfirmActionDialog
import com.example.salemanager.ui.components.GlassCircleButton
import com.example.salemanager.ui.components.HitasAlertBanner
import com.example.salemanager.ui.components.HitasCard
import com.example.salemanager.ui.components.HitasPrimaryButton
import com.example.salemanager.ui.components.HitasSnackbarHost
import com.example.salemanager.ui.components.VndVisualTransformation
import com.example.salemanager.ui.components.liquidGlassBackdrop
import com.example.salemanager.ui.components.showUndoSnackbar
import com.example.salemanager.ui.theme.HitasColors
import com.example.salemanager.ui.theme.TabularNumberStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.File
import java.math.BigDecimal
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val debtTimeFmt = DateTimeFormatter
    .ofPattern("dd/MM/yyyy · HH:mm")
    .withZone(ZoneId.of("Asia/Ho_Chi_Minh"))

@Composable
fun PartyDetailScreen(
    onBack: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onOpenPriceImport: (() -> Unit)? = null,
    viewModel: PartyDetailViewModel = hiltViewModel(),
) {
    val customer by viewModel.customer.collectAsState()
    val debtInvoices by viewModel.debtInvoices.collectAsState()
    val history by viewModel.history.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var okMsg by remember { mutableStateOf<String?>(null) }
    var errMsg by remember { mutableStateOf<String?>(null) }
    var confirmPay by remember { mutableStateOf(false) }
    var selectedNumbers by remember { mutableStateOf<Set<String>>(emptySet()) }
    var hiddenPayments by remember {
        mutableStateOf(HiddenItemsPrefs.load(context, HiddenItemsPrefs.KEY_PAYMENTS))
    }
    var confirmDeletePayment by remember { mutableStateOf<Payment?>(null) }
    val visibleHistory = remember(history, hiddenPayments) {
        history.filter { it.id !in hiddenPayments }
    }

    val activeInvoiceNumbers = remember(debtInvoices) { debtInvoices.map { it.invoice.number }.toSet() }
    val effectiveSelected = remember(selectedNumbers, activeInvoiceNumbers) {
        selectedNumbers.intersect(activeInvoiceNumbers)
    }
    val selectedInvoiceItems = remember(debtInvoices, effectiveSelected) {
        debtInvoices.filter { it.invoice.number in effectiveSelected }
    }
    val selectedDebtSum = remember(selectedInvoiceItems) {
        selectedInvoiceItems.sumOf { it.remainingDebt }
    }
    val totalCustomerBalance = customer?.balance ?: debtInvoices.sumOf { it.remainingDebt }
    val customerDisplayName = customer?.name ?: "Khách hàng"

    Box(
        modifier = Modifier
            .fillMaxSize()
            .liquidGlassBackdrop()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassCircleButton(onClick = onBack)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = customerDisplayName,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            color = HitasColors.Ink,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Tổng nợ: ${VndFormat.format(totalCustomerBalance)} đ",
                        style = TabularNumberStyle.copy(
                            fontSize = 13.sp,
                            color = if (totalCustomerBalance > 0L) HitasColors.Danger else HitasColors.Positive,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (viewModel.type == PartyType.CUSTOMER && debtInvoices.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Hóa đơn đang nợ (${debtInvoices.size})",
                                style = MaterialTheme.typography.titleMedium.copy(color = HitasColors.Ink),
                            )
                            val allSelected = effectiveSelected.size == debtInvoices.size
                            TextButton(
                                onClick = {
                                    if (allSelected) {
                                        selectedNumbers = emptySet()
                                    } else {
                                        selectedNumbers = activeInvoiceNumbers
                                        val allSum = debtInvoices.sumOf { it.remainingDebt }
                                        if (allSum > 0L) amountText = allSum.toString()
                                    }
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
                    }

                    items(debtInvoices, key = { it.invoice.number }) { item ->
                        val inv = item.invoice
                        val isSelected = inv.number in effectiveSelected
                        HitasCard(
                            selected = isSelected,
                            onClick = {
                                val next = if (isSelected) effectiveSelected - inv.number else effectiveSelected + inv.number
                                selectedNumbers = next
                                val nextSum = debtInvoices.filter { it.invoice.number in next }.sumOf { it.remainingDebt }
                                amountText = if (nextSum > 0L) nextSum.toString() else ""
                            },
                            contentPadding = PaddingValues(14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) HitasColors.Accent else Color.Transparent)
                                            .border(
                                                width = 1.5.dp,
                                                color = if (isSelected) HitasColors.Accent else HitasColors.Border,
                                                shape = CircleShape,
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Đã chọn",
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    }
                                    Column {
                                        Text(
                                            text = inv.number,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                color = HitasColors.Ink,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                        )
                                        Text(
                                            text = debtTimeFmt.format(inv.createdAt),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = HitasColors.InkMuted,
                                        )
                                    }
                                }
                                Text(
                                    text = "Nợ ${VndFormat.format(item.remainingDebt)} đ",
                                    style = TabularNumberStyle.copy(
                                        color = HitasColors.Danger,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            HorizontalDivider(color = HitasColors.Border.copy(alpha = 0.6f))
                            Spacer(Modifier.height(6.dp))
                            inv.lines.forEach { l ->
                                val qtyStr = if (l.factor > 0L && l.qtyBase % l.factor == 0L) {
                                    "${l.qtyBase / l.factor} ${l.unitName}"
                                } else {
                                    BigDecimal.valueOf(l.qtyBase)
                                        .divide(BigDecimal.valueOf(l.factor.coerceAtLeast(1L)), 2, java.math.RoundingMode.HALF_UP)
                                        .stripTrailingZeros()
                                        .toPlainString()
                                        .replace('.', ',') + " ${l.unitName}"
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "${l.productName} ($qtyStr)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = HitasColors.Ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    )
                                    Text(
                                        text = "${VndFormat.format(l.lineTotal)} đ",
                                        style = TabularNumberStyle.copy(color = HitasColors.InkMuted),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                            val paidOnOrder = (inv.total - item.remainingDebt).coerceAtLeast(0L)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Tổng đơn: ${VndFormat.format(inv.total)} đ · Đã trả: ${VndFormat.format(paidOnOrder)} đ",
                                style = MaterialTheme.typography.bodySmall,
                                color = HitasColors.InkMuted,
                            )
                        }
                    }

                    if (selectedInvoiceItems.isNotEmpty()) {
                        item {
                            HitasCard(contentPadding = PaddingValues(16.dp)) {
                                Text(
                                    text = "Gộp ${selectedInvoiceItems.size} hóa đơn đã chọn",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = HitasColors.Ink,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                                Spacer(Modifier.height(6.dp))
                                selectedInvoiceItems.sortedBy { it.invoice.createdAt }.forEach { item ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "${debtTimeFmt.format(item.invoice.createdAt)} · ${item.invoice.number}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = HitasColors.InkMuted,
                                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                                        )
                                        Text(
                                            text = "${VndFormat.format(item.remainingDebt)} đ",
                                            style = TabularNumberStyle.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                color = HitasColors.Ink,
                                            ),
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                HorizontalDivider(color = HitasColors.Border)
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Tổng cộng đã chọn",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = HitasColors.Ink,
                                    )
                                    Text(
                                        text = "${VndFormat.format(selectedDebtSum)} đ",
                                        style = TabularNumberStyle.copy(
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = HitasColors.Danger,
                                        ),
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                com.example.salemanager.ui.components.HitasTintedButton(
                                    text = "Chia sẻ hóa đơn nợ (PDF)",
                                    tintColor = HitasColors.Info,
                                    onClick = {
                                        val bank = BankSettingsPrefs.load(context)
                                        val file = File(context.cacheDir, "thanh_toan_${viewModel.partyId.take(8)}.pdf")
                                        file.outputStream().use {
                                            DebtStatementPdfWriter().write(
                                                customerName = customerDisplayName,
                                                items = selectedInvoiceItems,
                                                out = it,
                                                bank = bank,
                                            )
                                        }
                                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/pdf"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(intent, "Chia sẻ hóa đơn thanh toán"))
                                    },
                                    height = 46.dp,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }

                item {
                    HitasCard {
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { amountText = it.filter(Char::isDigit) },
                            label = { Text("Số tiền thu (đ)") },
                            visualTransformation = VndVisualTransformation,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = note,
                            onValueChange = { note = it },
                            label = { Text("Ghi chú") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        )
                    }
                }

                okMsg?.let { msg ->
                    item { Text(msg, color = HitasColors.Positive, fontWeight = FontWeight.SemiBold) }
                }
                errMsg?.let { err ->
                    item { HitasAlertBanner(text = err) }
                }

                item {
                    val payLabel = if (selectedInvoiceItems.isNotEmpty()) {
                        "Thu tiền (${selectedInvoiceItems.size} hóa đơn)"
                    } else {
                        "Thu tiền"
                    }
                    HitasPrimaryButton(
                        text = payLabel,
                        enabled = (amountText.toLongOrNull() ?: 0L) > 0L,
                        onClick = { confirmPay = true },
                    )
                }

                item {
                    Text(
                        text = "Lịch sử thu tiền",
                        style = MaterialTheme.typography.titleMedium.copy(color = HitasColors.Ink),
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }

                items(visibleHistory, key = { it.id }) { p ->
                    HitasCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = p.note.ifBlank { "Thu tiền" },
                                style = MaterialTheme.typography.bodyMedium.copy(color = HitasColors.Ink),
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                            )
                            Text(
                                text = "${VndFormat.format(p.amount)} đ",
                                style = TabularNumberStyle.copy(color = HitasColors.Positive, fontWeight = FontWeight.Bold),
                            )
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

    if (confirmPay) {
        val amt = amountText.toLongOrNull() ?: 0L
        ConfirmActionDialog(
            title = "Xác nhận thu tiền",
            message = if (selectedInvoiceItems.isNotEmpty()) {
                "Xác nhận thu ${VndFormat.format(amt)} đ cho ${selectedInvoiceItems.size} hóa đơn đã chọn?"
            } else {
                "Xác nhận thu ${VndFormat.format(amt)} đ?"
            },
            confirmLabel = "Xác nhận",
            tone = ActionTone.PAYMENT,
            onConfirm = {
                confirmPay = false
                scope.launch {
                    try {
                        val res = if (selectedInvoiceItems.isNotEmpty()) {
                            viewModel.paySelectedInvoices(selectedInvoiceItems, amountText, note)
                        } else {
                            viewModel.pay(amountText, note)
                        }
                        when (res) {
                            is LedgerResult.Ok -> {
                                amountText = ""
                                note = ""
                                selectedNumbers = emptySet()
                                errMsg = null
                                val msg = "Đã thu nợ. Còn nợ: ${VndFormat.format(res.newBalance)} đ"
                                okMsg = msg
                                AppNotificationBus.post(msg)
                            }
                            LedgerResult.NonPositive -> {
                                okMsg = null
                                errMsg = "Số tiền phải lớn hơn 0"
                            }
                            LedgerResult.ExceedsBalance -> {
                                okMsg = null
                                errMsg = "Số tiền vượt quá công nợ hiện tại"
                            }
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (t: Throwable) {
                        okMsg = null
                        errMsg = t.message ?: "Không thể lưu phiếu"
                    }
                }
            },
            onDismiss = { confirmPay = false },
        )
    }

    confirmDeletePayment?.let { target ->
        ConfirmActionDialog(
            title = "Xóa phiếu thanh toán?",
            message = "Xóa phiếu ${VndFormat.format(target.amount)} đ khỏi lịch sử hiển thị? Bạn có 5 giây để hoàn tác.",
            confirmLabel = "Xóa phiếu",
            tone = ActionTone.DELETE,
            onConfirm = {
                confirmDeletePayment = null
                hiddenPayments = HiddenItemsPrefs.hide(context, HiddenItemsPrefs.KEY_PAYMENTS, target.id)
                scope.launch {
                    showUndoSnackbar(
                        snackbarHostState = snackbarHostState,
                        message = "Đã xóa phiếu ${VndFormat.format(target.amount)} đ",
                        onUndo = {
                            hiddenPayments = HiddenItemsPrefs.unhide(context, HiddenItemsPrefs.KEY_PAYMENTS, target.id)
                        },
                    )
                }
            },
            onDismiss = { confirmDeletePayment = null },
        )
    }
}
