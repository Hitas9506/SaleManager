package com.example.salemanager.feature.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.salemanager.domain.model.UserProfile
import com.example.salemanager.domain.model.UserRole
import com.example.salemanager.ui.components.ActionTone
import com.example.salemanager.ui.components.ConfirmActionDialog
import com.example.salemanager.ui.components.GlassCircleButton
import com.example.salemanager.ui.components.GlassDialogContainer
import com.example.salemanager.ui.components.HitasCard
import com.example.salemanager.ui.components.HitasSnackbarHost
import com.example.salemanager.ui.components.HitasTintedButton
import com.example.salemanager.ui.components.OutlinedPillButton
import com.example.salemanager.ui.components.SearchField
import com.example.salemanager.ui.components.StatusDot
import com.example.salemanager.ui.components.liquidGlassBackdrop
import com.example.salemanager.ui.theme.GlassTokens
import com.example.salemanager.ui.theme.HitasColors
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val accountDateFmt = DateTimeFormatter
    .ofPattern("dd/MM/yyyy")
    .withZone(ZoneId.systemDefault())

@Composable
fun AccountManagementScreen(
    onBack: () -> Unit,
    viewModel: AccountManagementViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboard = LocalClipboardManager.current
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var showCreateDialog by remember { mutableStateOf(false) }
    var selectedUserUid by remember { mutableStateOf<String?>(null) }
    var editingUser by remember { mutableStateOf<UserProfile?>(null) }
    var confirmToggleUser by remember { mutableStateOf<UserProfile?>(null) }
    var confirmDeleteUser by remember { mutableStateOf<UserProfile?>(null) }

    val selectedUser = remember(state.users, selectedUserUid) {
        selectedUserUid?.let { uid -> state.users.firstOrNull { it.uid == uid } }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .liquidGlassBackdrop(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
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
                    text = "Quản lý tài khoản",
                    style = MaterialTheme.typography.headlineMedium.copy(color = HitasColors.Ink),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                GlassCircleButton(
                    onClick = { showCreateDialog = true },
                    icon = Icons.Default.Add,
                    contentDescription = "Tạo tài khoản mới",
                )
            }

            SearchField(
                value = state.query,
                onValueChange = viewModel::setQuery,
                placeholder = "Tìm email, tên, tên cửa hàng...",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            )

            Text(
                text = "${state.totalCount} tài khoản · ${state.activeCount} hoạt động · ${state.lockedCount} khóa",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = HitasColors.InkMuted,
                ),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 2.dp,
                    bottom = navBottom + 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (state.users.isEmpty()) {
                    item {
                        HitasCard {
                            Text(
                                text = "Chưa có tài khoản nào khớp từ khóa tìm kiếm.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = HitasColors.InkMuted,
                            )
                        }
                    }
                } else {
                    items(state.users, key = { it.uid }) { user ->
                        UserAccountCard(
                            user = user,
                            onClick = { selectedUserUid = user.uid },
                        )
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

    selectedUser?.let { user ->
        AccountDetailSheet(
            user = user,
            onDismiss = { selectedUserUid = null },
            onCopyStoreKey = { key ->
                clipboard.setText(AnnotatedString(key))
                scope.launch {
                    snackbarHostState.showSnackbar(
                        message = "Đã sao chép mã cửa hàng $key",
                        duration = SnackbarDuration.Short,
                    )
                }
            },
            onEdit = {
                selectedUserUid = null
                editingUser = user
            },
            onResetPassword = {
                selectedUserUid = null
                scope.launch {
                    val res = viewModel.sendPasswordReset(user.email)
                    snackbarHostState.showSnackbar(
                        message = if (res.isSuccess) {
                            "Đã gửi email đặt lại mật khẩu tới ${user.email}"
                        } else {
                            "Không gửi được email đặt lại mật khẩu."
                        },
                        duration = SnackbarDuration.Short,
                    )
                }
            },
            onToggleActive = {
                selectedUserUid = null
                confirmToggleUser = user
            },
            onDelete = {
                selectedUserUid = null
                confirmDeleteUser = user
            },
        )
    }

    if (showCreateDialog) {
        CreateMemberDialog(
            adminStoreKey = state.currentAdminStoreKey,
            onDismiss = { showCreateDialog = false },
            onCreate = { email, password, displayName, storeName, joinStoreKey ->
                scope.launch {
                    val res = viewModel.createMember(email, password, displayName, storeName, joinStoreKey)
                    if (res.isSuccess) {
                        showCreateDialog = false
                        snackbarHostState.showSnackbar(
                            message = "Đã tạo tài khoản thành viên $email",
                            duration = SnackbarDuration.Short,
                        )
                    } else {
                        snackbarHostState.showSnackbar(
                            message = res.exceptionOrNull()?.message ?: "Không tạo được tài khoản.",
                            duration = SnackbarDuration.Short,
                        )
                    }
                }
            },
        )
    }

    editingUser?.let { user ->
        EditUserDialog(
            user = user,
            onDismiss = { editingUser = null },
            onSave = { displayName, storeName ->
                editingUser = null
                scope.launch {
                    val res = viewModel.updateUserInfo(user.uid, displayName, storeName)
                    snackbarHostState.showSnackbar(
                        message = if (res.isSuccess) "Đã lưu thông tin tài khoản" else "Không lưu được thông tin.",
                        duration = SnackbarDuration.Short,
                    )
                }
            },
        )
    }

    confirmToggleUser?.let { user ->
        val locking = user.active
        ConfirmActionDialog(
            title = if (locking) "Khóa tài khoản?" else "Mở khóa tài khoản?",
            message = if (locking) {
                "Tài khoản ${user.email} sẽ không thể đăng nhập hoặc truy cập dữ liệu cửa hàng cho đến khi được mở lại."
            } else {
                "Cho phép tài khoản ${user.email} đăng nhập và sử dụng lại ứng dụng?"
            },
            confirmLabel = if (locking) "Khóa" else "Mở khóa",
            tone = if (locking) ActionTone.DELETE else ActionTone.PAYMENT,
            onConfirm = {
                confirmToggleUser = null
                scope.launch {
                    val res = viewModel.toggleActive(user)
                    snackbarHostState.showSnackbar(
                        message = if (res.isSuccess) {
                            if (locking) "Đã khóa tài khoản ${user.email}" else "Đã mở khóa tài khoản ${user.email}"
                        } else {
                            res.exceptionOrNull()?.message ?: "Không cập nhật được trạng thái."
                        },
                        duration = SnackbarDuration.Short,
                    )
                }
            },
            onDismiss = { confirmToggleUser = null },
        )
    }

    confirmDeleteUser?.let { user ->
        ConfirmActionDialog(
            title = "Xóa hồ sơ tài khoản?",
            message = "Xóa hồ sơ ${user.email} khỏi hệ thống quản lý và thu hồi quyền truy cập cửa hàng?",
            confirmLabel = "Xóa tài khoản",
            tone = ActionTone.DELETE,
            onConfirm = {
                confirmDeleteUser = null
                scope.launch {
                    val res = viewModel.deleteUser(user)
                    snackbarHostState.showSnackbar(
                        message = if (res.isSuccess) {
                            "Đã xóa hồ sơ tài khoản ${user.email}"
                        } else {
                            res.exceptionOrNull()?.message ?: "Không xóa được tài khoản."
                        },
                        duration = SnackbarDuration.Short,
                    )
                }
            },
            onDismiss = { confirmDeleteUser = null },
        )
    }
}

@Composable
private fun UserAccountCard(
    user: UserProfile,
    onClick: () -> Unit,
) {
    val isAdmin = user.role == UserRole.ADMIN
    HitasCard(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StatusDot(
                color = if (user.active) HitasColors.Positive else HitasColors.Danger,
                size = 8.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = user.storeName.ifBlank { user.displayName.ifBlank { "Chưa đặt tên cửa hàng" } },
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HitasColors.Ink,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (user.active) user.email else "${user.email} · Đã khóa",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.5.sp,
                        color = if (user.active) HitasColors.InkMuted else HitasColors.Danger,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                shape = CircleShape,
                color = if (isAdmin) HitasColors.AccentTint else HitasColors.SurfaceMuted,
            ) {
                Text(
                    text = if (isAdmin) "Quản trị" else "Thành viên",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        color = if (isAdmin) HitasColors.OnAccentTint else HitasColors.InkMuted,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Xem chi tiết tài khoản",
                tint = HitasColors.InkSubtle,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountDetailSheet(
    user: UserProfile,
    onDismiss: () -> Unit,
    onCopyStoreKey: (String) -> Unit,
    onEdit: () -> Unit,
    onResetPassword: () -> Unit,
    onToggleActive: () -> Unit,
    onDelete: () -> Unit,
) {
    val isAdmin = user.role == UserRole.ADMIN
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = HitasColors.Surface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = user.storeName.ifBlank { "Chưa đặt tên cửa hàng" },
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = HitasColors.Ink,
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        StatusDot(
                            color = if (user.active) HitasColors.Positive else HitasColors.Danger,
                            size = 7.dp,
                        )
                        Text(
                            text = if (user.active) "Đang hoạt động" else "Đã khóa",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 12.sp,
                                color = if (user.active) HitasColors.OnPositiveTint else HitasColors.Danger,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = if (isAdmin) HitasColors.AccentTint else HitasColors.SurfaceMuted,
                ) {
                    Text(
                        text = if (isAdmin) "Quản trị" else "Thành viên",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.5.sp,
                            color = if (isAdmin) HitasColors.OnAccentTint else HitasColors.InkMuted,
                            fontWeight = FontWeight.Bold,
                        ),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            HorizontalDivider(color = HitasColors.Border)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AccountInfoRow(
                    label = "Họ tên",
                    value = user.displayName.ifBlank { "Chưa cập nhật" },
                )
                AccountInfoRow(
                    label = "Email",
                    value = user.email,
                )
                if (user.storeKey.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Mã cửa hàng",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 12.sp,
                                color = HitasColors.InkMuted,
                            ),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = user.storeKey,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 13.sp,
                                    color = HitasColors.Accent,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                            TextButton(
                                onClick = { onCopyStoreKey(user.storeKey) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier.height(30.dp),
                            ) {
                                Text(
                                    text = "Sao chép",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.5.sp,
                                        color = HitasColors.Accent,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                )
                            }
                        }
                    }
                }
                if (user.createdAt.epochSecond > 0L) {
                    AccountInfoRow(
                        label = "Ngày tạo",
                        value = accountDateFmt.format(user.createdAt),
                    )
                }
            }

            HorizontalDivider(color = HitasColors.Border)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HitasTintedButton(
                    text = "Sửa thông tin",
                    tintColor = HitasColors.Info,
                    onClick = onEdit,
                    height = 44.dp,
                    modifier = Modifier.weight(1f),
                )
                HitasTintedButton(
                    text = "Đặt lại MK",
                    tintColor = HitasColors.Accent,
                    onClick = onResetPassword,
                    height = 44.dp,
                    modifier = Modifier.weight(1f),
                )
            }

            if (!isAdmin) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HitasTintedButton(
                        text = if (user.active) "Khóa tài khoản" else "Mở khóa",
                        tintColor = if (user.active) HitasColors.Warning else HitasColors.Positive,
                        onClick = onToggleActive,
                        height = 44.dp,
                        modifier = Modifier.weight(1f),
                    )
                    HitasTintedButton(
                        text = "Xóa tài khoản",
                        tintColor = HitasColors.Danger,
                        onClick = onDelete,
                        height = 44.dp,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun AccountInfoRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 12.sp,
                color = HitasColors.InkMuted,
            ),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 13.sp,
                color = HitasColors.Ink,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CreateMemberDialog(
    adminStoreKey: String,
    onDismiss: () -> Unit,
    onCreate: (email: String, password: String, displayName: String, storeName: String, joinStoreKey: String) -> Unit,
) {
    var shareAdminStore by remember(adminStoreKey) { mutableStateOf(adminStoreKey.isNotBlank()) }
    var joinStoreKey by remember(adminStoreKey) { mutableStateOf(adminStoreKey) }
    var storeName by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    GlassDialogContainer(onDismissRequest = onDismiss) {
        Text(
            text = "Tạo tài khoản thành viên",
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Bold,
                color = HitasColors.Ink,
            ),
        )
        if (adminStoreKey.isNotBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = shareAdminStore,
                    onCheckedChange = { checked ->
                        shareAdminStore = checked
                        joinStoreKey = if (checked) adminStoreKey else ""
                    },
                    colors = CheckboxDefaults.colors(checkedColor = HitasColors.Accent),
                )
                Text(
                    text = "Dùng chung dữ liệu cửa hàng hiện tại ($adminStoreKey)",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = HitasColors.Ink,
                        fontWeight = FontWeight.Medium,
                    ),
                )
            }
        }
        if (!shareAdminStore) {
            OutlinedTextField(
                value = joinStoreKey,
                onValueChange = { joinStoreKey = it.uppercase().replace(" ", "") },
                label = { Text("Mã cửa hàng (bỏ trống để tạo cửa hàng riêng)") },
                placeholder = { Text("SM-XXXXXX", color = HitasColors.InkSubtle) },
                singleLine = true,
                shape = GlassTokens.InputShape,
                modifier = Modifier.fillMaxWidth(),
            )
            if (joinStoreKey.isBlank()) {
                OutlinedTextField(
                    value = storeName,
                    onValueChange = { storeName = it },
                    label = { Text("Tên cửa hàng mới") },
                    placeholder = { Text("Cửa hàng vật tư Minh Anh", color = HitasColors.InkSubtle) },
                    singleLine = true,
                    shape = GlassTokens.InputShape,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        OutlinedTextField(
            value = displayName,
            onValueChange = { displayName = it },
            label = { Text("Họ tên") },
            placeholder = { Text("Nguyễn Văn An", color = HitasColors.InkSubtle) },
            singleLine = true,
            shape = GlassTokens.InputShape,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email") },
            placeholder = { Text("thanhvien@cuahang.com", color = HitasColors.InkSubtle) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            singleLine = true,
            shape = GlassTokens.InputShape,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Mật khẩu (≥ 6 ký tự)") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            shape = GlassTokens.InputShape,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedPillButton(
                text = "Hủy",
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
            )
            HitasTintedButton(
                text = "Tạo tài khoản",
                tintColor = HitasColors.Positive,
                onClick = { onCreate(email, password, displayName, storeName, joinStoreKey) },
                height = 46.dp,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun EditUserDialog(
    user: UserProfile,
    onDismiss: () -> Unit,
    onSave: (displayName: String, storeName: String) -> Unit,
) {
    var storeName by remember(user) { mutableStateOf(user.storeName) }
    var displayName by remember(user) { mutableStateOf(user.displayName) }

    GlassDialogContainer(onDismissRequest = onDismiss) {
        Text(
            text = "Sửa thông tin tài khoản",
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Bold,
                color = HitasColors.Ink,
            ),
        )
        Text(
            text = user.email,
            style = MaterialTheme.typography.bodySmall.copy(color = HitasColors.InkMuted),
        )
        OutlinedTextField(
            value = storeName,
            onValueChange = { storeName = it },
            label = { Text("Tên cửa hàng") },
            singleLine = true,
            shape = GlassTokens.InputShape,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = displayName,
            onValueChange = { displayName = it },
            label = { Text("Họ tên") },
            singleLine = true,
            shape = GlassTokens.InputShape,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedPillButton(
                text = "Hủy",
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
            )
            HitasTintedButton(
                text = "Lưu",
                tintColor = HitasColors.Positive,
                onClick = { onSave(displayName, storeName) },
                height = 46.dp,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
