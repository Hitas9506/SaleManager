package com.example.hitasshop.ui.components

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.hitasshop.domain.QrCodeEncoder
import com.example.hitasshop.domain.TextFold
import com.example.hitasshop.domain.VietQr
import com.example.hitasshop.domain.VndFormat
import com.example.hitasshop.domain.model.Customer
import com.example.hitasshop.feature.settings.BankAccountInfo
import com.example.hitasshop.ui.theme.GlassTokens
import com.example.hitasshop.ui.theme.HitasColors
import com.example.hitasshop.ui.theme.TabularNumberStyle

enum class ActionTone {
    /** Semantic green confirm button for payments / checkout. */
    PAYMENT,

    /** Semantic red confirm button for delete / destructive actions. */
    DELETE,

    /** Primary Cyan accent confirm button for general confirmations. */
    PRIMARY,
}

@Composable
private fun GlassDialogContainer(
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(28.dp)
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
            GlassSurface(
                shape = shape,
                hazeState = LocalHazeState.current ?: LocalBackdropHazeState.current,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.White.copy(alpha = 0.86f),
                                0.5f to Color(0xFFF3F8FC).copy(alpha = 0.82f),
                                1.0f to Color(0xFFEAF2F8).copy(alpha = 0.86f),
                            ),
                        )
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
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
    val shape = RoundedCornerShape(18.dp)
    val rimBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.65f),
                Color.White.copy(alpha = 0.16f),
                Color.Black.copy(alpha = 0.10f),
            ),
        )
    }
    val sheenBrush = remember {
        Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = 0.28f),
            0.48f to Color.Transparent,
            1.0f to Color.Transparent,
        )
    }
    Box(
        modifier = modifier
            .height(50.dp)
            .shadow(
                elevation = 8.dp,
                shape = shape,
                ambientColor = baseColor.copy(alpha = 0.28f),
                spotColor = baseColor.copy(alpha = 0.35f),
            )
            .clip(shape)
            .background(baseColor.copy(alpha = 0.90f))
            .background(sheenBrush)
            .border(1.2.dp, rimBrush, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall.copy(
                color = Color.White,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
            softWrap = false,
        )
    }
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
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onDismiss) {
                Text(
                    text = cancelLabel,
                    color = HitasColors.Ink,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            GlassActionButton(
                text = confirmLabel,
                baseColor = confirmBg,
                onClick = onConfirm,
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
            shape = RoundedCornerShape(16.dp),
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
            GlassActionButton(
                text = "Tiền mặt · Thanh toán ngay",
                baseColor = HitasColors.Positive,
                onClick = onCashConfirm,
                modifier = Modifier.fillMaxWidth(),
            )
            GlassActionButton(
                text = "Chuyển khoản (Hiện mã QR)",
                baseColor = HitasColors.Accent,
                onClick = onTransferClick,
                modifier = Modifier.fillMaxWidth(),
            )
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
            shape = RoundedCornerShape(16.dp),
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
    note: String = "Thanh toan HitasShop",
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
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onDismiss) {
                Text("Đóng", color = HitasColors.Ink, fontWeight = FontWeight.SemiBold)
            }
            GlassActionButton(
                text = "Đã nhận tiền",
                baseColor = HitasColors.Positive,
                onClick = onConfirmPaid,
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
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .border(GlassTokens.OuterBorderWidth, HitasColors.Border, RoundedCornerShape(16.dp))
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
