package com.example.hitasshop.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import com.example.hitasshop.domain.QrCodeEncoder
import com.example.hitasshop.domain.VietQr
import com.example.hitasshop.ui.components.GlassCircleButton
import com.example.hitasshop.ui.components.GlassSurface
import com.example.hitasshop.ui.components.HitasCard
import com.example.hitasshop.ui.components.HitasPrimaryButton
import com.example.hitasshop.ui.components.HitasSnackbarHost
import com.example.hitasshop.ui.components.QrCodeView
import com.example.hitasshop.ui.components.liquidGlassBackdrop
import com.example.hitasshop.ui.theme.HitasColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val existing = remember { BankSettingsPrefs.load(context) }

    var selectedBank by remember {
        mutableStateOf(
            VietnameseBanks.ALL.find { it.bin == existing?.bankBin }
                ?: VietnameseBanks.ALL.first()
        )
    }
    var accountNumber by remember { mutableStateOf(existing?.accountNumber.orEmpty()) }
    var accountName by remember { mutableStateOf(existing?.accountName.orEmpty()) }
    var showBankSheet by remember { mutableStateOf(false) }

    val previewInfo = BankAccountInfo(
        bankShortName = selectedBank.shortName,
        bankBin = selectedBank.bin,
        accountNumber = accountNumber.trim(),
        accountName = accountName.trim().uppercase(),
    )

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
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GlassCircleButton(onClick = onBack)
            Text(
                text = "Cài đặt chuyển khoản",
                style = MaterialTheme.typography.headlineMedium.copy(color = HitasColors.Ink),
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HitasCard {
                Text(
                    text = "Tài khoản nhận tiền VietQR",
                    style = MaterialTheme.typography.titleMedium.copy(color = HitasColors.Ink),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Thông tin này được dùng để tạo mã QR chuyển khoản tự động điền số tiền khi thanh toán hóa đơn.",
                    style = MaterialTheme.typography.bodySmall.copy(color = HitasColors.InkMuted),
                )
                Spacer(Modifier.height(12.dp))

                Text(
                    text = "Ngân hàng",
                    style = MaterialTheme.typography.labelLarge.copy(color = HitasColors.Ink),
                )
                Spacer(Modifier.height(6.dp))
                GlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showBankSheet = true },
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedBank.shortName,
                                style = MaterialTheme.typography.titleMedium.copy(color = HitasColors.Ink),
                            )
                            Text(
                                text = "BIN ${selectedBank.bin}",
                                style = MaterialTheme.typography.bodySmall.copy(color = HitasColors.InkMuted),
                            )
                        }
                        Text(
                            text = "Đổi",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = HitasColors.Accent,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = accountNumber,
                    onValueChange = { accountNumber = it.filter { ch -> ch.isLetterOrDigit() } },
                    label = { Text("Số tài khoản") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = accountName,
                    onValueChange = { accountName = it },
                    label = { Text("Tên chủ tài khoản (không dấu)") },
                    placeholder = { Text("VD: NGUYEN VAN A") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (previewInfo.isConfigured) {
                val matrix = remember(previewInfo) {
                    val payload = VietQr.buildPayload(
                        bankBin = previewInfo.bankBin,
                        accountNumber = previewInfo.accountNumber,
                        amount = 0L,
                        note = "HitasShop",
                    )
                    QrCodeEncoder.encode(payload)
                }
                HitasCard {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Xem trước mã QR",
                            style = MaterialTheme.typography.titleMedium.copy(color = HitasColors.Ink),
                        )
                        QrCodeView(matrix = matrix, size = 190.dp)
                        Text(
                            text = "${previewInfo.bankShortName} · ${previewInfo.accountNumber}",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = HitasColors.Ink,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                        if (previewInfo.accountName.isNotBlank()) {
                            Text(
                                text = previewInfo.accountName,
                                style = MaterialTheme.typography.bodySmall.copy(color = HitasColors.Ink),
                            )
                        }
                    }
                }
            }

            HitasPrimaryButton(
                text = "Lưu cài đặt ngân hàng",
                enabled = previewInfo.isConfigured,
                onClick = {
                    BankSettingsPrefs.save(context, previewInfo)
                    scope.launch {
                        snackbarHostState.showSnackbar("Đã lưu thông tin tài khoản chuyển khoản")
                    }
                },
            )
            Spacer(Modifier.height(12.dp))
        }

        HitasSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.padding(16.dp),
        )
    }

    if (showBankSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showBankSheet = false },
            sheetState = sheetState,
            containerColor = HitasColors.Surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Chọn ngân hàng",
                    style = MaterialTheme.typography.headlineSmall.copy(color = HitasColors.Ink),
                )
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                    items(VietnameseBanks.ALL, key = { it.bin }) { bank ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedBank = bank
                                    showBankSheet = false
                                }
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bank.shortName,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = if (bank.bin == selectedBank.bin) HitasColors.Accent else HitasColors.Ink,
                                    ),
                                )
                                Text(
                                    text = bank.fullName,
                                    style = MaterialTheme.typography.bodySmall.copy(color = HitasColors.InkMuted),
                                )
                            }
                            Text(
                                text = bank.bin,
                                style = MaterialTheme.typography.bodySmall.copy(color = HitasColors.InkMuted),
                            )
                        }
                        HorizontalDivider(color = HitasColors.Border, thickness = 0.5.dp)
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}
