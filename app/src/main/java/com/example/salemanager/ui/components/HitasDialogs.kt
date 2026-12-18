package com.example.salemanager.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.salemanager.domain.QrCodeEncoder
import com.example.salemanager.domain.TextFold
import com.example.salemanager.domain.VietQr
import com.example.salemanager.domain.VndFormat
import com.example.salemanager.domain.model.Customer
import com.example.salemanager.feature.settings.BankAccountInfo
import com.example.salemanager.ui.theme.AppThemeStyle
import com.example.salemanager.ui.theme.GlassTokens
import com.example.salemanager.ui.theme.HitasColors
import com.example.salemanager.ui.theme.LocalAppThemeStyle
import com.example.salemanager.ui.theme.TabularNumberStyle

enum class ActionTone {
    /** Semantic green confirm button for payments / checkout. */
    PAYMENT,

    /** Semantic red confirm button for delete / destructive actions. */
    DELETE,

    /** Primary Cyan accent confirm button for general confirmations. */
    PRIMARY,
}

@Composable
fun GlassDialogContainer(
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit,
) {
    val isLiquidGlass = LocalAppThemeStyle.current == AppThemeStyle.LIQUID_GLASS
    val shape = RoundedCornerShape(GlassTokens.DialogCorner)
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = shape,
                color = if (isLiquidGlass) HitasColors.GlassOpaqueSurface else HitasColors.Surface,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isLiquidGlass) HitasColors.GlassBorder else HitasColors.FlatBorder,
                ),
                shadowElevation = 16.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun GlassActionButton(
    text: String,
    baseColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    HitasTintedButton(
        text = text,
        tintColor = baseColor,
        onClick = onClick,
        modifier = modifier,
        height = 50.dp,
    )
}

