package com.example.hitasshop.feature.catalog

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.hitasshop.domain.VndFormat
import com.example.hitasshop.domain.catalog.DefaultCategories
import com.example.hitasshop.domain.catalog.UnitTemplate
import com.example.hitasshop.domain.model.PriceKind
import com.example.hitasshop.domain.model.PriceTier
import com.example.hitasshop.ui.components.CategorySelector
import com.example.hitasshop.ui.components.FilterChip
import com.example.hitasshop.ui.components.GlassCircleButton
import com.example.hitasshop.ui.components.HitasAlertBanner
import com.example.hitasshop.ui.components.HitasCard
import com.example.hitasshop.ui.components.HitasPrimaryButton
import com.example.hitasshop.ui.components.OutlinedPillButton
import com.example.hitasshop.ui.components.PhotoCaptureHelper
import com.example.hitasshop.ui.components.ProductImageStore
import com.example.hitasshop.ui.components.ProductThumbnail
import com.example.hitasshop.ui.components.VndVisualTransformation
import com.example.hitasshop.ui.components.liquidGlassBackdrop
import com.example.hitasshop.ui.theme.HitasColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

    val pickImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val bytes = withContext(Dispatchers.IO) {
                    PhotoCaptureHelper.decodeAndEncodeJpeg(context, uri, maxEdge = 512, quality = 82)
                }
                if (bytes != null) {
                    if (state.id.isNotBlank()) {
                        ProductImageStore.saveCustomImage(context, state.id, bytes)
                        pendingImageBytes = null
                    } else {
                        pendingImageBytes = bytes
                    }
                }
            }
        }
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
                        cornerRadius = 16.dp,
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
                                text = "Chọn ảnh",
                                onClick = { pickImageLauncher.launch("image/*") },
                            )
                            if (hasCustomImage) {
                                TextButton(
                                    onClick = {
                                        pendingImageBytes = null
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
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            CategorySelector(
                selected = state.category.ifBlank { DefaultCategories.DEFAULT },
                onSelect = viewModel::setCategory,
                label = "Danh mục hàng",
            )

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
                state.units.forEach { u ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${u.name} (×${u.factor})", style = MaterialTheme.typography.bodyMedium)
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
                            onClick = { selectedKind = PriceKind.FIXED },
                            isGlass = false,
                        )
                        FilterChip(
                            text = "Lời (bp, 2500=25%)",
                            selected = selectedKind == PriceKind.MARKUP_BP,
                            onClick = { selectedKind = PriceKind.MARKUP_BP },
                            isGlass = false,
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (selectedKind == PriceKind.FIXED) "Giá bán (đ)" else "Phần trăm lời (bp)",
                            style = MaterialTheme.typography.labelLarge,
                            color = HitasColors.Ink,
                        )
                        val parsedVal = priceValue.trim().toLongOrNull()
                        val inlinePriceError = if (priceValue.isNotEmpty() && (parsedVal == null || parsedVal <= 0L)) {
                            "Giá trị phải lớn hơn 0"
                        } else {
                            null
                        }
                        OutlinedTextField(
                            value = priceValue,
                            onValueChange = { priceValue = it.filter(Char::isDigit) },
                            placeholder = {
                                Text(
                                    text = if (selectedKind == PriceKind.FIXED) "250.000" else "2500",
                                    color = HitasColors.InkMuted,
                                )
                            },
                            isError = inlinePriceError != null,
                            supportingText = inlinePriceError?.let { msg -> { Text(msg, color = HitasColors.Danger) } },
                            visualTransformation = if (selectedKind == PriceKind.FIXED) VndVisualTransformation else androidx.compose.ui.text.input.VisualTransformation.None,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedPillButton(
                            text = "Đặt giá bán",
                            onClick = {
                                val v = priceValue.trim().toLongOrNull() ?: 0L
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
                            val label = if (r.kind == PriceKind.FIXED) "${VndFormat.format(r.value)} đ" else "+${r.value / 100.0}%"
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
                        val res = viewModel.save()
                        if (res is SaveResult.Saved) {
                            val bytes = pendingImageBytes
                            if (bytes != null && res.id.isNotBlank()) {
                                ProductImageStore.saveCustomImage(context, res.id, bytes)
                                pendingImageBytes = null
                            }
                            onSaved()
                        }
                    }
                },
            )
        }
    }
}
