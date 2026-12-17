package com.example.salemanager.feature.sale

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.window.Dialog
import com.example.salemanager.domain.SaleOutcome
import com.example.salemanager.domain.SaleWarning
import com.example.salemanager.domain.VndFormat
import com.example.salemanager.feature.settings.BankSettingsPrefs
import com.example.salemanager.feature.settings.LocalOpenSettings
import com.example.salemanager.ui.components.ActionTone
import com.example.salemanager.ui.components.ConfirmActionDialog
import com.example.salemanager.ui.components.CreditSaleDialog
import com.example.salemanager.ui.components.HitasAlertBanner
import com.example.salemanager.ui.components.HitasCard
import com.example.salemanager.ui.components.HitasPrimaryButton
import com.example.salemanager.ui.components.HitasSnackbarHost
import com.example.salemanager.ui.components.PaymentMethodDialog
import com.example.salemanager.ui.components.ProductThumbnail
import com.example.salemanager.ui.components.SwipeDeleteRow
import com.example.salemanager.ui.components.TransferQrDialog
import com.example.salemanager.ui.components.VndVisualTransformation
import com.example.salemanager.ui.components.showUndoSnackbar
import com.example.salemanager.ui.components.tealGradientSurface
import com.example.salemanager.ui.theme.GlassTokens
import com.example.salemanager.ui.theme.HitasColors
import com.example.salemanager.ui.theme.TabularNumberStyle
import kotlinx.coroutines.launch
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartSheet(
    state: SaleUiState,
    onPrice: (Int, Long?) -> Unit,
    onStep: (Int, Int) -> Unit,
    onPaid: (String) -> Unit,
    onCredit: (Boolean) -> Unit,
    onSubmit: () -> Unit,
    onClose: () -> Unit,
    onSubmitWithDetails: ((customerName: String, isCredit: Boolean, prepayment: Long?) -> Unit)? = null,
    onOpenSettings: () -> Unit = LocalOpenSettings.current,
    onRemoveLine: (Int) -> Unit = {},
    onRestoreLine: (SaleUiLine) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var editingPriceIndex by remember { mutableStateOf<Int?>(null) }
    var overrideText by remember { mutableStateOf("") }
    var showPaymentDialog by remember { mutableStateOf(false) }
    var showTransferQr by remember { mutableStateOf(false) }
    var showCreditDialog by remember { mutableStateOf(false) }
    var customerNameInput by remember(state.selectedCustomerId) {
        mutableStateOf(state.customers.find { it.id == state.selectedCustomerId }?.name.orEmpty())
    }
    var confirmDeleteLine by remember { mutableStateOf<Pair<Int, SaleUiLine>?>(null) }

    val belowCostIds = (state.preview as? SaleOutcome.Ok)
        ?.warnings
        ?.filterIsInstance<SaleWarning.BelowCost>()
        ?.map { it.productId }
        ?.toSet()
        .orEmpty()
    val productMap = remember(state.products) { state.products.associateBy { it.id } }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Thanh toán hóa đơn (${state.lineCount} dòng)",
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                itemsIndexed(state.lines) { idx, line ->
                    val belowCost = line.productId in belowCostIds
                    val prod = productMap[line.productId]
                    SwipeDeleteRow(
                        onRequestDelete = { confirmDeleteLine = idx to line },
                    ) {
                        HitasCard(contentPadding = PaddingValues(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ProductThumbnail(
                                    productId = line.productId,
                                    name = line.productName,
                                    category = prod?.category.orEmpty(),
                                    aliases = prod?.aliases.orEmpty(),
                                    size = 60.dp,
                                    cornerRadius = GlassTokens.InnerCardCorner,
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = line.productName,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = HitasColors.Ink,
                                        ),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${VndFormat.format(line.lineTotal)}đ",
                                        style = TabularNumberStyle.copy(
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (belowCost) HitasColors.Warning else HitasColors.Ink,
                                        ),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(GlassTokens.ControlShape)
                                            .background(HitasColors.AccentTint)
                                            .border(0.5.dp, HitasColors.Accent, GlassTokens.ControlShape)
                                            .clickable {
                                                editingPriceIndex = idx
                                                overrideText = line.unitPrice.toString()
                                            }
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = "${VndFormat.format(line.unitPrice)}đ/${line.unitName}",
                                            style = TabularNumberStyle.copy(
                                                fontSize = 11.sp,
                                                color = HitasColors.Ink,
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    SheetStepButton("−", "Giảm ${line.productName}", isAccent = false) { onStep(idx, -1) }
                                    Text(
                                        text = formatSheetQty(line.qtyBase, line.factor),
                                        style = TabularNumberStyle.copy(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 3.dp),
                                    )
                                    SheetStepButton("+", "Tăng ${line.productName}", isAccent = true) { onStep(idx, +1) }
                                    IconButton(
                                        onClick = { onRemoveLine(idx) },
                                        modifier = Modifier
                                            .size(28.dp)
                                            .testTag("cart_remove_$idx"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Xóa ${line.productName}",
                                            tint = HitasColors.Danger,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                            if (line.factor > 1L) {
                                val baseUnitName = prod?.units?.firstOrNull { it.factor == 1L }?.name
                                    ?: "đơn vị gốc"
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "1 ${line.unitName} = ${line.factor} $baseUnitName",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                    color = HitasColors.InkMuted,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (belowCost) {
                                Spacer(Modifier.height(4.dp))
                                Surface(
                                    shape = GlassTokens.ControlShape,
                                    color = HitasColors.WarningTint,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "Giá thấp hơn giá vốn. Vẫn bán được.",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontSize = 11.sp,
                                            color = HitasColors.OnWarningTint,
                                            fontWeight = FontWeight.Medium,
                                        ),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Text(
                text = "Chạm vào đơn giá để sửa · Bấm × hoặc gạt trái để xóa",
                style = MaterialTheme.typography.bodySmall,
                color = HitasColors.Ink,
            )

            OutlinedTextField(
                value = customerNameInput,
                onValueChange = { customerNameInput = it },
                label = { Text("Tên khách hàng") },
                placeholder = { Text("Khách lẻ (mặc định nếu để trống)", color = HitasColors.InkMuted) },
                singleLine = true,
                shape = GlassTokens.InputShape,
                modifier = Modifier.fillMaxWidth(),
            )

            if (state.preview is SaleOutcome.Rejected) {
                HitasAlertBanner(text = SaleErrorText.of(state.preview.error, productMap))
            }
            state.error?.let { HitasAlertBanner(text = it) }

            HitasPrimaryButton(
                text = "Bán · ${VndFormat.format(state.total)} đ",
                enabled = state.preview is SaleOutcome.Ok,
                onClick = { showPaymentDialog = true },
                modifier = Modifier
                    .testTag("submit_sale")
                    .padding(bottom = 12.dp),
            )
        }
        HitasSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 6.dp, start = 16.dp, end = 16.dp),
        )
        }
    }

    if (showPaymentDialog) {
        PaymentMethodDialog(
            total = state.total,
            onCashConfirm = {
                showPaymentDialog = false
                onSubmitWithDetails?.invoke(customerNameInput, false, null) ?: onSubmit()
            },
            onTransferClick = {
                showPaymentDialog = false
                showTransferQr = true
            },
            onCreditClick = {
                showPaymentDialog = false
                showCreditDialog = true
            },
            onDismiss = { showPaymentDialog = false },
        )
    }

    if (showCreditDialog) {
        CreditSaleDialog(
            total = state.total,
            initialCustomerName = customerNameInput,
            customers = state.customers,
            onConfirm = { finalName, prepayment ->
                showCreditDialog = false
                customerNameInput = finalName
                onSubmitWithDetails?.invoke(finalName, true, prepayment) ?: onSubmit()
            },
            onDismiss = { showCreditDialog = false },
        )
    }

    if (showTransferQr) {
        val bankInfo = remember(showTransferQr) { BankSettingsPrefs.load(context) }
        TransferQrDialog(
            bank = bankInfo,
            total = state.total,
            note = "Thanh toan Sale Manager",
            onOpenSettings = {
                showTransferQr = false
                onClose()
                onOpenSettings()
            },
            onConfirmPaid = {
                showTransferQr = false
                onSubmitWithDetails?.invoke(customerNameInput, false, null) ?: onSubmit()
            },
            onDismiss = { showTransferQr = false },
        )
    }

    confirmDeleteLine?.let { (idx, line) ->
        ConfirmActionDialog(
            title = "Xóa món hàng khỏi giỏ?",
            message = "Xóa \"${line.productName}\" khỏi hóa đơn này? Bạn có 5 giây để hoàn tác.",
            confirmLabel = "Xóa món",
            tone = ActionTone.DELETE,
            onConfirm = {
                confirmDeleteLine = null
                onRemoveLine(idx)
                scope.launch {
                    showUndoSnackbar(
                        snackbarHostState = snackbarHostState,
                        message = "Đã xóa \"${line.productName}\"",
                        onUndo = { onRestoreLine(line) },
                    )
                }
            },
            onDismiss = { confirmDeleteLine = null },
        )
    }

    editingPriceIndex?.let { idx ->
        val line = state.lines.getOrNull(idx)
        val parsed = overrideText.trim().toLongOrNull()
        val priceError = when {
            overrideText.isBlank() -> "Nhập đơn giá bán"
            parsed == null || parsed <= 0L -> "Đơn giá phải lớn hơn 0"
            else -> null
        }
        Dialog(onDismissRequest = { editingPriceIndex = null }) {
            Surface(
                shape = RoundedCornerShape(GlassTokens.DialogCorner),
                color = HitasColors.Surface,
                border = BorderStroke(0.5.dp, HitasColors.Border),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 360.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Điều chỉnh giá bán",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = HitasColors.Ink,
                        ),
                    )
                    if (line != null) {
                        Text(
                            text = line.productName,
                            style = MaterialTheme.typography.bodySmall,
                            color = HitasColors.InkMuted,
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Đơn giá mới (đ)",
                            style = MaterialTheme.typography.labelLarge,
                            color = HitasColors.Ink,
                        )
                        OutlinedTextField(
                            value = overrideText,
                            onValueChange = { overrideText = it.filter(Char::isDigit) },
                            placeholder = { Text("250.000", color = HitasColors.InkMuted) },
                            isError = priceError != null,
                            supportingText = priceError?.let { msg ->
                                { Text(msg, color = HitasColors.Danger) }
                            },
                            visualTransformation = VndVisualTransformation,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = GlassTokens.InputShape,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            onClick = {
                                onPrice(idx, null)
                                editingPriceIndex = null
                            },
                            shape = CircleShape,
                            color = HitasColors.SurfaceMuted,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Về giá gốc",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = HitasColors.Ink,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .then(
                                    if (priceError == null) {
                                        Modifier.tealGradientSurface(shape = CircleShape, shadowElevation = 6.dp)
                                    } else {
                                        Modifier
                                            .clip(CircleShape)
                                            .background(HitasColors.SurfaceSubtle)
                                    },
                                )
                                .clickable(enabled = priceError == null) {
                                    if (parsed != null && parsed > 0L) {
                                        onPrice(idx, parsed)
                                        editingPriceIndex = null
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Áp dụng",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = if (priceError == null) HitasColors.OnAccent else HitasColors.InkMuted,
                                    fontWeight = FontWeight.Bold,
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
}

@Composable
private fun SheetStepButton(
    symbol: String,
    description: String,
    isAccent: Boolean = false,
    onClick: () -> Unit,
) {
    val btnShape = GlassTokens.ControlShape
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(btnShape)
            .clickable(role = Role.Button, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .then(
                    if (isAccent) {
                        Modifier.tealGradientSurface(shape = btnShape, shadowElevation = 3.dp)
                    } else {
                        Modifier
                            .clip(btnShape)
                            .background(HitasColors.SurfaceMuted)
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = symbol,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isAccent) HitasColors.OnAccent else HitasColors.Ink,
                ),
            )
        }
    }
}

private fun formatSheetQty(qtyBase: Long, factor: Long): String =
    if (factor > 0L && qtyBase % factor == 0L) {
        (qtyBase / factor).toString()
    } else {
        BigDecimal.valueOf(qtyBase)
            .divide(BigDecimal.valueOf(factor.coerceAtLeast(1L)))
            .stripTrailingZeros()
            .toPlainString()
            .replace('.', ',')
    }
