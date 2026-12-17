package com.example.salemanager.feature.catalog

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.salemanager.core.AppNotificationBus
import com.example.salemanager.domain.catalog.DefaultCategories
import com.example.salemanager.domain.catalog.UnitTemplate
import com.example.salemanager.ui.components.CategorySelector
import com.example.salemanager.ui.components.FilterChip
import com.example.salemanager.ui.components.FullScreenImageDialog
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
import com.example.salemanager.ui.theme.GlassTokens
import com.example.salemanager.ui.theme.HitasColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class QuickAddPhotoTarget { PRODUCT, LOCATION }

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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingImageBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingLocationImageBytes by remember { mutableStateOf<ByteArray?>(null) }
    var photoPickerTarget by remember { mutableStateOf<QuickAddPhotoTarget?>(null) }
    var activeCaptureTarget by remember { mutableStateOf<QuickAddPhotoTarget?>(null) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var enlargedBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    val pickImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        val target = activeCaptureTarget ?: QuickAddPhotoTarget.PRODUCT
        activeCaptureTarget = null
        if (uri != null) {
            scope.launch {
                val maxEdge = if (target == QuickAddPhotoTarget.PRODUCT) 512 else 1024
                val bytes = withContext(Dispatchers.IO) {
                    PhotoCaptureHelper.decodeAndEncodeJpeg(context, uri, maxEdge = maxEdge, quality = 82)
                }
                if (bytes != null) {
                    if (target == QuickAddPhotoTarget.PRODUCT) {
                        pendingImageBytes = bytes
                    } else {
                        pendingLocationImageBytes = bytes
                    }
                }
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { ok: Boolean ->
        val uri = pendingCameraUri
        val file = pendingCameraFile
        val target = activeCaptureTarget ?: QuickAddPhotoTarget.PRODUCT
        pendingCameraUri = null
        pendingCameraFile = null
        activeCaptureTarget = null
        if (ok && uri != null) {
            scope.launch {
                try {
                    val maxEdge = if (target == QuickAddPhotoTarget.PRODUCT) 512 else 1024
                    val bytes = withContext(Dispatchers.IO) {
                        PhotoCaptureHelper.decodeAndEncodeJpeg(context, uri, maxEdge = maxEdge, quality = 82)
                    }
                    if (bytes != null) {
                        if (target == QuickAddPhotoTarget.PRODUCT) {
                            pendingImageBytes = bytes
                        } else {
                            pendingLocationImageBytes = bytes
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
            title = if (target == QuickAddPhotoTarget.PRODUCT) "Ảnh sản phẩm" else "Ảnh vị trí trong tiệm",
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

        HitasCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ProductThumbnail(
                    productId = "",
                    name = state.name.ifBlank { "Hàng" },
                    category = state.category,
                    previewBytes = pendingImageBytes,
                    size = 56.dp,
                    cornerRadius = GlassTokens.InnerCardCorner,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Ảnh minh họa", style = MaterialTheme.typography.labelLarge, color = HitasColors.Ink)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedPillButton(
                            text = if (pendingImageBytes == null) "Thêm ảnh" else "Đổi ảnh",
                            onClick = { photoPickerTarget = QuickAddPhotoTarget.PRODUCT },
                        )
                        if (pendingImageBytes != null) {
                            TextButton(onClick = { pendingImageBytes = null }) {
                                Text("Xóa", color = HitasColors.Danger)
                            }
                        }
                    }
                }
            }
        }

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

        val secondaryUnit = state.units.filter { it.factor > 1L }.maxByOrNull { it.factor }
        val refUnit = secondaryUnit?.let { sec ->
            state.units.filter { it.factor < sec.factor }.maxByOrNull { it.factor }
        }
        if (secondaryUnit != null && refUnit != null) {
            val refMultiplier = refUnit.factor.coerceAtLeast(1L)
            val initialRatio = (secondaryUnit.factor / refMultiplier).coerceAtLeast(1L)
            var factorText by remember(secondaryUnit.id, initialRatio) {
                mutableStateOf(initialRatio.toString())
            }
            OutlinedTextField(
                value = factorText,
                onValueChange = { raw ->
                    val digits = raw.filter(Char::isDigit)
                    factorText = digits
                    digits.toLongOrNull()?.takeIf { it >= 1L }?.let { ratio ->
                        viewModel.updateUnitFactor(secondaryUnit.id, ratio * refMultiplier)
                    }
                },
                label = { Text("Hệ số đơn vị tính (1 ${secondaryUnit.name} = ? ${refUnit.name})") },
                supportingText = {
                    val previewRatio = factorText.toLongOrNull()?.takeIf { it >= 1L } ?: initialRatio
                    Text(
                        text = "1 ${secondaryUnit.name} = $previewRatio ${refUnit.name}",
                        color = HitasColors.Accent,
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        OutlinedTextField(
            value = state.location,
            onValueChange = viewModel::setLocation,
            label = { Text("Vị trí trong tiệm") },
            placeholder = { Text("Kệ A2", color = HitasColors.InkMuted) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        HitasCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Ảnh vị trí trong tiệm", style = MaterialTheme.typography.labelLarge, color = HitasColors.Ink)
                if (pendingLocationImageBytes != null) {
                    LocationPhotoPreview(
                        productId = "",
                        previewBytes = pendingLocationImageBytes,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp),
                        onClick = { bmp -> enlargedBitmap = bmp },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedPillButton(
                        text = if (pendingLocationImageBytes == null) "Thêm ảnh vị trí" else "Đổi ảnh vị trí",
                        onClick = { photoPickerTarget = QuickAddPhotoTarget.LOCATION },
                    )
                    if (pendingLocationImageBytes != null) {
                        TextButton(onClick = { pendingLocationImageBytes = null }) {
                            Text("Xóa", color = HitasColors.Danger)
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Giá bán / $priceUnitName (đ)",
                style = MaterialTheme.typography.labelLarge,
                color = HitasColors.Ink,
            )
            OutlinedTextField(
                value = state.retailPriceText,
                onValueChange = { viewModel.setRetailPrice(it.filter(Char::isDigit)) },
                placeholder = { Text("25.000", color = HitasColors.InkMuted) },
                isError = state.priceError != null,
                supportingText = state.priceError?.let { msg -> { Text(msg, color = HitasColors.Danger) } },
                visualTransformation = VndVisualTransformation,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("quick_add_price"),
            )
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
                    if (res is SaveResult.Saved) {
                        val bytes = pendingImageBytes
                        if (bytes != null && res.id.isNotBlank()) {
                            ProductImageStore.saveCustomImage(context, res.id, bytes)
                        }
                        val locBytes = pendingLocationImageBytes
                        if (locBytes != null && res.id.isNotBlank()) {
                            ProductImageStore.saveLocationImage(context, res.id, locBytes)
                        }
                        AppNotificationBus.post("Đã thêm nhanh sản phẩm \"${state.name.trim()}\"")
                        onSaved(res.id)
                    } else if (res is SaveResult.Invalid) {
                        AppNotificationBus.post(res.reason)
                    } else {
                        AppNotificationBus.post("Vui lòng nhập tên sản phẩm")
                    }
                }
            },
            modifier = Modifier.testTag("quick_add_save"),
        )
        Spacer(Modifier.height(12.dp))
    }
}
