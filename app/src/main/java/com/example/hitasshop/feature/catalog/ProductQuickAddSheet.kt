package com.example.hitasshop.feature.catalog

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.hitasshop.domain.catalog.DefaultCategories
import com.example.hitasshop.domain.catalog.UnitTemplate
import com.example.hitasshop.domain.model.PriceTier
import com.example.hitasshop.ui.components.CategorySelector
import com.example.hitasshop.ui.components.FilterChip
import com.example.hitasshop.ui.components.HitasAlertBanner
import com.example.hitasshop.ui.components.HitasPrimaryButton
import com.example.hitasshop.ui.components.VndVisualTransformation
import com.example.hitasshop.ui.theme.HitasColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductQuickAddSheet(
    onSaved: (String) -> Unit,
    onDismiss: () -> Unit,
    onOpenFullEditor: () -> Unit = {},
    viewModel: ProductEditViewModel = hiltViewModel(),
) {
    LaunchedEffect(Unit) {
        if (viewModel.state.value.selectedTemplate == null && viewModel.state.value.units.isEmpty()) {
            viewModel.applyTemplate(UnitTemplate.PIECE)
        }
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = HitasColors.Surface,
    ) {
        ProductQuickAddForm(
            viewModel = viewModel,
            onSaved = onSaved,
            onCancel = onDismiss,
            onOpenFullEditor = onOpenFullEditor,
        )
    }
}

@Composable
fun ProductQuickAddForm(
    viewModel: ProductEditViewModel,
    onSaved: (String) -> Unit,
    onCancel: () -> Unit,
    onOpenFullEditor: (() -> Unit)? = null,
) {
    val state by viewModel.state.collectAsState()
    val scope = rememberCoroutineScope()
    var showTierAdjust by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (state.selectedTemplate == null && state.units.isEmpty()) {
            viewModel.applyTemplate(UnitTemplate.PIECE)
        }
        if (state.category.isBlank()) {
            viewModel.setCategory(DefaultCategories.DEFAULT)
        }
    }

    val priceUnitName = state.units.find { it.id == state.priceUnitId }?.name
        ?: state.selectedTemplate?.units?.find { it.id == state.selectedTemplate?.priceUnitId }?.name
        ?: "cái"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Thêm hàng nhanh", style = MaterialTheme.typography.headlineSmall)
            TextButton(onClick = onCancel) { Text("Đóng", color = HitasColors.InkMuted) }
        }

        OutlinedTextField(
            value = state.name,
            onValueChange = viewModel::setName,
            label = { Text("Tên hàng") },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("quick_add_name"),
        )

        CategorySelector(
            selected = state.category.ifBlank { DefaultCategories.DEFAULT },
            onSelect = viewModel::setCategory,
            label = "Danh mục",
        )

        Text("Mẫu đơn vị", style = MaterialTheme.typography.labelLarge, color = HitasColors.Ink)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            UnitTemplate.entries.forEach { tpl ->
                FilterChip(
                    text = tpl.label,
                    selected = state.selectedTemplate == tpl,
                    onClick = { viewModel.applyTemplate(tpl) },
                    isGlass = true,
                )
            }
        }

        OutlinedTextField(
            value = state.retailPriceText,
            onValueChange = { viewModel.setRetailPrice(it.filter(Char::isDigit)) },
            label = { Text("Giá lẻ / $priceUnitName (đ)") },
            isError = state.priceError != null,
            supportingText = state.priceError?.let { msg -> { Text(msg, color = HitasColors.Danger) } },
            visualTransformation = VndVisualTransformation,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("quick_add_price"),
        )

        Text(
            text = if (showTierAdjust) "▾ Giá thợ, giá vãng lai" else "▸ Giá thợ, giá vãng lai (mặc định bằng giá lẻ)",
            style = MaterialTheme.typography.bodySmall.copy(
                color = HitasColors.Accent,
                fontWeight = FontWeight.SemiBold,
            ),
            modifier = Modifier
                .clickable { showTierAdjust = !showTierAdjust }
                .padding(vertical = 4.dp),
        )

        if (showTierAdjust) {
            TierPercentPicker("Giá thợ", state.tierPercents[PriceTier.CONTRACTOR] ?: 0) {
                viewModel.setTierPercent(PriceTier.CONTRACTOR, it)
            }
            TierPercentPicker("Giá vãng lai", state.tierPercents[PriceTier.WALK_IN] ?: 0) {
                viewModel.setTierPercent(PriceTier.WALK_IN, it)
            }
        }

        onOpenFullEditor?.let { openFull ->
            Text(
                text = "▸ Chi tiết khác (danh mục, đơn vị tùy chọn, giá % lời)",
                style = MaterialTheme.typography.bodySmall,
                color = HitasColors.InkMuted,
                modifier = Modifier
                    .clickable(onClick = openFull)
                    .padding(vertical = 4.dp),
            )
        }

        state.error?.let { HitasAlertBanner(text = it) }

        HitasPrimaryButton(
            text = "Lưu",
            onClick = {
                scope.launch {
                    val res = viewModel.save()
                    if (res is SaveResult.Saved) onSaved(res.id)
                }
            },
            modifier = Modifier.testTag("quick_add_save"),
        )
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun TierPercentPicker(
    title: String,
    selectedBp: Int,
    onSelect: (Int) -> Unit,
) {
    val options = listOf(-1000 to "-10%", -500 to "-5%", 0 to "0%", 500 to "+5%", 1000 to "+10%")
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.bodySmall, color = HitasColors.InkMuted)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            options.forEach { (bp, label) ->
                FilterChip(
                    text = label,
                    selected = selectedBp == bp,
                    onClick = { onSelect(bp) },
                    isGlass = false,
                )
            }
        }
    }
}
