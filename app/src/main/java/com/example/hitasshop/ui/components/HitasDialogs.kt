package com.example.hitasshop.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.hitasshop.domain.QrCodeEncoder
import com.example.hitasshop.domain.VietQr
import com.example.hitasshop.domain.VndFormat
import com.example.hitasshop.feature.settings.BankAccountInfo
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
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HitasColors.Surface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(
                    color = HitasColors.Ink,
                    fontWeight = FontWeight.Bold,
                ),
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium.copy(color = HitasColors.Ink),
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = confirmBg,
                    contentColor = Color.White,
                ),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Text(
                    text = confirmLabel,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = cancelLabel,
                    color = HitasColors.Ink,
                    fontWeight = FontWeight.Medium,
                )
            }
        },
    )
}

@Composable
fun PaymentMethodDialog(
    total: Long,
    onCashConfirm: () -> Unit,
    onTransferClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HitasColors.Surface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "Xác nhận thanh toán",
                style = MaterialTheme.typography.titleLarge.copy(
                    color = HitasColors.Ink,
                    fontWeight = FontWeight.Bold,
                ),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                                color = HitasColors.Positive,
                            ),
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onCashConfirm,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HitasColors.Positive,
                            contentColor = Color.White,
                        ),
                    ) {
                        Text(
                            text = "Tiền mặt · Thanh toán ngay",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Button(
                        onClick = onTransferClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HitasColors.Accent,
                            contentColor = Color.White,
                        ),
                    ) {
                        Text(
                            text = "Chuyển khoản (Hiện mã QR)",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Quay lại", color = HitasColors.Ink, fontWeight = FontWeight.Medium)
            }
        },
    )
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
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HitasColors.Surface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "Mã QR chuyển khoản",
                style = MaterialTheme.typography.titleLarge.copy(
                    color = HitasColors.Ink,
                    fontWeight = FontWeight.Bold,
                ),
            )
        },
        text = {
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
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenSettings()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text(
                            text = "Mở Cài đặt ngân hàng",
                            color = HitasColors.Accent,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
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
                            color = HitasColors.Positive,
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
        },
        confirmButton = {
            Button(
                onClick = onConfirmPaid,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = HitasColors.Positive,
                    contentColor = Color.White,
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Text(
                    text = "Đã nhận tiền",
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Đóng", color = HitasColors.Ink)
            }
        },
    )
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
