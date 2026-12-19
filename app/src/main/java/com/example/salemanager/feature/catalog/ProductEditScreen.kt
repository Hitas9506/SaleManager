package com.example.salemanager.feature.catalog

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.salemanager.core.AppNotificationBus
import com.example.salemanager.domain.MarkupPercentMath
import com.example.salemanager.domain.VndFormat
import com.example.salemanager.domain.catalog.AliasGenerator
import com.example.salemanager.domain.catalog.DefaultCategories
import com.example.salemanager.domain.catalog.UnitTemplate
import com.example.salemanager.domain.model.PriceKind
import com.example.salemanager.domain.model.PriceTier
import com.example.salemanager.ui.components.CategorySelector
import com.example.salemanager.ui.components.FilterChip
import com.example.salemanager.ui.components.FullScreenImageDialog
import com.example.salemanager.ui.components.GlassCircleButton
import com.example.salemanager.ui.components.HitasAlertBanner
import com.example.salemanager.ui.components.HitasCard
import com.example.salemanager.ui.components.HitasPrimaryButton
import com.example.salemanager.ui.components.ImageSourcePickerDialog
import com.example.salemanager.ui.components.LocationPhotoPreview
import com.example.salemanager.ui.components.OutlinedPillButton
import com.example.salemanager.ui.components.PhotoCaptureHelper
import com.example.salemanager.ui.components.ProductImageStore
import com.example.salemanager.ui.components.ProductThumbnail
import com.example.salemanager.ui.components.VndVisualTransformation
import com.example.salemanager.ui.components.liquidGlassBackdrop
import com.example.salemanager.ui.theme.GlassTokens
import com.example.salemanager.ui.theme.HitasColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class EditPhotoTarget { PRODUCT, LOCATION }

