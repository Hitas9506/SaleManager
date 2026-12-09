package com.example.hitasshop.feature.slip

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.hitasshop.domain.TextFold
import com.example.hitasshop.domain.slip.LineStatus
import com.example.hitasshop.domain.slip.ReviewLine
import com.example.hitasshop.ui.components.CategorySwatch
import com.example.hitasshop.ui.components.FilterChip
import com.example.hitasshop.ui.components.HitasAlertBanner
import com.example.hitasshop.ui.components.HitasCard
import com.example.hitasshop.ui.components.HitasPrimaryButton
import com.example.hitasshop.ui.components.OutlinedPillButton
import com.example.hitasshop.ui.components.PhotoCaptureHelper
import com.example.hitasshop.ui.components.SearchField
import com.example.hitasshop.ui.components.StatusDot
import com.example.hitasshop.ui.theme.HitasColors
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SlipScanScreen(
    onBack: () -> Unit,
    onLoadedToCart: () -> Unit,
    viewModel: SlipScanViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val catalog by viewModel.catalog.collectAsState()
    val context = LocalContext.current

    var pendingPhotoFile by remember { mutableStateOf<File?>(null) }
    var pendingPhotoUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var editingProductIndex by remember { mutableStateOf<Int?>(null) }
    var productQuery by remember { mutableStateOf("") }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingPhotoUri
        if (ok && uri != null) {
            PhotoCaptureHelper.decodeAndEncodeJpeg(context, uri)?.let(viewModel::scan)
        }
        pendingPhotoFile?.delete()
        pendingPhotoFile = null
        pendingPhotoUri = null
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            PhotoCaptureHelper.decodeAndEncodeJpeg(context, uri)?.let(viewModel::scan)
        }
    }

    val launchCamera = {
        val (uri, file) = PhotoCaptureHelper.createTempImageUri(context)
        pendingPhotoFile = file
        pendingPhotoUri = uri
        cameraLauncher.launch(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("slip_scan_screen")
            .background(HitasColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại", tint = HitasColors.Ink)
                }
                Text("Quét phiếu viết tay", style = MaterialTheme.typography.headlineMedium)
            }
            if (state !is SlipScanUiState.Idle && state !is SlipScanUiState.Scanning) {
                TextButton(onClick = launchCamera) {
                    Text("Chụp lại", color = HitasColors.Accent, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        when (val s = state) {
            SlipScanUiState.Idle -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    HitasCard {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text("Chụp phiếu để lên giỏ nhanh", style = MaterialTheme.typography.headlineSmall)
                            Text(
                                text = "Đặt phiếu phẳng, đủ sáng và chụp rõ chữ viết tay. AI sẽ đọc từng dòng và khớp với kho hàng để bạn kiểm tra trước khi đưa vào giỏ.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = HitasColors.InkMuted,
                            )
                            Spacer(Modifier.height(4.dp))
                            HitasPrimaryButton(
                                text = "Chụp ảnh phiếu",
                                onClick = launchCamera,
                            )
                            OutlinedPillButton(
                                text = "Chọn ảnh từ thư viện",
                                onClick = { galleryLauncher.launch("image/*") },
                            )
                        }
                    }
                }
            }

            is SlipScanUiState.Scanning -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(20.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    s.previewBytes?.let { bytes ->
                        SlipPreviewThumbnail(bytes, modifier = Modifier.height(220.dp))
                        Spacer(Modifier.height(16.dp))
                    }
                    HitasCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.5.dp,
                                color = HitasColors.Accent,
                            )
                            Column {
                                Text("Đang đọc phiếu...", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Đang trích xuất tên hàng, đơn vị và số lượng",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = HitasColors.InkMuted,
                                )
                            }
                        }
                    }
                }
            }

            is SlipScanUiState.Error -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    s.previewBytes?.let { bytes ->
                        SlipPreviewThumbnail(bytes, modifier = Modifier.height(200.dp))
                    }
                    HitasAlertBanner(text = s.message)
                    HitasPrimaryButton(
                        text = "Chụp lại phiếu",
                        onClick = launchCamera,
                    )
                    OutlinedPillButton(
                        text = "Chọn ảnh khác từ thư viện",
                        onClick = { galleryLauncher.launch("image/*") },
                    )
                }
            }

            is SlipScanUiState.Review -> {
                Column(modifier = Modifier.weight(1f)) {
                    s.previewBytes?.let { bytes ->
                        SlipPreviewThumbnail(
                            bytes = bytes,
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .height(132.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                    }

                    val confidentCount = s.lines.count { it.status == LineStatus.CONFIDENT }
                    val reviewCount = s.lines.size - confidentCount
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (s.customerName.isNotBlank()) "Khách: ${s.customerName}" else "Kiểm tra dòng hàng",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "$confidentCount khớp · $reviewCount cần xem",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (reviewCount > 0) HitasColors.OnWarningTint else HitasColors.OnPositiveTint,
                        )
                    }

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        itemsIndexed(s.lines) { idx, line ->
                            SlipReviewLineCard(
                                line = line,
                                onPickProduct = {
                                    productQuery = ""
                                    editingProductIndex = idx
                                },
                                onSelectUnit = { unit -> viewModel.selectUnit(idx, unit) },
                                onQtyChange = { txt -> viewModel.setQtyText(idx, txt) },
                                onDelete = { viewModel.removeLine(idx) },
                            )
                        }
                    }

                    Surface(
                        color = HitasColors.Surface,
                        border = BorderStroke(0.5.dp, HitasColors.Border),
                        shadowElevation = 4.dp,
                    ) {
                        Box(modifier = Modifier.padding(16.dp)) {
                            HitasPrimaryButton(
                                text = if (s.validCount > 0) {
                                    "Đưa ${s.validCount} dòng vào giỏ bán"
                                } else {
                                    "Chọn đủ hàng và số lượng để tiếp tục"
                                },
                                enabled = s.validCount > 0,
                                onClick = {
                                    if (viewModel.confirmToCart()) {
                                        onLoadedToCart()
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    val reviewState = state as? SlipScanUiState.Review
    val pickIdx = editingProductIndex
    if (reviewState != null && pickIdx != null) {
        val currentLine = reviewState.lines.getOrNull(pickIdx)
        val candidateIds = currentLine?.candidates?.map { it.product.id }?.toSet().orEmpty()
        val foldedQuery = TextFold.fold(productQuery)
        val sortedCatalog = remember(catalog, candidateIds, foldedQuery) {
            val filtered = if (foldedQuery.isEmpty()) {
                catalog
            } else {
                catalog.filter { TextFold.fold(it.name).contains(foldedQuery) }
            }
            filtered.sortedWith(compareByDescending<com.example.hitasshop.domain.model.Product> { it.id in candidateIds }.thenBy { TextFold.fold(it.name) })
        }

        val productSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { editingProductIndex = null },
            sheetState = productSheetState,
            containerColor = HitasColors.Surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Chọn mặt hàng cho dòng này", style = MaterialTheme.typography.headlineSmall)
                SearchField(
                    value = productQuery,
                    onValueChange = { productQuery = it },
                    placeholder = "Tìm tên hàng...",
                )
                LazyColumn(modifier = Modifier.height(300.dp)) {
                    items(sortedCatalog, key = { it.id }) { p ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.selectProduct(pickIdx, p)
                                    editingProductIndex = null
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CategorySwatch(category = p.category, name = p.name, size = 38.dp, cornerRadius = 10.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.name, style = MaterialTheme.typography.titleMedium)
                                if (p.id in candidateIds) {
                                    Text("Gợi ý khớp cao", style = MaterialTheme.typography.bodySmall, color = HitasColors.OnPositiveTint)
                                }
                            }
                        }
                        HorizontalDivider(color = HitasColors.Border, thickness = 0.5.dp)
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun SlipPreviewThumbnail(bytes: ByteArray, modifier: Modifier = Modifier) {
    val bitmap = remember(bytes) {
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }
    if (bitmap != null) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(0.5.dp, HitasColors.Border),
        ) {
            Image(
                bitmap = bitmap,
                contentDescription = "Ảnh phiếu đã chụp",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun SlipReviewLineCard(
    line: ReviewLine,
    onPickProduct: () -> Unit,
    onSelectUnit: (com.example.hitasshop.domain.model.UnitDef) -> Unit,
    onQtyChange: (String) -> Unit,
    onDelete: () -> Unit,
) {
    val (statusLabel, statusBg, statusColor) = when (line.status) {
        LineStatus.CONFIDENT -> Triple("Khớp", HitasColors.PositiveTint, HitasColors.OnPositiveTint)
        LineStatus.NEEDS_REVIEW -> Triple("Cần kiểm tra", HitasColors.WarningTint, HitasColors.OnWarningTint)
        LineStatus.UNMATCHED -> Triple("Chưa nhận dạng", HitasColors.AccentTint, HitasColors.OnAccentTint)
    }

    HitasCard(isWarning = line.status == LineStatus.UNMATCHED) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(shape = CircleShape, color = statusBg) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    StatusDot(color = statusColor, size = 6.dp)
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = statusColor,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                }
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Xóa dòng", tint = HitasColors.InkMuted, modifier = Modifier.size(16.dp))
            }
        }

        if (line.rawText.isNotBlank() || line.rawName.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Phiếu ghi: \"${line.rawText.ifBlank { line.rawName }}\"",
                style = MaterialTheme.typography.bodySmall,
                color = HitasColors.InkMuted,
            )
        }

        Spacer(Modifier.height(8.dp))
        Surface(
            onClick = onPickProduct,
            shape = RoundedCornerShape(12.dp),
            color = HitasColors.SurfaceMuted,
            border = BorderStroke(0.5.dp, HitasColors.Border),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = line.product?.name ?: "Chạm để chọn mặt hàng...",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = if (line.product == null) HitasColors.Accent else HitasColors.Ink,
                    ),
                    modifier = Modifier.weight(1f),
                )
                Text("Đổi", style = MaterialTheme.typography.bodySmall, color = HitasColors.Accent, fontWeight = FontWeight.SemiBold)
            }
        }

        line.product?.let { product ->
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = line.qtyText,
                    onValueChange = onQtyChange,
                    label = { Text("Số lượng") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                )
                Row(
                    modifier = Modifier
                        .weight(1.4f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    product.units.forEach { u ->
                        FilterChip(
                            text = u.name,
                            selected = line.unit?.id == u.id,
                            onClick = { onSelectUnit(u) },
                            isGlass = false,
                        )
                    }
                }
            }
        }
    }
}
