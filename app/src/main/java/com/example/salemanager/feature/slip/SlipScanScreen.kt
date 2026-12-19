package com.example.salemanager.feature.slip

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.salemanager.domain.LineMath
import com.example.salemanager.domain.Quantities
import com.example.salemanager.domain.TextFold
import com.example.salemanager.domain.VndFormat
import com.example.salemanager.domain.model.Product
import com.example.salemanager.domain.model.UnitDef
import com.example.salemanager.domain.slip.LineIssue
import com.example.salemanager.domain.slip.LineStatus
import com.example.salemanager.domain.slip.ReviewLine
import com.example.salemanager.domain.slip.SlipMode
import com.example.salemanager.ui.components.ActionTone
import com.example.salemanager.ui.components.CategorySwatch
import com.example.salemanager.ui.components.ConfirmActionDialog
import com.example.salemanager.ui.components.FilterChip
import com.example.salemanager.ui.components.GlassCircleButton
import com.example.salemanager.ui.components.GlassSurface
import com.example.salemanager.ui.components.HitasAlertBanner
import com.example.salemanager.ui.components.HitasCard
import com.example.salemanager.ui.components.HitasPrimaryButton
import com.example.salemanager.ui.components.HitasSnackbarHost
import com.example.salemanager.ui.components.OutlinedPillButton
import com.example.salemanager.ui.components.PhotoCaptureHelper
import com.example.salemanager.ui.components.SearchField
import com.example.salemanager.ui.components.StatusDot
import com.example.salemanager.ui.components.SwipeDeleteRow
import com.example.salemanager.ui.components.VndVisualTransformation
import com.example.salemanager.ui.components.liquidGlassBackdrop
import com.example.salemanager.ui.components.showUndoSnackbar
import com.example.salemanager.ui.theme.HitasColors
import com.example.salemanager.ui.theme.TabularNumberStyle
import kotlinx.coroutines.launch
import java.io.File

