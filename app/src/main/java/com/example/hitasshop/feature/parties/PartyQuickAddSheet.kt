package com.example.hitasshop.feature.parties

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
import com.example.hitasshop.domain.model.PartyType
import com.example.hitasshop.domain.model.PriceTier
import com.example.hitasshop.ui.components.FilterChip
import com.example.hitasshop.ui.components.HitasAlertBanner
import com.example.hitasshop.ui.components.HitasPrimaryButton
import com.example.hitasshop.ui.theme.HitasColors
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

            if (state.type == PartyType.CUSTOMER) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        PriceTier.RETAIL to "Lẻ",
                        PriceTier.CONTRACTOR to "Thợ",
                        PriceTier.WALK_IN to "Vãng lai",
                    ).forEach { (tier, label) ->
                        FilterChip(
                            text = label,
                            selected = state.tier == tier,
                            onClick = { viewModel.setTier(tier) },
                        )
                    }
                }
            }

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
                        if (res is PartyQuickAddResult.Created || res is PartyQuickAddResult.Existing) {
                            onDone(res)
                        }
                    }
                },
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}
