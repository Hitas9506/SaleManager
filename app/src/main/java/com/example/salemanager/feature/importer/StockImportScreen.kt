package com.example.salemanager.feature.importer

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.salemanager.domain.VndFormat
import com.example.salemanager.ui.components.GlassCircleButton
import com.example.salemanager.ui.components.HitasAlertBanner
import com.example.salemanager.ui.components.HitasCard
import com.example.salemanager.ui.components.HitasPrimaryButton
import com.example.salemanager.ui.components.OutlinedPillButton
import com.example.salemanager.ui.components.liquidGlassBackdrop
import com.example.salemanager.ui.theme.HitasColors
import kotlinx.coroutines.launch

@Composable
fun StockImportScreen(
    onBack: () -> Unit,
    viewModel: StockImportViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            context.contentResolver.openInputStream(uri)?.use(viewModel::load)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("stock_import_screen")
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
            Text("Nạp tồn kho ban đầu", style = MaterialTheme.typography.headlineMedium.copy(color = HitasColors.Ink))
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedPillButton(
                text = "Chọn file tồn kho (.xlsx)",
                onClick = { launcher.launch(arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")) },
                modifier = Modifier.fillMaxWidth(),
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item { Text("Tạo mới (${state.plan.newProducts.size})", style = MaterialTheme.typography.titleMedium.copy(color = HitasColors.Ink)) }
                items(state.plan.newProducts, key = { it.row.rowNumber }) { n ->
                    HitasCard {
                        Text(
                            text = "+ ${n.product.name}: ${n.row.qtyBase} ${n.row.unitName} (${VndFormat.format(n.product.stockValue)} đ)",
                            color = HitasColors.Ink,
                        )
                    }
                }
                item { Text("Cộng tồn (${state.plan.adjustments.size})", style = MaterialTheme.typography.titleMedium.copy(color = HitasColors.Ink)) }
                items(state.plan.adjustments, key = { it.row.rowNumber }) { a ->
                    HitasCard {
                        Text(
                            text = "• ${a.row.name}: +${a.deltaBase} (${VndFormat.format(a.deltaValue)} đ)",
                            color = HitasColors.Ink,
                        )
                    }
                }
                if (state.plan.skipped.isNotEmpty()) {
                    item { HitasAlertBanner(text = "${state.plan.skipped.size} dòng lỗi bị bỏ qua") }
                }
            }

            if (state.applied) {
                Text("Đã nạp tồn kho xong", color = HitasColors.Positive, fontWeight = FontWeight.SemiBold)
            }
            if (state.blockers.isNotEmpty()) {
                HitasAlertBanner(text = "Không thể nạp tồn: ${state.blockers.size} lỗi kiểm tra dữ liệu")
            }
            state.error?.let { HitasAlertBanner(text = it) }
            HitasPrimaryButton(
                text = "Áp dụng",
                enabled = (state.plan.newProducts.isNotEmpty() || state.plan.adjustments.isNotEmpty()) && !state.applying,
                onClick = { scope.launch { viewModel.apply() } },
            )
        }
    }
}
