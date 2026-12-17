package com.example.salemanager.feature.importer

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.rememberModalBottomSheetState
import com.example.salemanager.domain.VndFormat
import com.example.salemanager.domain.import.ImportRow
import com.example.salemanager.ui.components.FilterChip
import com.example.salemanager.ui.components.GlassCircleButton
import com.example.salemanager.ui.components.GlassPillButton
import com.example.salemanager.ui.components.HitasAlertBanner
import com.example.salemanager.ui.components.HitasCard
import com.example.salemanager.ui.components.HitasPrimaryButton
import com.example.salemanager.ui.components.OutlinedPillButton
import com.example.salemanager.ui.components.liquidGlassBackdrop
import com.example.salemanager.ui.theme.HitasColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PriceImportScreen(
    onOpenStockImport: () -> Unit,
    onBack: () -> Unit = {},
    viewModel: PriceImportViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedSupId by remember { mutableStateOf("") }
    var linkingRow by remember { mutableStateOf<ImportRow?>(null) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val sid = selectedSupId.ifEmpty { state.suppliers.firstOrNull()?.id.orEmpty() }
        if (uri != null && sid.isNotEmpty()) {
            context.contentResolver.openInputStream(uri)?.use { viewModel.load(sid, it) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("price_import_screen")
            .liquidGlassBackdrop()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassCircleButton(onClick = onBack)
                Text("Nạp bảng giá", style = MaterialTheme.typography.headlineMedium.copy(color = HitasColors.Ink))
            }
            GlassPillButton(
                text = "Nạp tồn kho",
                onClick = onOpenStockImport,
                textColor = HitasColors.Accent,
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.suppliers.forEach { sup ->
                    FilterChip(
                        text = sup.name,
                        selected = (selectedSupId.ifEmpty { state.selectedSupplierId }) == sup.id,
                        onClick = { selectedSupId = sup.id },
                        isGlass = true,
                    )
                }
            }

            HitasCard {
                Text(
                    text = "Quy ước cột Excel (0 = cột A)",
                    style = MaterialTheme.typography.titleSmall.copy(color = HitasColors.Ink),
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ColField("Dòng TĐ", state.mapping.headerRows, Modifier.weight(1f)) {
                        viewModel.setMapping(state.mapping.copy(headerRows = it))
                    }
                    ColField("Mã", state.mapping.codeCol, Modifier.weight(1f)) {
                        viewModel.setMapping(state.mapping.copy(codeCol = it))
                    }
                    ColField("Tên", state.mapping.nameCol ?: 1, Modifier.weight(1f)) {
                        viewModel.setMapping(state.mapping.copy(nameCol = it))
                    }
                    ColField("Giá", state.mapping.priceCol, Modifier.weight(1f)) {
                        viewModel.setMapping(state.mapping.copy(priceCol = it))
                    }
                    ColField("ĐVT", state.mapping.unitCol ?: 3, Modifier.weight(1f)) {
                        viewModel.setMapping(state.mapping.copy(unitCol = it))
                    }
                }
                OutlinedPillButton(
                    text = "Chọn file bảng giá (.xlsx)",
                    onClick = {
                        launcher.launch(arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                    },
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                )
            }

            if (state.rawRows.isNotEmpty()) {
                HitasCard {
                    Text("Xem trước ${minOf(5, state.rawRows.size)} dòng đầu:", style = MaterialTheme.typography.bodySmall)
                    state.rawRows.take(5).forEachIndexed { i, r ->
                        Text("${i + 1}: ${r.joinToString(" | ")}", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.plan.changes, key = { it.product.id }) { c ->
                    val checked = c.product.id in state.approvedIds
                    HitasCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${c.product.name} (${c.row.code})", style = MaterialTheme.typography.titleMedium)
                                Text("Giá nhập mới: ${VndFormat.format(c.newCost.amount)} đ", style = MaterialTheme.typography.bodySmall)
                                val singlePreviews = c.previews
                                    .groupBy { it.unitId }
                                    .values
                                    .map { list -> list.firstOrNull { it.tier == com.example.salemanager.domain.model.PriceTier.RETAIL } ?: list.first() }
                                singlePreviews.forEach { p ->
                                    Text(
                                        text = "Giá bán: ${p.old?.let { VndFormat.format(it) } ?: "?"} → ${p.new?.let { VndFormat.format(it) } ?: "?"} đ",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                            Switch(checked = checked, onCheckedChange = { viewModel.toggle(c.product.id, it) })
                        }
                    }
                }
                if (state.plan.unmatched.isNotEmpty()) {
                    item { Text("Chưa khớp (${state.plan.unmatched.size}):", style = MaterialTheme.typography.titleMedium) }
                    items(state.plan.unmatched, key = { it.rowNumber }) { u ->
                        HitasCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${u.code} · ${u.name}", style = MaterialTheme.typography.bodyMedium)
                                    Text("${VndFormat.format(u.price)} đ", style = MaterialTheme.typography.bodySmall)
                                }
                                TextButton(onClick = { linkingRow = u }) { Text("Nối hàng", color = HitasColors.Accent) }
                            }
                        }
                    }
                }
                if (state.skipped.isNotEmpty()) {
                    item { HitasAlertBanner(text = "${state.skipped.size} dòng bị bỏ qua do thiếu mã hoặc sai giá") }
                }
            }

            state.appliedCount?.let {
                Text("Đã cập nhật $it mặt hàng", color = HitasColors.Positive, fontWeight = FontWeight.SemiBold)
            }
            if (state.blockers.isNotEmpty()) {
                HitasAlertBanner(text = "Không thể áp dụng: ${state.blockers.size} lỗi kiểm tra dữ liệu")
            }
            state.error?.let { HitasAlertBanner(text = it) }
            HitasPrimaryButton(
                text = "Áp dụng (${state.approvedIds.size})",
                enabled = state.approvedIds.isNotEmpty() && !state.applying,
                onClick = { scope.launch { viewModel.apply() } },
                modifier = Modifier.padding(bottom = 12.dp),
            )
        }
    }

    linkingRow?.let { row ->
        val linkSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { linkingRow = null },
            sheetState = linkSheetState,
            containerColor = HitasColors.Surface,
        ) {
            Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp)) {
                Text(
                    text = "Nối '${row.code} - ${row.name}' với:",
                    style = MaterialTheme.typography.titleMedium.copy(color = HitasColors.Ink),
                )
                LazyColumn(modifier = Modifier.height(260.dp)) {
                    items(state.products, key = { it.id }) { p ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.link(row, p.id)
                                    linkingRow = null
                                }
                                .padding(vertical = 12.dp),
                        ) {
                            Text(p.name, style = MaterialTheme.typography.bodyMedium.copy(color = HitasColors.Ink))
                        }
                        HorizontalDivider(color = HitasColors.Border)
                    }
                }
            }
        }
    }
}

@Composable
private fun ColField(
    label: String,
    value: Int,
    modifier: Modifier = Modifier,
    onChange: (Int) -> Unit,
) {
    OutlinedTextField(
        value = value.toString(),
        onValueChange = { it.toIntOrNull()?.let(onChange) },
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier,
    )
}
