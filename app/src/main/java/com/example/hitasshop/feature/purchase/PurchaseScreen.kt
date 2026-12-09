package com.example.hitasshop.feature.purchase

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.hitasshop.domain.Quantities
import com.example.hitasshop.domain.VndFormat
import com.example.hitasshop.feature.sale.CartBar
import com.example.hitasshop.feature.sale.CatalogRow
import com.example.hitasshop.ui.components.FilterChip
import com.example.hitasshop.ui.components.HitasAlertBanner
import com.example.hitasshop.ui.components.HitasCard
import com.example.hitasshop.ui.components.HitasPrimaryButton
import com.example.hitasshop.ui.components.SearchField
import com.example.hitasshop.ui.theme.HitasColors
import com.example.hitasshop.ui.theme.TabularNumberStyle
import kotlinx.coroutines.launch
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseScreen(
    onAddSupplier: () -> Unit,
    onSaved: (String) -> Unit,
    onBack: () -> Unit = {},
    viewModel: PurchaseViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val scope = rememberCoroutineScope()
    var showSupplierSheet by remember { mutableStateOf(false) }
    var showCartSheet by remember { mutableStateOf(false) }
    val selectedSup = state.suppliers.find { it.id == state.selectedSupplierId }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(HitasColors.Background)
            .navigationBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại")
                    }
                    Text("Nhập hàng", style = MaterialTheme.typography.headlineMedium, color = HitasColors.Ink)
                }
                OutlinedButton(onClick = { showSupplierSheet = true }) {
                    Text(
                        text = selectedSup?.name ?: "Chọn nhà cung cấp",
                        color = if (selectedSup == null) HitasColors.Accent else HitasColors.Ink,
                    )
                }
            }

            SearchField(
                value = state.query,
                onValueChange = viewModel::setQuery,
                placeholder = "Tìm hàng nhập...",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            )

            if (state.categories.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        text = "Tất cả",
                        selected = state.category == null,
                        onClick = { viewModel.setCategory(null) },
                    )
                    state.categories.forEach { cat ->
                        FilterChip(
                            text = cat,
                            selected = state.category == cat,
                            onClick = { viewModel.setCategory(if (state.category == cat) null else cat) },
                        )
                    }
                }
            } else {
                Spacer(Modifier.height(8.dp))
            }

            state.error?.let { err ->
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    HitasAlertBanner(text = err)
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(state.catalog, key = { it.product.id }) { item ->
                    CatalogRow(
                        item = item,
                        onTap = { viewModel.tap(item.product.id) },
                        onStep = { delta ->
                            item.cartLineIndex?.let { idx -> viewModel.step(idx, delta) }
                        },
                        onQtyText = { txt ->
                            val idx = item.cartLineIndex ?: return@CatalogRow
                            val line = state.lines.getOrNull(idx) ?: return@CatalogRow
                            val parsedBase = Quantities.parse(txt, line.factor) ?: return@CatalogRow
                            val currentUnits = (line.qtyBase / line.factor.coerceAtLeast(1L)).toInt()
                            val nextUnits = (parsedBase / line.factor.coerceAtLeast(1L)).toInt()
                            viewModel.step(idx, nextUnits - currentUnits)
                        },
                        onUnit = { /* Nhập hàng luôn dùng đơn vị nhập */ },
                    )
                }
            }
        }

        CartBar(
            lineCount = state.lineCount,
            totalText = "${VndFormat.format(state.total)} đ",
            onOpen = { showCartSheet = true },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        )
    }

    if (showSupplierSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSupplierSheet = false },
            containerColor = HitasColors.Surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Chọn nhà cung cấp", style = MaterialTheme.typography.headlineSmall, color = HitasColors.Ink)
                SearchField(
                    value = state.supplierQuery,
                    onValueChange = viewModel::setSupplierQuery,
                    placeholder = "Tìm hoặc nhập tên nhà cung cấp mới...",
                    modifier = Modifier.fillMaxWidth(),
                )
                if (state.canQuickAddSupplier) {
                    TextButton(
                        onClick = {
                            scope.launch {
                                viewModel.quickAddSupplier(state.supplierQuery)
                                showSupplierSheet = false
                            }
                        },
                    ) {
                        Text("+ Thêm \"${state.supplierQuery.trim()}\"", color = HitasColors.Accent)
                    }
                }
                LazyColumn(modifier = Modifier.height(260.dp)) {
                    items(state.supplierMatches, key = { it.id }) { sup ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.selectSupplier(sup.id)
                                    showSupplierSheet = false
                                }
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(sup.name, style = MaterialTheme.typography.titleMedium, color = HitasColors.Ink)
                            if (sup.phone.isNotBlank()) {
                                Text(sup.phone, style = MaterialTheme.typography.bodySmall, color = HitasColors.InkMuted)
                            }
                        }
                        HorizontalDivider(color = HitasColors.Border)
                    }
                }
            }
        }
    }

    if (showCartSheet) {
        ModalBottomSheet(
            onDismissRequest = { showCartSheet = false },
            containerColor = HitasColors.Surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Phiếu nhập hàng", style = MaterialTheme.typography.headlineSmall, color = HitasColors.Ink)
                    TextButton(onClick = { showSupplierSheet = true }) {
                        Text(selectedSup?.name ?: "Chọn nhà cung cấp *", color = HitasColors.Accent)
                    }
                }

                LazyColumn(
                    modifier = Modifier.height(260.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(state.lines) { idx, line ->
                        val qtyLabel = BigDecimal.valueOf(line.qtyBase)
                            .divide(BigDecimal.valueOf(line.factor.coerceAtLeast(1L)))
                            .stripTrailingZeros()
                            .toPlainString()
                            .replace('.', ',')
                        HitasCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(line.productName, style = MaterialTheme.typography.titleMedium)
                                        Text("$qtyLabel ${line.unitName}", style = MaterialTheme.typography.bodySmall, color = HitasColors.InkMuted)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        TextButton(onClick = { viewModel.step(idx, -1) }) {
                                            Text("−", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                        }
                                        TextButton(onClick = { viewModel.step(idx, +1) }) {
                                            Text("+", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                        }
                                        IconButton(onClick = { viewModel.removeLine(idx) }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Default.Close, contentDescription = "Xóa", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    var costInput by remember(line.productId, line.unitId, idx) {
                                        mutableStateOf(if (line.unitCost > 0L) line.unitCost.toString() else "")
                                    }
                                    OutlinedTextField(
                                        value = costInput,
                                        onValueChange = {
                                            costInput = it
                                            viewModel.setCost(idx, it)
                                        },
                                        label = { Text(if (line.needsCost) "Nhập giá nhập *" else "Giá nhập (đ)") },
                                        isError = line.needsCost,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = "${VndFormat.format(line.lineTotal)} đ",
                                        style = TabularNumberStyle.copy(fontWeight = FontWeight.Bold),
                                        textAlign = TextAlign.End,
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = state.paidText,
                    onValueChange = viewModel::setPaid,
                    label = { Text("Đã trả nhà cung cấp (VNĐ)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                state.error?.let { HitasAlertBanner(text = it) }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Tổng nhập", style = MaterialTheme.typography.bodyMedium, color = HitasColors.InkMuted)
                        if (state.debt > 0L) {
                            Text(
                                text = "Còn nợ NCC: ${VndFormat.format(state.debt)} đ",
                                style = MaterialTheme.typography.bodySmall.copy(color = HitasColors.Accent),
                            )
                        }
                    }
                    Text(
                        text = "${VndFormat.format(state.total)} đ",
                        style = TabularNumberStyle.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                    )
                }

                HitasPrimaryButton(
                    text = "Lưu phiếu nhập",
                    enabled = state.lines.isNotEmpty() && state.lines.none { it.needsCost },
                    onClick = {
                        scope.launch {
                            val res = viewModel.submit()
                            if (res is SubmitResult.Saved) {
                                showCartSheet = false
                                onSaved(res.number)
                            }
                        }
                    },
                )
            }
        }
    }
}