val LocalNavigateToPurchase = staticCompositionLocalOf<(() -> Unit)?> { null }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SlipScanScreen(
    onBack: () -> Unit,
    onLoadedToCart: () -> Unit,
    onLoadedToPurchase: () -> Unit = LocalNavigateToPurchase.current ?: {},
    initialMode: SlipMode = SlipMode.SALE,
    viewModel: SlipScanViewModel = hiltViewModel(),
) {
    LaunchedEffect(initialMode) {
        viewModel.setMode(initialMode)
    }

    val mode by viewModel.mode.collectAsState()
    val state by viewModel.state.collectAsState()
    val catalog by viewModel.catalog.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingPhotoFile by remember { mutableStateOf<File?>(null) }
    var pendingPhotoUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var editingProductIndex by remember { mutableStateOf<Int?>(null) }
    var productQuery by remember { mutableStateOf("") }
    var confirmDeleteLine by remember { mutableStateOf<Pair<Int, ReviewLine>?>(null) }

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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("slip_scan_screen")
            .liquidGlassBackdrop()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassCircleButton(onClick = onBack)
                Text(
                    text = "Quét chứng từ",
                    style = MaterialTheme.typography.headlineMedium,
                    color = HitasColors.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (state !is SlipScanUiState.Idle && state !is SlipScanUiState.Scanning) {
                    TextButton(onClick = launchCamera) {
                        Text(
                            text = "Chụp lại",
                            color = HitasColors.Accent,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            if (state !is SlipScanUiState.Scanning) {
                ScanModeSegmented(
                    selected = mode,
                    onSelect = viewModel::setMode,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 10.dp),
                )
            }

            when (val s = state) {
                SlipScanUiState.Idle -> {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        HitasCard {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = if (mode == SlipMode.SALE) {
                                        "Chụp phiếu bán hàng"
                                    } else {
                                        "Chụp hóa đơn nhập hàng"
                                    },
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = HitasColors.Ink,
                                )
                                Text(
                                    text = if (mode == SlipMode.SALE) {
                                        "Đặt phiếu viết tay phẳng, đủ sáng. AI sẽ đọc mặt hàng, đơn vị và số lượng để bạn kiểm tra nhanh trước khi đưa vào giỏ bán."
                                    } else {
                                        "Đặt hóa đơn nhập từ nhà cung cấp phẳng, rõ chữ. AI sẽ trích xuất nhà cung cấp, mặt hàng, số lượng và đơn giá nhập để bạn duyệt trước khi nhập kho."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = HitasColors.InkMuted,
                                )
                                Spacer(Modifier.height(4.dp))
                                HitasPrimaryButton(
                                    text = if (mode == SlipMode.SALE) "Chụp phiếu bán" else "Chụp hóa đơn nhập",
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
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = if (s.mode == SlipMode.PURCHASE) {
                                            "Đang đọc hóa đơn nhập..."
                                        } else {
                                            "Đang đọc phiếu bán..."
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = HitasColors.Ink,
                                    )
                                    Text(
                                        text = if (s.mode == SlipMode.PURCHASE) {
                                            "Đang trích xuất nhà cung cấp, mặt hàng, số lượng và đơn giá nhập"
                                        } else {
                                            "Đang trích xuất tên hàng, đơn vị và số lượng"
                                        },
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
                            text = "Chụp lại ảnh",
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
                                    .height(120.dp),
                            )
                            Spacer(Modifier.height(8.dp))
                        }

                        val confidentCount = s.lines.count { it.status == LineStatus.CONFIDENT }
                        val reviewCount = s.lines.size - confidentCount
                        val partyLabel = if (s.mode == SlipMode.PURCHASE) {
                            "Hóa đơn nhập hàng"
                        } else {
                            if (s.customerName.isNotBlank()) "Khách: ${s.customerName}" else "Kiểm tra dòng bán"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = partyLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = HitasColors.Ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                StatusDot(
                                    color = if (reviewCount > 0) HitasColors.Warning else HitasColors.Positive,
                                    size = 7.dp,
                                )
                                Text(
                                    text = "$confidentCount khớp · $reviewCount cần xem",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (reviewCount > 0) HitasColors.OnWarningTint else HitasColors.OnPositiveTint,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }

                        if (s.unmatchedCount > 0) {
                            HitasAlertBanner(
                                text = "Còn ${s.unmatchedCount} dòng chưa khớp kho — chọn hàng có sẵn để ghép hoặc chạm + Tạo hàng mới.",
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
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
                                    mode = s.mode,
                                    onPickProduct = {
                                        productQuery = ""
                                        editingProductIndex = idx
                                    },
                                    onQuickSelectCandidate = { candidate ->
                                        viewModel.selectProduct(idx, candidate)
                                    },
                                    onSelectUnit = { unit -> viewModel.selectUnit(idx, unit) },
                                    onQtyChange = { txt -> viewModel.setQtyText(idx, txt) },
                                    onUnitCostChange = { txt -> viewModel.setUnitCostText(idx, txt) },
                                    onDiscountChange = { txt -> viewModel.setDiscountText(idx, txt) },
                                    onDelete = { confirmDeleteLine = idx to line },
                                )
                            }
                        }

                        Surface(
                            color = HitasColors.Surface,
                            border = BorderStroke(0.5.dp, HitasColors.Border),
                            shadowElevation = 4.dp,
                        ) {
                            var submittingScan by remember { mutableStateOf(false) }
                            Box(modifier = Modifier.padding(16.dp)) {
                                val ctaText = when {
                                    submittingScan -> "Đang nạp phiếu nhập..."
                                    s.validCount <= 0 && s.mode == SlipMode.PURCHASE ->
                                        "Chọn khớp hàng, số lượng và đơn giá nhập"
                                    s.validCount <= 0 ->
                                        "Chọn đủ hàng và số lượng để tiếp tục"
                                    s.mode == SlipMode.PURCHASE ->
                                        "Đưa ${s.validCount} dòng vào phiếu nhập"
                                    else ->
                                        "Đưa ${s.validCount} dòng vào giỏ bán"
                                }
                                HitasPrimaryButton(
                                    text = ctaText,
                                    enabled = s.validCount > 0 && !submittingScan,
                                    onClick = {
                                        if (s.mode == SlipMode.PURCHASE) {
                                            submittingScan = true
                                            scope.launch {
                                                try {
                                                    if (viewModel.confirmToPurchase()) {
                                                        onLoadedToPurchase()
                                                    }
                                                } finally {
                                                    submittingScan = false
                                                }
                                            }
                                        } else {
                                            if (viewModel.confirmToCart()) {
                                                onLoadedToCart()
                                            }
                                        }
                                    },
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
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 10.dp, start = 16.dp, end = 16.dp),
        )
    }

    confirmDeleteLine?.let { (idx, line) ->
        val label = line.product?.name ?: line.rawName.ifBlank { "dòng hàng này" }
        ConfirmActionDialog(
            title = "Xóa dòng khỏi danh sách?",
            message = "Xóa \"$label\" khỏi kết quả quét? Bạn có 5 giây để hoàn tác.",
            confirmLabel = "Xóa dòng",
            tone = ActionTone.DELETE,
            onConfirm = {
                confirmDeleteLine = null
                viewModel.removeLine(idx)
                scope.launch {
                    showUndoSnackbar(
                        snackbarHostState = snackbarHostState,
                        message = "Đã xóa \"$label\"",
                        onUndo = { viewModel.insertLine(idx, line) },
                    )
                }
            },
            onDismiss = { confirmDeleteLine = null },
        )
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
                catalog.filter { p ->
                    TextFold.fold(p.name).contains(foldedQuery) ||
                        p.aliases.any { TextFold.fold(it).contains(foldedQuery) }
                }
            }
            filtered.sortedWith(
                compareByDescending<Product> { it.id in candidateIds }
                    .thenBy { TextFold.fold(it.name) },
            )
        }

        var showQuickCreate by remember(pickIdx) { mutableStateOf(false) }
        var newName by remember(pickIdx) { mutableStateOf(currentLine?.rawName.orEmpty()) }
        var newUnit by remember(pickIdx) { mutableStateOf(currentLine?.unitText?.ifBlank { "cái" } ?: "cái") }
        var newCostText by remember(pickIdx) { mutableStateOf(currentLine?.unitCost?.toString().orEmpty()) }
        var newSellText by remember(pickIdx) { mutableStateOf("") }
        var createError by remember(pickIdx) { mutableStateOf<String?>(null) }

        val productSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { editingProductIndex = null },
            sheetState = productSheetState,
            containerColor = HitasColors.Surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (showQuickCreate) "Tạo nhanh mặt hàng mới" else "Chọn mặt hàng",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = HitasColors.Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                    )
                    TextButton(onClick = { showQuickCreate = !showQuickCreate }) {
                        Text(
                            text = if (showQuickCreate) "Chọn từ kho" else "+ Tạo hàng mới",
                            color = HitasColors.Accent,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                if (showQuickCreate) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Tên mặt hàng *", style = MaterialTheme.typography.labelLarge, color = HitasColors.Ink)
                            OutlinedTextField(
                                value = newName,
                                onValueChange = { newName = it; createError = null },
                                placeholder = { Text("Dây điện Cadivi 2.5", color = HitasColors.InkMuted) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Đơn vị *", style = MaterialTheme.typography.labelLarge, color = HitasColors.Ink)
                                OutlinedTextField(
                                    value = newUnit,
                                    onValueChange = { newUnit = it; createError = null },
                                    placeholder = { Text("cuộn", color = HitasColors.InkMuted) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            Column(modifier = Modifier.weight(1.3f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Giá nhập (đ) *", style = MaterialTheme.typography.labelLarge, color = HitasColors.Ink)
                                OutlinedTextField(
                                    value = newCostText,
                                    onValueChange = { newCostText = it.filter(Char::isDigit); createError = null },
                                    placeholder = { Text("180.000", color = HitasColors.InkMuted) },
                                    visualTransformation = VndVisualTransformation,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Giá bán chuẩn (đ) *", style = MaterialTheme.typography.labelLarge, color = HitasColors.Ink)
                            OutlinedTextField(
                                value = newSellText,
                                onValueChange = { newSellText = it.filter(Char::isDigit); createError = null },
                                placeholder = { Text("230.000", color = HitasColors.InkMuted) },
                                visualTransformation = VndVisualTransformation,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        createError?.let { HitasAlertBanner(text = it) }
                        HitasPrimaryButton(
                            text = "Tạo và chọn mặt hàng",
                            onClick = {
                                val cost = newCostText.toLongOrNull() ?: 0L
                                val sell = newSellText.toLongOrNull() ?: 0L
                                if (newName.isBlank()) {
                                    createError = "Vui lòng nhập tên mặt hàng"
                                } else if (cost <= 0L || sell <= 0L) {
                                    createError = "Giá nhập và giá bán phải lớn hơn 0"
                                } else {
                                    scope.launch {
                                        val created = viewModel.quickCreateProduct(
                                            index = pickIdx,
                                            name = newName,
                                            unitName = newUnit,
                                            costPerUnit = cost,
                                            sellPrice = sell,
                                        )
                                        if (created != null) {
                                            editingProductIndex = null
                                        } else {
                                            createError = "Không tạo được mặt hàng mới"
                                        }
                                    }
                                }
                            },
                        )
                    }
                } else {
                    SearchField(
                        value = productQuery,
                        onValueChange = { productQuery = it },
                        placeholder = "Tìm tên hàng...",
                        isGlass = false,
                    )
                    if (sortedCatalog.isEmpty()) {
                        HitasCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Chưa có mặt hàng nào khớp trong kho.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = HitasColors.InkMuted,
                                )
                                OutlinedPillButton(
                                    text = "+ Tạo nhanh \"${productQuery.ifBlank { currentLine?.rawName.orEmpty() }}\"",
                                    onClick = {
                                        if (productQuery.isNotBlank()) newName = productQuery.trim()
                                        showQuickCreate = true
                                    },
                                )
                            }
                        }
                    } else {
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
                                        Text(p.name, style = MaterialTheme.typography.titleMedium, color = HitasColors.Ink)
                                        if (p.id in candidateIds) {
                                            Text(
                                                text = "Gợi ý khớp cao",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = HitasColors.OnPositiveTint,
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider(color = HitasColors.Border, thickness = 0.5.dp)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun ScanModeSegmented(
    selected: SlipMode,
    onSelect: (SlipMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassSurface(
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(24.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(
                SlipMode.SALE to "Phiếu bán",
                SlipMode.PURCHASE to "Hóa đơn nhập",
            ).forEach { (itemMode, label) ->
                val isSelected = selected == itemMode
                val bg by animateColorAsState(
                    targetValue = if (isSelected) HitasColors.Surface else Color.Transparent,
                    animationSpec = tween(140),
                    label = "scan_mode_bg_${itemMode.name}",
                )
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) HitasColors.Accent else HitasColors.Ink,
                    animationSpec = tween(140),
                    label = "scan_mode_fg_${itemMode.name}",
                )
                val itemShape = RoundedCornerShape(20.dp)
                Surface(
                    shape = itemShape,
                    color = bg,
                    shadowElevation = if (isSelected) 2.dp else 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .minimumInteractiveComponentSize()
                        .testTag("scan_mode_${itemMode.name}")
                        .clip(itemShape)
                        .clickable { onSelect(itemMode) },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = textColor,
                            ),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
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
                contentDescription = "Ảnh chứng từ đã chụp",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun SlipReviewLineCard(
    line: ReviewLine,
    mode: SlipMode,
    onPickProduct: () -> Unit,
    onQuickSelectCandidate: (Product) -> Unit,
    onSelectUnit: (UnitDef) -> Unit,
    onQtyChange: (String) -> Unit,
    onUnitCostChange: (String) -> Unit,
    onDiscountChange: (String) -> Unit,
    onDelete: () -> Unit,
) {
    val (statusLabel, statusBg, statusColor) = when {
        line.status == LineStatus.CONFIDENT -> Triple("Khớp", HitasColors.PositiveTint, HitasColors.OnPositiveTint)
        line.product == null -> Triple("Chưa khớp kho", HitasColors.WarningTint, HitasColors.OnWarningTint)
        line.status == LineStatus.NEEDS_REVIEW -> Triple("Cần kiểm tra", HitasColors.WarningTint, HitasColors.OnWarningTint)
        else -> Triple("Chưa nhận dạng", HitasColors.AccentTint, HitasColors.OnAccentTint)
    }

    HitasCard(isWarning = line.product == null || line.status == LineStatus.UNMATCHED) {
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
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            androidx.compose.material3.IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Xóa dòng", tint = HitasColors.InkMuted, modifier = Modifier.size(16.dp))
            }
        }

        if (line.rawText.isNotBlank() || line.rawName.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Ảnh ghi: \"${line.rawText.ifBlank { line.rawName }}\"",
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
                    text = line.product?.name ?: "Chạm để chọn hàng trong kho hoặc tạo mới...",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = if (line.product == null) HitasColors.Accent else HitasColors.Ink,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                Text(
                    text = if (line.product != null) "Đổi" else "Chọn",
                    style = MaterialTheme.typography.bodySmall,
                    color = HitasColors.Accent,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }

        val quickCandidates = line.candidates
            .map { it.product }
            .filter { it.id != line.product?.id }
            .take(3)
        if (line.status != LineStatus.CONFIDENT && quickCandidates.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Gợi ý gần nhất (chạm để ghép):",
                style = MaterialTheme.typography.bodySmall,
                color = HitasColors.InkMuted,
            )
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                quickCandidates.forEach { candidate ->
                    FilterChip(
                        text = candidate.name,
                        selected = false,
                        onClick = { onQuickSelectCandidate(candidate) },
                        isGlass = false,
                    )
                }
            }
        }

        val willAutoLearnAlias = line.product != null &&
            line.rawName.isNotBlank() &&
            TextFold.fold(line.rawName) != TextFold.fold(line.product.name) &&
            line.product.aliases.none { TextFold.fold(it) == TextFold.fold(line.rawName) }
        if (willAutoLearnAlias) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Sẽ tự lưu alias: \"${line.rawName.trim()}\"",
                style = MaterialTheme.typography.bodySmall.copy(
                    color = HitasColors.Accent,
                    fontWeight = FontWeight.Medium,
                ),
            )
        }

        if (line.product != null) {
            Spacer(Modifier.height(10.dp))
            val effectiveQtyBase = line.qtyBase
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Số lượng", style = MaterialTheme.typography.bodySmall, color = HitasColors.Ink)
                    val qtyInvalid = effectiveQtyBase == null || effectiveQtyBase <= 0L
                    OutlinedTextField(
                        value = line.qtyText,
                        onValueChange = onQtyChange,
                        placeholder = { Text("1", color = HitasColors.InkMuted) },
                        isError = qtyInvalid,
                        supportingText = if (qtyInvalid) {
                            { Text("Số lượng > 0", color = HitasColors.Danger) }
                        } else {
                            null
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Column(modifier = Modifier.weight(1.4f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Đơn vị", style = MaterialTheme.typography.bodySmall, color = HitasColors.Ink)
                    if (line.product != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            line.product.units.forEach { u ->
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

            if (mode == SlipMode.SALE && line.isStockShort && line.product != null) {
                Spacer(Modifier.height(8.dp))
                val stockWarnText = if (line.product.stockBase <= 0L) {
                    "Kho đã hết hàng (còn 0)"
                } else {
                    "Kho chỉ còn ${Quantities.format(line.product.stockBase, line.product.units)} (thiếu ${Quantities.format(line.shortageBase, line.product.units)})"
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = HitasColors.WarningTint,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stockWarnText,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = HitasColors.OnWarningTint,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }

            if (mode == SlipMode.PURCHASE) {
                Spacer(Modifier.height(10.dp))
                val netCost = line.unitCost ?: 0L
                val costMissing = netCost <= 0L
                val needsVerify = LineIssue.COST_MISSING in line.issues && !costMissing
                val unitLabel = line.unit?.name ?: line.unitText.ifBlank { "đv" }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(
                        modifier = Modifier.weight(1.5f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Đơn giá (đ/$unitLabel)",
                            style = MaterialTheme.typography.bodySmall,
                            color = HitasColors.Ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        OutlinedTextField(
                            value = line.unitCostText,
                            onValueChange = onUnitCostChange,
                            placeholder = { Text("120.000", color = HitasColors.InkMuted) },
                            isError = costMissing,
                            supportingText = when {
                                costMissing -> { { Text("Nhập đơn giá > 0", color = HitasColors.Danger) } }
                                needsVerify -> { { Text("Lấy theo giá nhập cũ, kiểm tra lại trên hóa đơn", color = HitasColors.OnWarningTint) } }
                                else -> null
                            },
                            visualTransformation = VndVisualTransformation,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(0.85f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Chiết khấu (%)",
                            style = MaterialTheme.typography.bodySmall,
                            color = HitasColors.Ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        OutlinedTextField(
                            value = line.discountText,
                            onValueChange = onDiscountChange,
                            placeholder = { Text("0", color = HitasColors.InkMuted) },
                            suffix = { Text("%", color = HitasColors.InkMuted) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                if (line.discountPercent > 0.0 && netCost > 0L) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Giá nhập sau CK",
                            style = MaterialTheme.typography.bodySmall,
                            color = HitasColors.InkMuted,
                        )
                        Text(
                            text = "${VndFormat.format(netCost)} đ/$unitLabel",
                            style = TabularNumberStyle.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = HitasColors.Accent,
                            ),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                val qtyBase = effectiveQtyBase ?: 0L
                val factor = line.unit?.factor ?: 1L
                if (qtyBase > 0L && netCost > 0L) {
                    val lineTotal = LineMath.lineTotal(netCost, qtyBase, factor)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Thành tiền", style = MaterialTheme.typography.bodySmall, color = HitasColors.InkMuted)
                        Text(
                            text = "${VndFormat.format(lineTotal)} đ",
                            style = TabularNumberStyle.copy(fontWeight = FontWeight.Bold, color = HitasColors.Ink),
                        )
                    }
                }
            }
        }
    }
}