@Composable
fun ConfirmActionDialog(
    title: String,
    message: String,
    confirmLabel: String,
    tone: ActionTone,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    cancelLabel: String = "Hủy",
) {
    val confirmBg = when (tone) {
        ActionTone.PAYMENT -> HitasColors.Positive
        ActionTone.DELETE -> HitasColors.Danger
        ActionTone.PRIMARY -> HitasColors.Accent
    }
    GlassDialogContainer(onDismissRequest = onDismiss) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(
                color = HitasColors.Ink,
                fontWeight = FontWeight.Bold,
            ),
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium.copy(color = HitasColors.Ink),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedPillButton(
                text = cancelLabel,
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
            )
            GlassActionButton(
                text = confirmLabel,
                baseColor = confirmBg,
                onClick = onConfirm,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
fun PaymentMethodDialog(
    total: Long,
    onCashConfirm: () -> Unit,
    onTransferClick: () -> Unit,
    onCreditClick: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    GlassDialogContainer(onDismissRequest = onDismiss) {
        Text(
            text = "Xác nhận thanh toán",
            style = MaterialTheme.typography.titleLarge.copy(
                color = HitasColors.Ink,
                fontWeight = FontWeight.Bold,
            ),
        )
        Text(
            text = "Chọn hình thức thanh toán cho hóa đơn này:",
            style = MaterialTheme.typography.bodyMedium.copy(color = HitasColors.Ink),
        )
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = GlassTokens.InnerCardShape,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Tổng thanh toán",
                    style = MaterialTheme.typography.bodyMedium.copy(color = HitasColors.Ink),
                )
                Text(
                    text = "${VndFormat.format(total)} đ",
                    style = TabularNumberStyle.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = HitasColors.Ink,
                    ),
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlassActionButton(
                    text = "Tiền mặt",
                    baseColor = HitasColors.Positive,
                    onClick = onCashConfirm,
                    modifier = Modifier.weight(1f),
                )
                GlassActionButton(
                    text = "Mã QR",
                    baseColor = HitasColors.Accent,
                    onClick = onTransferClick,
                    modifier = Modifier.weight(1f),
                )
            }
            GlassActionButton(
                text = "Ghi nợ",
                baseColor = HitasColors.Warning,
                onClick = onCreditClick,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onDismiss) {
                Text("Quay lại", color = HitasColors.Ink, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun CreditSaleDialog(
    total: Long,
    initialCustomerName: String,
    customers: List<Customer>,
    onConfirm: (customerName: String, prepayment: Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var customerName by remember { mutableStateOf(initialCustomerName) }
    var prepaymentText by remember { mutableStateOf("") }
    val prepayment = prepaymentText.toLongOrNull() ?: 0L
    val invalidPrepayment = prepayment > total
    val remainingDebt = (total - prepayment).coerceAtLeast(0L)

    val suggestions = remember(customerName, customers) {
        val folded = TextFold.fold(customerName)
        if (folded.isEmpty()) {
            customers.take(4)
        } else {
            customers.filter { TextFold.fold(it.name).contains(folded) }.take(4)
        }
    }

    GlassDialogContainer(onDismissRequest = onDismiss) {
        Text(
            text = "Ghi nợ hóa đơn",
            style = MaterialTheme.typography.titleLarge.copy(
                color = HitasColors.Ink,
                fontWeight = FontWeight.Bold,
            ),
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Tên khách hàng",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = HitasColors.Ink,
            )
            OutlinedTextField(
                value = customerName,
                onValueChange = { customerName = it },
                placeholder = { Text("Khách lẻ (mặc định nếu để trống)", color = HitasColors.InkMuted) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (suggestions.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                suggestions.forEach { c ->
                    FilterChip(
                        text = c.name,
                        selected = TextFold.fold(customerName) == TextFold.fold(c.name),
                        onClick = { customerName = c.name },
                        isGlass = false,
                    )
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Trả trước (đ) — có thể để trống",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = HitasColors.Ink,
            )
            OutlinedTextField(
                value = prepaymentText,
                onValueChange = { prepaymentText = it.filter(Char::isDigit) },
                placeholder = { Text("0", color = HitasColors.InkMuted) },
                isError = invalidPrepayment,
                supportingText = if (invalidPrepayment) {
                    { Text("Trả trước không được vượt quá tổng hóa đơn", color = HitasColors.Danger) }
                } else {
                    null
                },
                visualTransformation = VndVisualTransformation,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = GlassTokens.InnerCardShape,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Tổng hóa đơn", style = MaterialTheme.typography.bodySmall, color = HitasColors.InkMuted)
                    Text("${VndFormat.format(total)} đ", style = TabularNumberStyle.copy(color = HitasColors.Ink))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Trả trước", style = MaterialTheme.typography.bodySmall, color = HitasColors.InkMuted)
                    Text("${VndFormat.format(prepayment)} đ", style = TabularNumberStyle.copy(color = HitasColors.Positive))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Còn nợ lại",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = HitasColors.Ink,
                    )
                    Text(
                        text = "${VndFormat.format(remainingDebt)} đ",
                        style = TabularNumberStyle.copy(
                            fontWeight = FontWeight.Bold,
                            color = if (remainingDebt > 0L) HitasColors.Danger else HitasColors.Positive,
                        ),
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onDismiss) {
                Text("Hủy", color = HitasColors.Ink, fontWeight = FontWeight.SemiBold)
            }
            if (!invalidPrepayment) {
                GlassActionButton(
                    text = "Xác nhận ghi nợ",
                    baseColor = HitasColors.Warning,
                    onClick = { onConfirm(customerName.trim(), prepayment) },
                )
            }
        }
    }
}

@Composable
fun TransferQrDialog(
    bank: BankAccountInfo?,
    total: Long,
    note: String = "Thanh toan Sale Manager",
    onOpenSettings: () -> Unit,
    onConfirmPaid: () -> Unit,
    onDismiss: () -> Unit,
) {
    GlassDialogContainer(onDismissRequest = onDismiss) {
        Text(
            text = "Mã QR chuyển khoản",
            style = MaterialTheme.typography.titleLarge.copy(
                color = HitasColors.Ink,
                fontWeight = FontWeight.Bold,
            ),
        )
        if (bank == null || !bank.isConfigured) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Bạn chưa cài đặt tài khoản ngân hàng nhận tiền.",
                    style = MaterialTheme.typography.bodyMedium.copy(color = HitasColors.Ink),
                )
                Text(
                    text = "Vào Cài đặt để nhập ngân hàng và số tài khoản, sau đó mã QR sẽ tự động tạo sẵn đúng số tiền.",
                    style = MaterialTheme.typography.bodySmall.copy(color = HitasColors.InkMuted),
                )
                OutlinedPillButton(
                    text = "Mở Cài đặt ngân hàng",
                    onClick = {
                        onDismiss()
                        onOpenSettings()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            val matrix = remember(bank, total, note) {
                val payload = VietQr.buildPayload(
                    bankBin = bank.bankBin,
                    accountNumber = bank.accountNumber,
                    amount = total,
                    note = note,
                )
                QrCodeEncoder.encode(payload)
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                QrCodeView(matrix = matrix, size = 216.dp)
                Text(
                    text = "${VndFormat.format(total)} đ",
                    style = TabularNumberStyle.copy(
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = HitasColors.Ink,
                    ),
                )
                Text(
                    text = "${bank.bankShortName} · ${bank.accountNumber}",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = HitasColors.Ink,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    textAlign = TextAlign.Center,
                )
                if (bank.accountName.isNotBlank()) {
                    Text(
                        text = bank.accountName,
                        style = MaterialTheme.typography.bodySmall.copy(color = HitasColors.Ink),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .clip(CircleShape)
                    .background(HitasColors.SurfaceMuted)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Đóng",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = HitasColors.Ink,
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
            }
            GlassActionButton(
                text = "Đã nhận tiền",
                baseColor = HitasColors.Positive,
                onClick = onConfirmPaid,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
fun QrCodeView(
    matrix: Array<BooleanArray>,
    size: Dp = 200.dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(GlassTokens.InnerCardShape)
            .background(Color.White)
            .border(GlassTokens.OuterBorderWidth, HitasColors.Border, GlassTokens.InnerCardShape)
            .padding(12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size - 24.dp)) {
            val n = matrix.size
            if (n <= 0) return@Canvas
            val cell = this.size.width / n.toFloat()
            for (r in 0 until n) {
                val row = matrix[r]
                for (c in 0 until n) {
                    if (row[c]) {
                        drawRect(
                            color = Color.Black,
                            topLeft = Offset(c * cell, r * cell),
                            size = Size(cell + 0.4f, cell + 0.4f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ImageSourcePickerDialog(
    title: String,
    onTakePhoto: () -> Unit,
    onPickFromGallery: () -> Unit,
    onDismiss: () -> Unit,
) {
    GlassDialogContainer(onDismissRequest = onDismiss) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.Bold,
                color = HitasColors.Ink,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "Chọn chụp ảnh mới hoặc lấy ảnh có sẵn từ thư viện.",
            style = MaterialTheme.typography.bodyMedium,
            color = HitasColors.InkMuted,
        )
        GlassActionButton(
            text = "Chụp ảnh",
            baseColor = HitasColors.Accent,
            onClick = {
                onDismiss()
                onTakePhoto()
            },
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedPillButton(
            text = "Chọn từ thư viện",
            onClick = {
                onDismiss()
                onPickFromGallery()
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Hủy",
                    color = HitasColors.InkMuted,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
fun FullScreenImageDialog(
    bitmap: ImageBitmap,
    title: String,
    onDismiss: () -> Unit,
) {
    GlassDialogContainer(onDismissRequest = onDismiss) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                color = HitasColors.Ink,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Image(
            bitmap = bitmap,
            contentDescription = title,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 180.dp, max = 420.dp)
                .clip(GlassTokens.InnerCardShape)
                .background(HitasColors.DarkImageBg),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            OutlinedPillButton(
                text = "Đóng",
                onClick = onDismiss,
            )
        }
    }
}
