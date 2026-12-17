package com.example.salemanager.feature.parties

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.salemanager.domain.PayPresets
import com.example.salemanager.domain.VndFormat
import com.example.salemanager.domain.import.MoneyParser
import com.example.salemanager.domain.model.PartyType
import com.example.salemanager.ui.components.ActionTone
import com.example.salemanager.ui.components.ConfirmActionDialog
import com.example.salemanager.ui.components.FilterChip
import com.example.salemanager.ui.components.HitasAlertBanner
import com.example.salemanager.ui.components.HitasPrimaryButton
import com.example.salemanager.ui.components.VndVisualTransformation
import com.example.salemanager.ui.theme.HitasColors
import com.example.salemanager.ui.theme.TabularNumberStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaySheet(
    state: QuickPayState,
    onSelectPreset: (Long) -> Unit,
    onAmountChange: (String) -> Unit,
    onNoteChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val party = state.party ?: return
    val presets = PayPresets.options(party.balance)
    val parsedAmount = MoneyParser.parse(state.amountText) ?: 0L
    val verb = if (party.type == PartyType.CUSTOMER) "Thu" else "Trả"
    val buttonLabel = if (parsedAmount > 0L) {
        "$verb ${VndFormat.format(parsedAmount)} đ"
    } else {
        "$verb tiền"
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var confirmPay by remember { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = HitasColors.Surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = party.name,
                style = MaterialTheme.typography.titleLarge,
                color = HitasColors.Ink,
            )
            Text(
                text = "Còn nợ: ${VndFormat.format(party.balance)} đ",
                style = TabularNumberStyle.copy(fontWeight = FontWeight.SemiBold),
                color = HitasColors.Accent,
            )

            if (presets.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    presets.forEachIndexed { idx, amount ->
                        val prefix = if (idx == 0) "Hết nợ" else "Một nửa"
                        FilterChip(
                            text = "$prefix (${VndFormat.format(amount)} đ)",
                            selected = parsedAmount == amount,
                            onClick = { onSelectPreset(amount) },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = state.amountText,
                onValueChange = { onAmountChange(it.filter(Char::isDigit)) },
                label = { Text("Số tiền (đ)") },
                visualTransformation = VndVisualTransformation,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = state.note,
                onValueChange = onNoteChange,
                label = { Text("Ghi chú (tùy chọn)") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            state.error?.let { HitasAlertBanner(text = it) }

            HitasPrimaryButton(
                text = if (state.saving) "Đang lưu..." else buttonLabel,
                enabled = !state.saving && parsedAmount > 0L,
                onClick = { confirmPay = true },
            )
            Spacer(Modifier.height(8.dp))
        }
    }

    if (confirmPay) {
        ConfirmActionDialog(
            title = "Xác nhận $verb tiền",
            message = "Xác nhận $verb ${VndFormat.format(parsedAmount)} đ cho ${party.name}?",
            confirmLabel = "Xác nhận $verb",
            tone = ActionTone.PAYMENT,
            onConfirm = {
                confirmPay = false
                onSubmit()
            },
            onDismiss = { confirmPay = false },
        )
    }
}
