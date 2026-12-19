package com.example.salemanager.feature.settings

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.salemanager.BuildConfig
import com.example.salemanager.core.AppUpdateInfo
import com.example.salemanager.core.AppUpdateManager
import com.example.salemanager.domain.QrCodeEncoder
import com.example.salemanager.domain.VietQr
import com.example.salemanager.feature.update.AppUpdateDialog
import com.example.salemanager.feature.update.PublishUpdateDialog
import com.example.salemanager.ui.components.OutlinedPillButton
import com.example.salemanager.ui.components.GlassCircleButton
import com.example.salemanager.ui.components.GlassSurface
import com.example.salemanager.domain.model.UserRole
import com.example.salemanager.ui.components.ActionTone
import com.example.salemanager.ui.components.ConfirmActionDialog
import com.example.salemanager.ui.components.HitasCard
import com.example.salemanager.ui.components.HitasPrimaryButton
import com.example.salemanager.ui.components.HitasSnackbarHost
import com.example.salemanager.ui.components.HitasTintedButton
import com.example.salemanager.ui.components.LocalCurrentUser
import com.example.salemanager.ui.components.LocalOpenAdminAccounts
import com.example.salemanager.ui.components.QrCodeView
import com.example.salemanager.ui.components.liquidGlassBackdrop
import com.example.salemanager.ui.theme.AppThemeStyle
import com.example.salemanager.ui.theme.HitasColors
import com.example.salemanager.ui.theme.LocalAppThemeStyle
import com.example.salemanager.ui.theme.LocalSetAppThemeStyle
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onSignOut: () -> Unit = {},
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val currentTheme = LocalAppThemeStyle.current
    val setTheme = LocalSetAppThemeStyle.current
    val currentUser = LocalCurrentUser.current
    val onOpenAdminAccounts = LocalOpenAdminAccounts.current
    val existing = remember { BankSettingsPrefs.load(context) }
    var confirmSignOut by remember { mutableStateOf(false) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var foundUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var showPublishUpdate by remember { mutableStateOf(false) }

    var selectedBank by remember {
        mutableStateOf(
            VietnameseBanks.ALL.find { it.bin == existing?.bankBin }
                ?: VietnameseBanks.ALL.first()
        )
    }
    var accountNumber by remember { mutableStateOf(existing?.accountNumber.orEmpty()) }
    var accountName by remember { mutableStateOf(existing?.accountName.orEmpty()) }
    var showBankSheet by remember { mutableStateOf(false) }

    val previewInfo = BankAccountInfo(
        bankShortName = selectedBank.shortName,
        bankBin = selectedBank.bin,
        accountNumber = accountNumber.trim(),
        accountName = accountName.trim().uppercase(),
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .liquidGlassBackdrop(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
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
                text = "Cài đặt",
                style = MaterialTheme.typography.headlineMedium.copy(color = HitasColors.Ink),
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (currentUser != null) {
                HitasCard {
                    Text(
                        text = currentUser.storeName.ifBlank { "Cửa hàng của bạn" },
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = HitasColors.Ink,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${currentUser.email} · ${if (currentUser.role == UserRole.ADMIN) "Quản trị viên" else "Thành viên"}",
                        style = MaterialTheme.typography.bodySmall.copy(color = HitasColors.InkMuted),
                    )
                    if (currentUser.storeKey.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = HitasColors.AccentTint,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Mã cửa hàng (dùng chung kho)",
                                        style = MaterialTheme.typography.labelSmall.copy(color = HitasColors.OnAccentTint),
                                    )
                                    Text(
                                        text = currentUser.storeKey,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            color = HitasColors.Accent,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(currentUser.storeKey))
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Đã sao chép mã cửa hàng ${currentUser.storeKey}")
                                        }
                                    },
                                ) {
                                    Text(
                                        text = "Sao chép",
                                        color = HitasColors.Accent,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                    if (onOpenAdminAccounts != null) {
                        Spacer(Modifier.height(12.dp))
                        HitasTintedButton(
                            text = "Quản lý tài khoản (Admin)",
                            tintColor = HitasColors.Accent,
                            onClick = onOpenAdminAccounts,
                            height = 44.dp,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    HitasTintedButton(
                        text = "Đăng xuất",
                        tintColor = HitasColors.Danger,
                        onClick = { confirmSignOut = true },
                        height = 44.dp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            HitasCard {
                Text(
                    text = "Giao diện ứng dụng",
                    style = MaterialTheme.typography.titleMedium.copy(color = HitasColors.Ink),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Chọn phong cách hiển thị áp dụng cho toàn bộ màn hình.",
                    style = MaterialTheme.typography.bodySmall.copy(color = HitasColors.InkMuted),
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AppThemeStyle.entries.forEach { style ->
                        val selected = currentTheme == style
                        val cardShape = RoundedCornerShape(18.dp)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_option_${style.key}")
                                .clip(cardShape)
                                .background(if (selected) HitasColors.AccentTint else HitasColors.Surface)
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) HitasColors.Accent else HitasColors.FlatBorder,
                                    shape = cardShape,
                                )
                                .clickable {
                                    if (!selected) {
                                        setTheme(style)
                                        scope.launch {
                                            snackbarHostState.currentSnackbarData?.dismiss()
                                            snackbarHostState.showSnackbar("Đã chuyển sang giao diện ${style.title}")
                                        }
                                    }
                                }
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 42.dp, height = 26.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (style == AppThemeStyle.FLAT) HitasColors.FlatBackground
                                            else HitasColors.Background,
                                        )
                                        .padding(4.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(
                                                if (style == AppThemeStyle.FLAT) HitasColors.FlatSurface
                                                else HitasColors.Glass,
                                            )
                                            .then(
                                                if (style == AppThemeStyle.FLAT) {
                                                    Modifier.border(0.75.dp, HitasColors.FlatBorder, RoundedCornerShape(5.dp))
                                                } else {
                                                    Modifier
                                                },
                                            ),
                                    )
                                }
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(HitasColors.Accent),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Đang chọn",
                                            tint = HitasColors.OnAccent,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            }
                            Text(
                                text = style.title,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) HitasColors.OnAccentTint else HitasColors.Ink,
                                ),
                                maxLines = 1,
                            )
                            Text(
                                text = style.subtitle,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.sp,
                                    color = HitasColors.InkMuted,
                                ),
                                maxLines = 2,
                            )
                        }
                    }
                }
            }

            HitasCard {
                Text(
                    text = "Tài khoản nhận tiền VietQR",
                    style = MaterialTheme.typography.titleMedium.copy(color = HitasColors.Ink),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Thông tin này được dùng để tạo mã QR chuyển khoản tự động điền số tiền khi thanh toán hóa đơn.",
                    style = MaterialTheme.typography.bodySmall.copy(color = HitasColors.InkMuted),
                )
                Spacer(Modifier.height(12.dp))

                Text(
                    text = "Ngân hàng",
                    style = MaterialTheme.typography.labelLarge.copy(color = HitasColors.Ink),
                )
                Spacer(Modifier.height(6.dp))
                GlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showBankSheet = true },
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedBank.shortName,
                                style = MaterialTheme.typography.titleMedium.copy(color = HitasColors.Ink),
                            )
                        }
                        Text(
                            text = "Đổi",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = HitasColors.Accent,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = accountNumber,
                    onValueChange = { accountNumber = it.filter { ch -> ch.isLetterOrDigit() } },
                    label = { Text("Số tài khoản") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = accountName,
                    onValueChange = { accountName = it },
                    label = { Text("Tên chủ tài khoản (không dấu)") },
                    placeholder = { Text("VD: NGUYEN VAN A") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (previewInfo.isConfigured) {
                val matrix = remember(previewInfo) {
                    val payload = VietQr.buildPayload(
                        bankBin = previewInfo.bankBin,
                        accountNumber = previewInfo.accountNumber,
                        amount = 0L,
                        note = "Sale Manager",
                    )
                    QrCodeEncoder.encode(payload)
                }
                HitasCard {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Xem trước mã QR",
                            style = MaterialTheme.typography.titleMedium.copy(color = HitasColors.Ink),
                        )
                        QrCodeView(matrix = matrix, size = 190.dp)
                        Text(
                            text = "${previewInfo.bankShortName} · ${previewInfo.accountNumber}",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = HitasColors.Ink,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                        if (previewInfo.accountName.isNotBlank()) {
                            Text(
                                text = previewInfo.accountName,
                                style = MaterialTheme.typography.bodySmall.copy(color = HitasColors.Ink),
                            )
                        }
                    }
                }
            }

            HitasPrimaryButton(
                text = "Lưu cài đặt ngân hàng",
                enabled = previewInfo.isConfigured,
                onClick = {
                    BankSettingsPrefs.save(context, previewInfo)
                    scope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar("Đã lưu thông tin tài khoản chuyển khoản")
                    }
                },
            )

            HitasCard {
                Text(
                    text = "Phiên bản & Cập nhật",
                    style = MaterialTheme.typography.titleMedium.copy(color = HitasColors.Ink),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Phiên bản hiện tại: v${BuildConfig.VERSION_NAME} (mã ${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.bodySmall.copy(color = HitasColors.InkMuted),
                )
                Spacer(Modifier.height(12.dp))
                OutlinedPillButton(
                    text = if (checkingUpdate) "Đang kiểm tra..." else "Kiểm tra cập nhật",
                    onClick = {
                        if (checkingUpdate) return@OutlinedPillButton
                        checkingUpdate = true
                        scope.launch {
                            val res = AppUpdateManager.fetchLatest()
                            checkingUpdate = false
                            res.onSuccess { info ->
                                if (info != null && info.isNewerThan(BuildConfig.VERSION_CODE)) {
                                    foundUpdate = info
                                } else {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    snackbarHostState.showSnackbar("Bạn đang dùng phiên bản mới nhất (v${BuildConfig.VERSION_NAME})")
                                }
                            }.onFailure {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                snackbarHostState.showSnackbar("Không thể kiểm tra cập nhật. Kiểm tra kết nối mạng.")
                            }
                        }
                    },
                )
                if (currentUser?.role == UserRole.ADMIN) {
                    Spacer(Modifier.height(8.dp))
                    HitasTintedButton(
                        text = "Phát hành bản cập nhật mới (Admin)",
                        tintColor = HitasColors.Accent,
                        onClick = { showPublishUpdate = true },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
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

    if (confirmSignOut) {
        ConfirmActionDialog(
            title = "Đăng xuất tài khoản?",
            message = "Bạn muốn đăng xuất khỏi tài khoản hiện tại trên thiết bị này?",
            confirmLabel = "Đăng xuất",
            tone = ActionTone.DELETE,
            onConfirm = {
                confirmSignOut = false
                onSignOut()
            },
            onDismiss = { confirmSignOut = false },
        )
    }

    foundUpdate?.let { info ->
        AppUpdateDialog(
            info = info,
            onDismiss = { foundUpdate = null },
        )
    }

    if (showPublishUpdate) {
        PublishUpdateDialog(
            currentVersionCode = BuildConfig.VERSION_CODE,
            currentVersionName = BuildConfig.VERSION_NAME,
            onPublished = { published ->
                showPublishUpdate = false
                scope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar("Đã phát hành bản cập nhật v${published.versionName}")
                }
            },
            onDismiss = { showPublishUpdate = false },
        )
    }

    if (showBankSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showBankSheet = false },
            sheetState = sheetState,
            containerColor = HitasColors.Surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Chọn ngân hàng",
                    style = MaterialTheme.typography.headlineSmall.copy(color = HitasColors.Ink),
                )
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                    items(VietnameseBanks.ALL, key = { it.bin }) { bank ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedBank = bank
                                    showBankSheet = false
                                }
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = bank.shortName,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = if (bank.bin == selectedBank.bin) HitasColors.Accent else HitasColors.Ink,
                                    ),
                                )
                                Text(
                                    text = bank.fullName,
                                    style = MaterialTheme.typography.bodySmall.copy(color = HitasColors.InkMuted),
                                )
                            }
                        }
                        HorizontalDivider(color = HitasColors.Border, thickness = 0.5.dp)
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}
