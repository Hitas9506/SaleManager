package com.example.hitasshop.feature.parties

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.hitasshop.domain.LedgerResult
import com.example.hitasshop.domain.VndFormat
import com.example.hitasshop.domain.model.PartyType
import com.example.hitasshop.domain.model.Payment
import com.example.hitasshop.feature.common.HiddenItemsPrefs
import com.example.hitasshop.ui.components.ActionTone
import com.example.hitasshop.ui.components.ConfirmActionDialog
import com.example.hitasshop.ui.components.GlassCircleButton
import com.example.hitasshop.ui.components.HitasAlertBanner
import com.example.hitasshop.ui.components.HitasCard
import com.example.hitasshop.ui.components.HitasPrimaryButton
import com.example.hitasshop.ui.components.HitasSnackbarHost
import com.example.hitasshop.ui.components.OutlinedPillButton
import com.example.hitasshop.ui.components.SwipeDeleteRow
import com.example.hitasshop.ui.components.VndVisualTransformation
import com.example.hitasshop.ui.components.liquidGlassBackdrop
import com.example.hitasshop.ui.components.showUndoSnackbar
import com.example.hitasshop.ui.theme.HitasColors
import com.example.hitasshop.ui.theme.TabularNumberStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun PartyDetailScreen(
    onBack: () -> Unit,
    onOpenPriceImport: (() -> Unit)? = null,
    viewModel: PartyDetailViewModel = hiltViewModel(),
) {
    val history by viewModel.history.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var okMsg by remember { mutableStateOf<String?>(null) }
    var errMsg by remember { mutableStateOf<String?>(null) }
    var confirmPay by remember { mutableStateOf(false) }
    var hiddenPayments by remember {
        mutableStateOf(HiddenItemsPrefs.load(context, HiddenItemsPrefs.KEY_PAYMENTS))
    }
    var confirmDeletePayment by remember { mutableStateOf<Payment?>(null) }
    val visibleHistory = remember(history, hiddenPayments) {
        history.filter { it.id !in hiddenPayments }
    }

    val actionLabel = if (viewModel.type == PartyType.CUSTOMER) "Thu tiền" else "Trả tiền"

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
            Text("Chi tiết công nợ", style = MaterialTheme.typography.headlineMedium.copy(color = HitasColors.Ink))
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HitasCard {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit) },
                    label = { Text("Số tiền (đ)") },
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
            if (viewModel.type == PartyType.SUPPLIER && onOpenPriceImport != null) {
                OutlinedPillButton(
                    text = "Nhập bảng giá Excel từ nhà cung cấp này",
                    onClick = onOpenPriceImport,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            okMsg?.let { Text(it, color = HitasColors.Positive, fontWeight = FontWeight.SemiBold) }
            errMsg?.let { HitasAlertBanner(text = it) }

            HitasPrimaryButton(
                text = actionLabel,
                enabled = (amountText.toLongOrNull() ?: 0L) > 0L,
                onClick = { confirmPay = true },
            )

            Text(
                text = "Lịch sử phiếu (gạt trái để xóa)",
                style = MaterialTheme.typography.titleMedium.copy(color = HitasColors.Ink),
                modifier = Modifier.padding(top = 4.dp),
            )
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(visibleHistory, key = { it.id }) { p ->
                    SwipeDeleteRow(
                        onRequestDelete = { confirmDeletePayment = p },
                    ) {
                        HitasCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = p.note.ifBlank { actionLabel },
                                    style = MaterialTheme.typography.bodyMedium.copy(color = HitasColors.Ink),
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
        }
    }

    HitasSnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(16.dp),
    )
    }

    if (confirmPay) {
        val amt = amountText.toLongOrNull() ?: 0L
        ConfirmActionDialog(
            title = "Xác nhận $actionLabel",
            message = "Xác nhận $actionLabel ${VndFormat.format(amt)} đ?",
            confirmLabel = "Xác nhận",
            tone = ActionTone.PAYMENT,
            onConfirm = {
                confirmPay = false
                scope.launch {
                    try {
                        when (val res = viewModel.pay(amountText, note)) {
                            is LedgerResult.Ok -> {
                                amountText = ""
                                note = ""
                                errMsg = null
                                okMsg = "Đã ghi nhận. Còn nợ: ${VndFormat.format(res.newBalance)} đ"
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