@Composable
fun ProductEditScreen(
    onSaved: () -> Unit,
    onBack: () -> Unit,
    viewModel: ProductEditViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var unitName by remember { mutableStateOf("") }
    var unitFactor by remember { mutableStateOf("1") }
    var selectedUnitId by remember { mutableStateOf("") }
    var selectedKind by remember { mutableStateOf(PriceKind.FIXED) }
    var priceValue by remember { mutableStateOf("") }
    var pendingImageBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingLocationImageBytes by remember { mutableStateOf<ByteArray?>(null) }
    var photoPickerTarget by remember { mutableStateOf<EditPhotoTarget?>(null) }
    var activeCaptureTarget by remember { mutableStateOf<EditPhotoTarget?>(null) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var enlargedBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    fun handlePickedUri(uri: Uri, target: EditPhotoTarget) {
        scope.launch {
            val maxEdge = if (target == EditPhotoTarget.PRODUCT) 512 else 1024
            val bytes = withContext(Dispatchers.IO) {
                PhotoCaptureHelper.decodeAndEncodeJpeg(context, uri, maxEdge = maxEdge, quality = 82)
            }
            if (bytes != null) {
                when (target) {
                    EditPhotoTarget.PRODUCT -> {
                        if (state.id.isNotBlank()) {
                            ProductImageStore.saveCustomImage(context, state.id, bytes)
                            viewModel.setImageKey("custom:${state.id}")
                            pendingImageBytes = null
                        } else {
                            pendingImageBytes = bytes
                        }
                    }
                    EditPhotoTarget.LOCATION -> {
                        if (state.id.isNotBlank()) {
                            ProductImageStore.saveLocationImage(context, state.id, bytes)
                            viewModel.setLocationImageKey("loc:${state.id}")
                            pendingLocationImageBytes = null
                        } else {
                            pendingLocationImageBytes = bytes
                        }
                    }
                }
            }
        }
    }

    val pickImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        val target = activeCaptureTarget ?: EditPhotoTarget.PRODUCT
        activeCaptureTarget = null
        if (uri != null) {
            handlePickedUri(uri, target)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { ok: Boolean ->
        val uri = pendingCameraUri
        val file = pendingCameraFile
        val target = activeCaptureTarget ?: EditPhotoTarget.PRODUCT
        pendingCameraUri = null
        pendingCameraFile = null
        activeCaptureTarget = null
        if (ok && uri != null) {
            scope.launch {
                try {
                    val maxEdge = if (target == EditPhotoTarget.PRODUCT) 512 else 1024
                    val bytes = withContext(Dispatchers.IO) {
                        PhotoCaptureHelper.decodeAndEncodeJpeg(context, uri, maxEdge = maxEdge, quality = 82)
                    }
                    if (bytes != null) {
                        when (target) {
                            EditPhotoTarget.PRODUCT -> {
                                if (state.id.isNotBlank()) {
                                    ProductImageStore.saveCustomImage(context, state.id, bytes)
                                    viewModel.setImageKey("custom:${state.id}")
                                    pendingImageBytes = null
                                } else {
                                    pendingImageBytes = bytes
                                }
                            }
                            EditPhotoTarget.LOCATION -> {
                                if (state.id.isNotBlank()) {
                                    ProductImageStore.saveLocationImage(context, state.id, bytes)
                                    viewModel.setLocationImageKey("loc:${state.id}")
                                    pendingLocationImageBytes = null
                                } else {
                                    pendingLocationImageBytes = bytes
                                }
                            }
                        }
                    }
                } finally {
                    file?.delete()
                }
            }
        } else {
            file?.delete()
        }
    }

    photoPickerTarget?.let { target ->
        ImageSourcePickerDialog(
            title = if (target == EditPhotoTarget.PRODUCT) "Ảnh sản phẩm" else "Ảnh vị trí trong tiệm",
            onTakePhoto = {
                activeCaptureTarget = target
                val (uri, file) = PhotoCaptureHelper.createTempImageUri(context)
                pendingCameraFile = file
                pendingCameraUri = uri
                cameraLauncher.launch(uri)
            },
            onPickFromGallery = {
                activeCaptureTarget = target
                pickImageLauncher.launch("image/*")
            },
            onDismiss = { photoPickerTarget = null },
        )
    }

    enlargedBitmap?.let { bmp ->
        FullScreenImageDialog(
            bitmap = bmp,
            title = state.location.ifBlank { "Ảnh vị trí trong tiệm" },
            onDismiss = { enlargedBitmap = null },
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .liquidGlassBackdrop()
            .statusBarsPadding(),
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
                text = if (state.id.isEmpty()) "Thêm hàng" else "Sửa hàng",
                style = MaterialTheme.typography.headlineMedium.copy(color = HitasColors.Ink),
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val imageVersion = ProductImageStore.version
            val hasCustomImage = remember(state.id, pendingImageBytes, imageVersion) {
                pendingImageBytes != null || ProductImageStore.hasCustomImage(context, state.id)
            }
            HitasCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ProductThumbnail(
                        productId = state.id,
                        name = state.name.ifBlank { "Hàng" },
                        category = state.category,
                        previewBytes = pendingImageBytes,
                        size = 68.dp,
                        cornerRadius = GlassTokens.InnerCardCorner,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Ảnh minh họa",
                            style = MaterialTheme.typography.titleMedium,
                            color = HitasColors.Ink,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedPillButton(
                                text = if (hasCustomImage) "Đổi ảnh" else "Thêm ảnh",
                                onClick = { photoPickerTarget = EditPhotoTarget.PRODUCT },
                            )
                            if (hasCustomImage) {
                                TextButton(
                                    onClick = {
                                        pendingImageBytes = null
                                        viewModel.setImageKey("")
                                        if (state.id.isNotBlank()) {
                                            ProductImageStore.deleteCustomImage(context, state.id)
                                        }
                                    },
                                ) {
                                    Text(
                                        text = "Xóa ảnh",
                                        color = HitasColors.Danger,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Text("Thông tin hàng hóa", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = state.name,
                onValueChange = viewModel::setName,
                label = { Text("Tên hàng") },
                supportingText = { Text("Tên hiển thị khi bán và nhập kho") },
                shape = GlassTokens.InputShape,
                modifier = Modifier.fillMaxWidth(),
            )
            CategorySelector(
                selected = state.category.ifBlank { DefaultCategories.DEFAULT },
                onSelect = viewModel::setCategory,
                label = "Danh mục hàng",
            )
            AliasesEditorCard(
                productName = state.name,
                aliases = state.aliases,
                onAddAliases = viewModel::addAliases,
                onRemoveAlias = viewModel::removeAlias,
            )
            val hasLocationImage = remember(state.id, pendingLocationImageBytes, imageVersion) {
                pendingLocationImageBytes != null || ProductImageStore.hasLocationImage(context, state.id)
            }
            HitasCard {
                Text("Vị trí trong tiệm", style = MaterialTheme.typography.titleMedium, color = HitasColors.Ink)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = state.location,
                    onValueChange = viewModel::setLocation,
                    label = { Text("Vị trí (kệ, tủ, góc)") },
                    placeholder = { Text("Kệ A2, Tủ 3, Góc phải", color = HitasColors.InkMuted) },
                    singleLine = true,
                    shape = GlassTokens.InputShape,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                if (hasLocationImage) {
                    LocationPhotoPreview(
                        productId = state.id,
                        previewBytes = pendingLocationImageBytes,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp),
                        onClick = { bmp -> enlargedBitmap = bmp },
                    )
                    Spacer(Modifier.height(8.dp))
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedPillButton(
                        text = if (hasLocationImage) "Đổi ảnh vị trí" else "Thêm ảnh vị trí",
                        onClick = { photoPickerTarget = EditPhotoTarget.LOCATION },
                    )
                    if (hasLocationImage) {
                        TextButton(
                            onClick = {
                                pendingLocationImageBytes = null
                                viewModel.setLocationImageKey("")
                                if (state.id.isNotBlank()) {
                                    ProductImageStore.deleteLocationImage(context, state.id)
                                }
                            },
                        ) {
                            Text(
                                text = "Xóa ảnh",
                                color = HitasColors.Danger,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            HitasCard {
                Text("Đơn vị quy đổi", style = MaterialTheme.typography.titleMedium.copy(color = HitasColors.Accent))
                Text("Thiết lập cách bán theo cái, hộp, cuộn...", style = MaterialTheme.typography.bodySmall, color = HitasColors.InkMuted)
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = unitName,
                            onValueChange = { unitName = it },
                            label = { Text("Tên đơn vị") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1.4f),
                        )
                        OutlinedTextField(
                            value = unitFactor,
                            onValueChange = { unitFactor = it.filter(Char::isDigit) },
                            label = { Text("Hệ số ĐVT") },
                            placeholder = { Text("1", color = HitasColors.InkMuted) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(0.8f),
                        )
                    }
                    val baseUnitName = state.units.firstOrNull { it.factor == 1L }?.name ?: "đơn vị nhỏ nhất"
                    val previewFactor = unitFactor.trim().toLongOrNull()?.takeIf { it >= 1L } ?: 1L
                    if (unitName.isNotBlank()) {
                        Text(
                            text = "1 ${unitName.trim()} = $previewFactor $baseUnitName",
                            style = MaterialTheme.typography.bodySmall,
                            color = HitasColors.Accent,
                        )
                    }
                    OutlinedPillButton(
                        text = "Thêm đơn vị",
                        onClick = {
                            val f = unitFactor.trim().toLongOrNull() ?: 0L
                            if (unitName.isNotBlank() && f >= 1L) {
                                viewModel.addUnit(unitName, f)
                                unitName = ""
                                unitFactor = "1"
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(8.dp))
                val baseName = state.units.firstOrNull { it.factor == 1L }?.name ?: "đơn vị gốc"
                state.units.forEach { u ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val unitFormula = if (u.factor > 1L) "1 ${u.name} = ${u.factor} $baseName" else "${u.name} (đơn vị nhỏ nhất)"
                        Text(unitFormula, style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            FilterChip(
                                text = "ĐV nhập",
                                selected = state.purchaseUnitId == u.id,
                                onClick = { viewModel.setPurchaseUnit(u.id) },
                                isGlass = true,
                            )
                            TextButton(onClick = { viewModel.removeUnit(u.id) }) {
                                Text("Xóa", color = HitasColors.Danger)
                            }
                        }
                    }
                }
            }

            if (state.units.isNotEmpty()) {
                val activeUnit = state.units.find { it.id == selectedUnitId } ?: state.units.first()
                HitasCard {
                    Text("Bảng giá", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        state.units.forEach { u ->
                            FilterChip(
                                text = u.name,
                                selected = activeUnit.id == u.id,
                                onClick = { selectedUnitId = u.id },
                                isGlass = false,
                            )
                        }
                    }
                    Text("Cách tính", style = MaterialTheme.typography.labelLarge, color = HitasColors.InkMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            text = "Cố định (đ)",
                            selected = selectedKind == PriceKind.FIXED,
                            onClick = {
                                if (selectedKind != PriceKind.FIXED) {
                                    selectedKind = PriceKind.FIXED
                                    priceValue = ""
                                }
                            },
                            isGlass = false,
                        )
                        FilterChip(
                            text = "Theo % lời",
                            selected = selectedKind == PriceKind.MARKUP_BP,
                            onClick = {
                                if (selectedKind != PriceKind.MARKUP_BP) {
                                    selectedKind = PriceKind.MARKUP_BP
                                    priceValue = ""
                                }
                            },
                            isGlass = false,
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (selectedKind == PriceKind.FIXED) "Giá bán (đ)" else "Phần trăm lời (%)",
                            style = MaterialTheme.typography.labelLarge,
                            color = HitasColors.Ink,
                        )
                        val parsedVal = if (selectedKind == PriceKind.FIXED) {
                            priceValue.trim().toLongOrNull()?.takeIf { it > 0L }
                        } else {
                            MarkupPercentMath.percentToBasisPoints(priceValue)
                        }
                        val inlinePriceError = if (priceValue.isNotEmpty() && parsedVal == null) {
                            "Giá trị phải lớn hơn 0"
                        } else {
                            null
                        }
                        OutlinedTextField(
                            value = priceValue,
                            onValueChange = { raw ->
                                priceValue = if (selectedKind == PriceKind.FIXED) {
                                    raw.filter(Char::isDigit)
                                } else {
                                    MarkupPercentMath.sanitizePercentInput(raw)
                                }
                            },
                            placeholder = {
                                Text(
                                    text = if (selectedKind == PriceKind.FIXED) "250.000" else "25",
                                    color = HitasColors.InkMuted,
                                )
                            },
                            isError = inlinePriceError != null,
                            supportingText = inlinePriceError?.let { msg -> { Text(msg, color = HitasColors.Danger) } },
                            visualTransformation = if (selectedKind == PriceKind.FIXED) VndVisualTransformation else androidx.compose.ui.text.input.VisualTransformation.None,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = if (selectedKind == PriceKind.FIXED) KeyboardType.Number else KeyboardType.Decimal,
                            ),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedPillButton(
                            text = "Đặt giá bán",
                            onClick = {
                                val v = if (selectedKind == PriceKind.FIXED) {
                                    priceValue.trim().toLongOrNull() ?: 0L
                                } else {
                                    MarkupPercentMath.percentToBasisPoints(priceValue) ?: 0L
                                }
                                if (v > 0L) {
                                    viewModel.setPrice(activeUnit.id, PriceTier.RETAIL, selectedKind, v)
                                    priceValue = ""
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    state.prices
                        .groupBy { it.unitId }
                        .values
                        .map { list -> list.firstOrNull { it.tier == PriceTier.RETAIL } ?: list.first() }
                        .forEach { r ->
                            val uName = state.units.find { it.id == r.unitId }?.name ?: r.unitId
                            val preview = viewModel.previewPrice(r.unitId, r.tier)
                            val label = if (r.kind == PriceKind.FIXED) {
                                "${VndFormat.format(r.value)} đ"
                            } else {
                                "+${MarkupPercentMath.formatBasisPoints(r.value)}%"
                            }
                            Text(
                                text = "$uName: $label" +
                                    (preview?.let { " (≈ ${VndFormat.format(it)} đ)" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                }
            }

            state.error?.let { HitasAlertBanner(text = it) }
            HitasPrimaryButton(
                text = "Lưu hàng",
                onClick = {
                    scope.launch {
                        val isNew = state.id.isBlank()
                        val res = viewModel.save()
                        if (res is SaveResult.Saved) {
                            val bytes = pendingImageBytes
                            if (bytes != null && res.id.isNotBlank()) {
                                ProductImageStore.saveCustomImage(context, res.id, bytes)
                                pendingImageBytes = null
                            }
                            val locBytes = pendingLocationImageBytes
                            if (locBytes != null && res.id.isNotBlank()) {
                                ProductImageStore.saveLocationImage(context, res.id, locBytes)
                                pendingLocationImageBytes = null
                            }
                            val displayName = state.name.trim().ifBlank { "mới" }
                            AppNotificationBus.post(
                                if (isNew) "Đã thêm sản phẩm \"$displayName\""
                                else "Đã cập nhật sản phẩm \"$displayName\""
                            )
                            onSaved()
                        } else if (res is SaveResult.Invalid) {
                            AppNotificationBus.post(res.reason)
                        } else {
                            AppNotificationBus.post("Vui lòng nhập tên sản phẩm")
                        }
                    }
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AliasesEditorCard(
    productName: String,
    aliases: List<String>,
    onAddAliases: (String) -> Unit,
    onRemoveAlias: (String) -> Unit,
) {
    var input by remember { mutableStateOf("") }
    val suggestions = remember(productName, aliases) {
        AliasGenerator.suggest(productName, aliases)
    }

    HitasCard {
        Text(
            text = "Tên gọi khác (viết tắt / tên nhà cung cấp)",
            style = MaterialTheme.typography.titleMedium,
            color = HitasColors.Ink,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Dùng để tự nhận diện khi quét phiếu viết tay hoặc hóa đơn đổi tên.",
            style = MaterialTheme.typography.bodySmall,
            color = HitasColors.InkMuted,
        )
        if (aliases.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                aliases.forEach { alias ->
                    Surface(
                        shape = CircleShape,
                        color = HitasColors.AccentTint,
                        onClick = { onRemoveAlias(alias) },
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = alias,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = HitasColors.OnAccentTint,
                                    fontWeight = FontWeight.Medium,
                                ),
                            )
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Xóa $alias",
                                tint = HitasColors.OnAccentTint,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("bk điện, băng keo nano...", color = HitasColors.InkMuted) },
                singleLine = true,
                shape = GlassTokens.InputShape,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (input.isNotBlank()) {
                            onAddAliases(input)
                            input = ""
                        }
                    },
                ),
                modifier = Modifier.weight(1f),
            )
            val canAdd = input.isNotBlank()
            Surface(
                shape = CircleShape,
                color = if (canAdd) HitasColors.Accent else HitasColors.SurfaceMuted,
                onClick = {
                    if (canAdd) {
                        onAddAliases(input)
                        input = ""
                    }
                },
                enabled = canAdd,
                modifier = Modifier.height(48.dp),
            ) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Thêm",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = if (canAdd) androidx.compose.ui.graphics.Color.White else HitasColors.InkMuted,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
        if (suggestions.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Gợi ý viết tắt (chạm để thêm):",
                style = MaterialTheme.typography.bodySmall,
                color = HitasColors.InkMuted,
            )
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                suggestions.forEach { sug ->
                    Surface(
                        shape = CircleShape,
                        color = HitasColors.SurfaceMuted,
                        onClick = { onAddAliases(sug) },
                    ) {
                        Text(
                            text = "+ $sug",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = HitasColors.Accent,
                                fontWeight = FontWeight.Medium,
                            ),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }
        }
    }
}
