package com.example.hitasshop.feature.importer

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.hitasshop.domain.VndFormat
import com.example.hitasshop.domain.import.ProductCsvService
import com.example.hitasshop.ui.components.GlassCircleButton
import com.example.hitasshop.ui.components.HitasAlertBanner
import com.example.hitasshop.ui.components.HitasCard
import com.example.hitasshop.ui.components.HitasPrimaryButton
import com.example.hitasshop.ui.components.HitasSnackbarHost
import com.example.hitasshop.ui.components.OutlinedPillButton
import com.example.hitasshop.ui.components.StatusDot
import com.example.hitasshop.ui.components.liquidGlassBackdrop
import com.example.hitasshop.ui.theme.HitasColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets

@Composable
fun CsvImportScreen(
    onBack: () -> Unit,
    viewModel: CsvImportViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val openCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(StandardCharsets.UTF_8)?.use {
                        it.readText()
                    }
                }
                if (text != null) {
                    viewModel.parseCsv(text)
                } else {
                    snackbarHostState.showSnackbar("Không đọc được file đã chọn")
                }
            }
        }
    }

    val saveTemplateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val ok = writeUtf8Csv(context, uri, viewModel.buildTemplateCsv())
                snackbarHostState.showSnackbar(
                    message = if (ok) "Đã lưu file mẫu CSV (UTF-8 BOM)" else "Không ghi được file mẫu",
                    duration = SnackbarDuration.Short,
                )
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("csv_import_screen")
            .liquidGlassBackdrop()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlassCircleButton(onClick = onBack)
                Text(
                    text = "Nhập CSV",
                    style = MaterialTheme.typography.headlineMedium,
                    color = HitasColors.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 4.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Actions Glass Card (theo bố cục activity_import_export của tdtstudentflow)
                HitasCard(contentPadding = PaddingValues(20.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Cấu trúc cột: ${ProductCsvService.CANONICAL_HEADER.joinToString(", ")}.\n" +
                                "Cột \"Tên gọi khác\" dùng dấu ; để ngăn cách nhiều alias (vd: dd 2.5; dây 2.5). Hệ thống tự khớp hàng cũ qua tên hoặc alias.",
                            style = MaterialTheme.typography.bodySmall,
                            color = HitasColors.InkMuted,
                        )
                        Spacer(Modifier.height(2.dp))
                        HitasPrimaryButton(
                            text = "Chọn file CSV để nhập",
                            onClick = {
                                openCsvLauncher.launch(
                                    arrayOf("text/csv", "text/*", "application/csv", "application/vnd.ms-excel"),
                                )
                            },
                        )
                        OutlinedPillButton(
                            text = "Tải mẫu CSV",
                            onClick = { saveTemplateLauncher.launch("hitasshop_hang_mau.csv") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (state.importing) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(28.dp),
                                    color = HitasColors.Accent,
                                    strokeWidth = 2.8.dp,
                                )
                            }
                        }
                    }
                }

                // Preview & Report Glass Card
                val preview = state.preview
                HitasCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Xem trước & Kiểm tra",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = HitasColors.Ink,
                            )
                            if (preview != null) {
                                TextButton(onClick = viewModel::clearPreview) {
                                    Text("Xóa xem trước", color = HitasColors.Accent, maxLines = 1, softWrap = false)
                                }
                            }
                        }

                        state.error?.let { HitasAlertBanner(text = it) }

                        if (preview == null) {
                            Text(
                                text = "Chưa có file xem trước. Chọn file CSV để kiểm tra dữ liệu trước khi nhập.",
                                style = MaterialTheme.typography.bodySmall,
                                color = HitasColors.InkMuted,
                            )
                        } else {
                            Text(
                                text = "Tổng ${preview.rows.size} dòng · ${preview.validCount} hợp lệ · ${preview.invalidCount} lỗi",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (preview.invalidCount > 0) HitasColors.Warning else HitasColors.Positive,
                            )
                            preview.rows.forEachIndexed { idx, row ->
                                val value = row.value
                                val (badgeText, badgeBg, badgeFg, dotColor) = when {
                                    !row.isValid -> Quad("Lỗi", HitasColors.DangerTint, HitasColors.OnDangerTint, HitasColors.Danger)
                                    value?.action == ProductCsvService.Action.UPDATE ->
                                        Quad("Cập nhật", HitasColors.InfoTint, HitasColors.OnInfoTint, HitasColors.Info)
                                    else ->
                                        Quad("Mới", HitasColors.PositiveTint, HitasColors.OnPositiveTint, HitasColors.Positive)
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "Dòng ${row.lineNumber}: ${row.key}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = HitasColors.Ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                                        )
                                        Surface(shape = CircleShape, color = badgeBg) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            ) {
                                                StatusDot(color = dotColor, size = 6.dp)
                                                Text(
                                                    text = badgeText,
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        color = badgeFg,
                                                        fontWeight = FontWeight.SemiBold,
                                                    ),
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                            }
                                        }
                                    }
                                    if (value != null) {
                                        val priceStr = value.sellPrice?.let { "${VndFormat.format(it)} đ" } ?: "Giữ giá cũ"
                                        Text(
                                            text = "${value.category} · ĐVT: ${value.unitName} · Giá bán: $priceStr",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = HitasColors.InkMuted,
                                        )
                                        if (value.aliases.isNotEmpty()) {
                                            Text(
                                                text = "Alias: ${value.aliases.joinToString(", ")}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = HitasColors.Accent,
                                            )
                                        }
                                    }
                                    if (row.errors.isNotEmpty()) {
                                        Text(
                                            text = row.errors.joinToString("; "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = HitasColors.Danger,
                                        )
                                    }
                                }
                                if (idx < preview.rows.lastIndex) {
                                    HorizontalDivider(color = HitasColors.Border.copy(alpha = 0.6f))
                                }
                            }
                        }

                        Spacer(Modifier.height(2.dp))
                        Button(
                            onClick = {
                                scope.launch {
                                    val r = viewModel.importValidRows()
                                    if (r != null) {
                                        snackbarHostState.showSnackbar(
                                            "Đã nhập ${r.createdCount} mới, ${r.updatedCount} cập nhật",
                                            duration = SnackbarDuration.Short,
                                        )
                                    }
                                }
                            },
                            enabled = preview != null && preview.validCount > 0 && !state.importing,
                            shape = RoundedCornerShape(25.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = HitasColors.Positive,
                                contentColor = Color.White,
                                disabledContainerColor = HitasColors.SurfaceMuted,
                                disabledContentColor = HitasColors.InkMuted,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                        ) {
                            Text(
                                text = when {
                                    state.importing -> "Đang nhập dữ liệu..."
                                    preview != null && preview.validCount > 0 ->
                                        "Xác nhận nhập ${preview.validCount} dòng hợp lệ"
                                    else -> "Xác nhận nhập dữ liệu"
                                },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }

                        state.report?.let { r ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                StatusDot(color = HitasColors.Positive, size = 8.dp)
                                Text(
                                    text = "Đã nhập xong: ${r.createdCount} thêm mới, ${r.updatedCount} cập nhật" +
                                        if (r.skippedCount > 0) " (${r.skippedCount} dòng bỏ qua)" else "",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = HitasColors.OnPositiveTint,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                )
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
}

private data class Quad(
    val text: String,
    val bg: Color,
    val fg: Color,
    val dot: Color,
)

private suspend fun writeUtf8Csv(
    context: android.content.Context,
    uri: Uri,
    content: String,
): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        context.contentResolver.openOutputStream(uri)?.use { os ->
            os.write(content.toByteArray(StandardCharsets.UTF_8))
        } != null
    }.getOrDefault(false)
}
