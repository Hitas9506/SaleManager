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
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.salemanager.core.AppNotificationBus
import com.example.salemanager.domain.model.PartyType
import com.example.salemanager.ui.components.HitasAlertBanner
import com.example.salemanager.ui.components.HitasPrimaryButton
import com.example.salemanager.ui.theme.HitasColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartyQuickAddSheet(
    viewModel: PartyQuickAddViewModel,
    onDone: (PartyQuickAddResult) -> Unit,
    onDismiss: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val scope = rememberCoroutineScope()
    var showPhone by remember { mutableStateOf(false) }

    val title = if (state.type == PartyType.CUSTOMER) "Thêm khách hàng" else "Thêm nhà cung cấp"

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = HitasColors.Ink,
            )

            OutlinedTextField(
                value = state.name,
                onValueChange = viewModel::setName,
                label = { Text("Tên *") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            if (!showPhone && state.phone.isEmpty()) {
                TextButton(onClick = { showPhone = true }) {
                    Text("+ Thêm số điện thoại", color = HitasColors.Accent)
                }
            } else {
                OutlinedTextField(
                    value = state.phone,
                    onValueChange = viewModel::setPhone,
                    label = { Text("Số điện thoại") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            state.error?.let { HitasAlertBanner(text = it) }

            HitasPrimaryButton(
                text = if (state.saving) "Đang lưu..." else "Lưu",
                enabled = !state.saving,
                onClick = {
                    scope.launch {
                        val res = viewModel.save()
                        val displayName = state.name.trim()
                        val roleLabel = if (state.type == PartyType.CUSTOMER) "khách hàng" else "nhà cung cấp"
                        when (res) {
                            is PartyQuickAddResult.Created -> {
                                AppNotificationBus.post("Đã thêm $roleLabel \"$displayName\"")
                                onDone(res)
                            }
                            is PartyQuickAddResult.Existing -> {
                                AppNotificationBus.post("Đã chọn $roleLabel hiện có \"$displayName\"")
                                onDone(res)
                            }
                            is PartyQuickAddResult.Invalid -> AppNotificationBus.post(res.reason)
                            PartyQuickAddResult.BlankName -> AppNotificationBus.post("Vui lòng nhập tên $roleLabel")
                        }
                    }
                },
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}
