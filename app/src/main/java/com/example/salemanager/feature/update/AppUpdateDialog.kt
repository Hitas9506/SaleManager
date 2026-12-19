package com.example.salemanager.feature.update

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.salemanager.core.AppUpdateInfo
import com.example.salemanager.core.AppUpdateManager
import com.example.salemanager.core.InstallLaunchResult
import com.example.salemanager.ui.components.GlassDialogContainer
import com.example.salemanager.ui.components.HitasAlertBanner
import com.example.salemanager.ui.theme.GlassTokens
import com.example.salemanager.ui.theme.HitasColors
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

@Composable
fun AppUpdateDialog(
    info: AppUpdateInfo,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var downloading by remember { mutableStateOf(false) }
    var downloadedBytes by remember { mutableLongStateOf(0L) }
    var totalBytes by remember { mutableLongStateOf(-1L) }
    var downloadedFile by remember { mutableStateOf<File?>(null) }
    var needsPermission by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun triggerInstall(file: File) {
        when (val result = AppUpdateManager.launchInstall(context, file)) {
            InstallLaunchResult.Launched -> {
                needsPermission = false
                errorMessage = null
            }
            InstallLaunchResult.NeedsUnknownSourcesPermission -> {
                needsPermission = true
                errorMessage = null
            }
            is InstallLaunchResult.Failed -> {
                errorMessage = result.message
            }
        }
    }

    GlassDialogContainer(
        onDismissRequest = {
            if (!downloading && !info.mandatory) onDismiss()
        },
    ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Có bản cập nhật mới",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = HitasColors.Ink,
                    )
                    Surface(
                        shape = CircleShape,
                        color = HitasColors.AccentTint,
                    ) {
                        Text(
                            text = "v${info.versionName}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = HitasColors.OnAccentTint,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                if (info.changelog.isNotBlank()) {
                    Text(
                        text = info.changelog,
                        style = MaterialTheme.typography.bodyMedium,
                        color = HitasColors.InkMuted,
                    )
                } else {
                    Text(
                        text = "Cải thiện hiệu năng và sửa lỗi mới nhất cho Sale Manager.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = HitasColors.InkMuted,
                    )
                }

                if (downloading) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val progress = if (totalBytes > 0L) {
                            (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                        } else {
                            null
                        }
                        if (progress != null) {
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape),
                                color = HitasColors.Accent,
                                trackColor = HitasColors.SurfaceMuted,
                            )
                            val dlMb = downloadedBytes / (1024.0 * 1024.0)
                            val totMb = totalBytes / (1024.0 * 1024.0)
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "Đang tải xuống: %.1f / %.1f MB (%d%%)",
                                    dlMb,
                                    totMb,
                                    (progress * 100).toInt(),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = HitasColors.InkMuted,
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape),
                                color = HitasColors.Accent,
                                trackColor = HitasColors.SurfaceMuted,
                            )
                            val dlMb = downloadedBytes / (1024.0 * 1024.0)
                            Text(
                                text = String.format(Locale.US, "Đang tải xuống: %.1f MB...", dlMb),
                                style = MaterialTheme.typography.bodySmall,
                                color = HitasColors.InkMuted,
                            )
                        }
                    }
                }

                if (needsPermission) {
                    HitasAlertBanner(
                        text = "Vui lòng bật \"Cho phép từ nguồn này\" trong Cài đặt Android rồi quay lại bấm \"Cài đặt ngay\".",
                    )
                }

                errorMessage?.let { msg ->
                    HitasAlertBanner(text = msg)
                }

                Spacer(Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (!info.mandatory) {
                        Surface(
                            shape = CircleShape,
                            color = HitasColors.SurfaceMuted,
                            border = BorderStroke(0.5.dp, HitasColors.Border),
                            onClick = { if (!downloading) onDismiss() },
                            enabled = !downloading,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Để sau",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = HitasColors.Ink,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }

                    val primaryLabel = when {
                        downloading -> "Đang tải..."
                        needsPermission -> "Mở cài đặt quyền"
                        downloadedFile != null -> "Cài đặt ngay"
                        else -> "Cập nhật ngay"
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (downloading) HitasColors.SurfaceMuted else HitasColors.Accent,
                        onClick = {
                            if (downloading) return@Surface
                            if (needsPermission) {
                                AppUpdateManager.openUnknownSourcesSettings(context)
                                needsPermission = false
                                return@Surface
                            }
                            val readyFile = downloadedFile
                            if (readyFile != null && readyFile.exists()) {
                                triggerInstall(readyFile)
                                return@Surface
                            }
                            downloading = true
                            errorMessage = null
                            downloadedBytes = 0L
                            totalBytes = -1L
                            scope.launch {
                                val res = AppUpdateManager.downloadApk(
                                    context = context,
                                    info = info,
                                    onProgress = { dl, tot ->
                                        downloadedBytes = dl
                                        totalBytes = tot
                                    },
                                )
                                downloading = false
                                res.onSuccess { file ->
                                    downloadedFile = file
                                    triggerInstall(file)
                                }.onFailure { err ->
                                    errorMessage = err.message
                                        ?: "Không thể tải bản cập nhật. Kiểm tra kết nối mạng rồi thử lại."
                                }
                            }
                        },
                        enabled = !downloading,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = primaryLabel,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = if (downloading) HitasColors.InkMuted else Color.White,
                                    fontWeight = FontWeight.SemiBold,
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
fun PublishUpdateDialog(
    currentVersionCode: Int,
    currentVersionName: String,
    onPublished: (AppUpdateInfo) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var versionCodeText by remember { mutableStateOf((currentVersionCode + 1).toString()) }
    var versionName by remember { mutableStateOf(suggestNextVersionName(currentVersionName)) }
    var downloadUrl by remember { mutableStateOf("") }
    var changelog by remember { mutableStateOf("") }
    var mandatory by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val parsedCode = versionCodeText.toIntOrNull()
    val urlTrimmed = downloadUrl.trim()
    val urlValid = urlTrimmed.startsWith("https://", ignoreCase = true) ||
        urlTrimmed.startsWith("http://", ignoreCase = true)
    val canSubmit = !saving && parsedCode != null && parsedCode > 0 && versionName.isNotBlank() && urlValid

    GlassDialogContainer(
        onDismissRequest = { if (!saving) onDismiss() },
    ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Phát hành bản cập nhật mới",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = HitasColors.Ink,
                )
                Text(
                    text = "Tải file app-release.apk lên GitHub Releases rồi dán link tải trực tiếp vào đây. Các máy khác mở app sẽ tự nhận thông báo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = HitasColors.InkMuted,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Mã phiên bản *", style = MaterialTheme.typography.labelLarge, color = HitasColors.Ink)
                        OutlinedTextField(
                            value = versionCodeText,
                            onValueChange = { versionCodeText = it.filter(Char::isDigit); error = null },
                            placeholder = { Text("2", color = HitasColors.InkMuted) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = GlassTokens.InputShape,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Tên phiên bản *", style = MaterialTheme.typography.labelLarge, color = HitasColors.Ink)
                        OutlinedTextField(
                            value = versionName,
                            onValueChange = { versionName = it; error = null },
                            placeholder = { Text("1.1", color = HitasColors.InkMuted) },
                            singleLine = true,
                            shape = GlassTokens.InputShape,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Link tải APK trực tiếp *", style = MaterialTheme.typography.labelLarge, color = HitasColors.Ink)
                    OutlinedTextField(
                        value = downloadUrl,
                        onValueChange = { downloadUrl = it; error = null },
                        placeholder = {
                            Text(
                                "https://github.com/.../releases/download/v1.1/app-release.apk",
                                color = HitasColors.InkMuted,
                            )
                        },
                        isError = downloadUrl.isNotBlank() && !urlValid,
                        supportingText = if (downloadUrl.isNotBlank() && !urlValid) {
                            { Text("Link phải bắt đầu bằng https://", color = HitasColors.Danger) }
                        } else {
                            null
                        },
                        singleLine = true,
                        shape = GlassTokens.InputShape,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Nội dung thay đổi", style = MaterialTheme.typography.labelLarge, color = HitasColors.Ink)
                    OutlinedTextField(
                        value = changelog,
                        onValueChange = { changelog = it },
                        placeholder = { Text("Thêm tính năng tên gọi khác, sửa lỗi quét phiếu...", color = HitasColors.InkMuted) },
                        minLines = 2,
                        maxLines = 4,
                        shape = GlassTokens.InputShape,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Bắt buộc cập nhật", style = MaterialTheme.typography.labelLarge, color = HitasColors.Ink)
                        Text(
                            "Ẩn nút Để sau trên các thiết bị khác",
                            style = MaterialTheme.typography.bodySmall,
                            color = HitasColors.InkMuted,
                        )
                    }
                    Switch(checked = mandatory, onCheckedChange = { mandatory = it })
                }

                error?.let { HitasAlertBanner(text = it) }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = HitasColors.SurfaceMuted,
                        border = BorderStroke(0.5.dp, HitasColors.Border),
                        onClick = { if (!saving) onDismiss() },
                        enabled = !saving,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Hủy",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = HitasColors.Ink,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = if (canSubmit) HitasColors.Accent else HitasColors.SurfaceMuted,
                        onClick = {
                            if (!canSubmit) return@Surface
                            saving = true
                            error = null
                            val info = AppUpdateInfo(
                                versionCode = parsedCode!!,
                                versionName = versionName.trim(),
                                downloadUrl = urlTrimmed,
                                changelog = changelog.trim(),
                                mandatory = mandatory,
                            )
                            scope.launch {
                                val res = AppUpdateManager.publishUpdate(info)
                                saving = false
                                res.onSuccess { onPublished(info) }
                                    .onFailure {
                                        error = "Không thể phát hành bản cập nhật. Kiểm tra quyền Admin và kết nối mạng."
                                    }
                            }
                        },
                        enabled = canSubmit,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (saving) "Đang lưu..." else "Phát hành",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = if (canSubmit) Color.White else HitasColors.InkMuted,
                                    fontWeight = FontWeight.SemiBold,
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

private fun suggestNextVersionName(current: String): String {
    val parts = current.trim().split('.')
    val last = parts.lastOrNull()?.toIntOrNull()
    return if (last != null && parts.size >= 2) {
        (parts.dropLast(1) + (last + 1).toString()).joinToString(".")
    } else {
        "1.1"
    }
}
