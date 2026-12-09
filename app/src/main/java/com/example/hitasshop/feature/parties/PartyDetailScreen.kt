package com.example.hitasshop.feature.parties

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.hitasshop.domain.LedgerResult
import com.example.hitasshop.domain.VndFormat
import com.example.hitasshop.domain.model.PartyType
import com.example.hitasshop.ui.components.HitasAlertBanner
import com.example.hitasshop.ui.components.HitasCard
import com.example.hitasshop.ui.components.HitasPrimaryButton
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
    val scope = rememberCoroutineScope()
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var okMsg by remember { mutableStateOf<String?>(null) }
    var errMsg by remember { mutableStateOf<String?>(null) }

    val actionLabel = if (viewModel.type == PartyType.CUSTOMER) "Thu tiền" else "Trả tiền"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(HitasColors.Background)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại")
            }
            Text("Chi tiết công nợ", style = MaterialTheme.typography.headlineMedium)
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
                    onValueChange = { amountText = it },
                    label = { Text("Số tiền (đ)") },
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
            if (viewModel.type == com.example.hitasshop.domain.model.PartyType.SUPPLIER && onOpenPriceImport != null) {
                androidx.compose.material3.OutlinedButton(
                    onClick = onOpenPriceImport,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Nhập bảng giá Excel từ nhà cung cấp này")
                }
            }
            okMsg?.let { Text(it, color = HitasColors.Positive, fontWeight = FontWeight.SemiBold) }
            errMsg?.let { HitasAlertBanner(text = it) }

            HitasPrimaryButton(
                text = actionLabel,
                onClick = {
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
            )

            Text("Lịch sử phiếu", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(history, key = { it.id }) { p ->
                    HitasCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(p.note.ifBlank { actionLabel }, style = MaterialTheme.typography.bodyMedium)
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
