package com.example.salemanager.feature.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.salemanager.R
import com.example.salemanager.ui.components.GlassDialogContainer
import com.example.salemanager.ui.components.HitasAlertBanner
import com.example.salemanager.ui.components.HitasCard
import com.example.salemanager.ui.components.HitasPrimaryButton
import com.example.salemanager.ui.components.HitasTintedButton
import com.example.salemanager.ui.components.OutlinedPillButton
import com.example.salemanager.ui.components.liquidGlassBackdrop
import com.example.salemanager.ui.theme.GlassTokens
import com.example.salemanager.ui.theme.HitasColors

private enum class AuthTab { LOGIN, REGISTER }

@Composable
fun LoginScreen(
    state: AuthState,
    onSignIn: (email: String, password: String, rememberSession: Boolean) -> Unit,
    onRegister: (email: String, password: String, confirmPassword: String, displayName: String, storeName: String, joinStoreKey: String, rememberSession: Boolean) -> Unit = { _, _, _, _, _, _, _ -> },
    onResetPassword: (email: String) -> Unit = {},
    onClearMessage: () -> Unit = {},
) {
    val context = LocalContext.current
    val savedEmail = remember(context) { RememberedEmailPrefs.load(context) }

    var activeTab by remember { mutableStateOf(AuthTab.LOGIN) }
    var email by remember { mutableStateOf(savedEmail) }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var storeName by remember { mutableStateOf("") }
    var joinStoreKey by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var rememberAccount by remember { mutableStateOf(true) }
    var showResetDialog by remember { mutableStateOf(false) }

    val submitLogin: (String, String) -> Unit = { e, p ->
        if (rememberAccount && e.isNotBlank()) {
            RememberedEmailPrefs.save(context, e)
        } else if (!rememberAccount) {
            RememberedEmailPrefs.clear(context)
        }
        onSignIn(e, p, rememberAccount)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .liquidGlassBackdrop(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.Start,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_hitas_logo),
                    contentDescription = "Sale Manager Logo",
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(14.dp)),
                )
                Column {
                    Text(
                        text = "Sale Manager",
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = HitasColors.Ink,
                        ),
                    )
                    Text(
                        text = "Quản lý bán hàng, kho và công nợ",
                        style = MaterialTheme.typography.bodyMedium,
                        color = HitasColors.InkMuted,
                    )
                }
            }
            Spacer(Modifier.height(20.dp))

            // Mode switcher
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = HitasColors.SurfaceMuted,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AuthTabButton(
                        label = "Đăng nhập",
                        selected = activeTab == AuthTab.LOGIN,
                        onClick = {
                            activeTab = AuthTab.LOGIN
                            onClearMessage()
                        },
                        modifier = Modifier.weight(1f),
                    )
                    AuthTabButton(
                        label = "Tạo tài khoản",
                        selected = activeTab == AuthTab.REGISTER,
                        onClick = {
                            activeTab = AuthTab.REGISTER
                            onClearMessage()
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            HitasCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (activeTab == AuthTab.REGISTER) {
                        LabeledAuthField(
                            label = "Mã cửa hàng (nhập nếu dùng chung cửa hàng có sẵn)",
                            value = joinStoreKey,
                            onValueChange = { joinStoreKey = it.uppercase().replace(" ", "") },
                            placeholder = "Bỏ trống để tạo mới, hoặc nhập SM-XXXXXX",
                        )
                        if (joinStoreKey.isBlank()) {
                            LabeledAuthField(
                                label = "Tên cửa hàng mới",
                                value = storeName,
                                onValueChange = { storeName = it },
                                placeholder = "Cửa hàng điện nước Minh Anh",
                                errorText = if (storeName.isNotEmpty() && storeName.trim().length < 2) "Tên cửa hàng quá ngắn" else null,
                            )
                        }
                        LabeledAuthField(
                            label = "Họ tên",
                            value = displayName,
                            onValueChange = { displayName = it },
                            placeholder = "Nguyễn Văn An",
                        )
                    }

                    LabeledAuthField(
                        label = "Email",
                        value = email,
                        onValueChange = { email = it },
                        placeholder = "ten@cuahang.com",
                        keyboardType = KeyboardType.Email,
                        errorText = if (email.isNotEmpty() && !email.trim().contains('@')) "Email chưa đúng định dạng" else null,
                    )

                    LabeledAuthField(
                        label = "Mật khẩu",
                        value = password,
                        onValueChange = { password = it },
                        placeholder = "Tối thiểu 6 ký tự",
                        keyboardType = KeyboardType.Password,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingContent = {
                            TextButton(onClick = { showPassword = !showPassword }) {
                                Text(
                                    text = if (showPassword) "Ẩn" else "Hiện",
                                    color = HitasColors.Accent,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        },
                        errorText = if (activeTab == AuthTab.REGISTER && password.isNotEmpty() && password.length < 6) {
                            "Mật khẩu cần tối thiểu 6 ký tự"
                        } else {
                            null
                        },
                    )

                    if (activeTab == AuthTab.REGISTER) {
                        LabeledAuthField(
                            label = "Nhập lại mật khẩu",
                            value = confirmPassword,
                            onValueChange = { confirmPassword = it },
                            placeholder = "Nhập lại mật khẩu",
                            keyboardType = KeyboardType.Password,
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            errorText = if (confirmPassword.isNotEmpty() && confirmPassword != password) {
                                "Mật khẩu nhập lại chưa khớp"
                            } else {
                                null
                            },
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f),
                            ) {
                                Checkbox(
                                    checked = rememberAccount,
                                    onCheckedChange = { rememberAccount = it },
                                    colors = CheckboxDefaults.colors(checkedColor = HitasColors.Accent),
                                )
                                Text(
                                    text = "Ghi nhớ đăng nhập",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = HitasColors.InkMuted,
                                )
                            }
                            TextButton(onClick = { showResetDialog = true }) {
                                Text(
                                    text = "Quên mật khẩu?",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        color = HitasColors.Accent,
                                    ),
                                )
                            }
                        }
                    }

                    if (state is AuthState.Error) {
                        HitasAlertBanner(text = state.message)
                    } else if (state is AuthState.Info) {
                        Surface(
                            shape = GlassTokens.InnerCardShape,
                            color = HitasColors.PositiveTint,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = HitasColors.OnPositiveTint,
                                    fontWeight = FontWeight.Medium,
                                ),
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    if (state is AuthState.Loading) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = HitasColors.Accent)
                        }
                    } else if (activeTab == AuthTab.LOGIN) {
                        HitasPrimaryButton(
                            text = "Đăng nhập",
                            onClick = { submitLogin(email, password) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        HitasPrimaryButton(
                            text = if (joinStoreKey.isNotBlank()) "Tham gia cửa hàng" else "Tạo tài khoản & cửa hàng mới",
                            onClick = {
                                if (rememberAccount && email.isNotBlank()) {
                                    RememberedEmailPrefs.save(context, email)
                                }
                                onRegister(email, password, confirmPassword, displayName, storeName, joinStoreKey, rememberAccount)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }

    if (showResetDialog) {
        var resetEmail by remember(email) { mutableStateOf(email) }
        GlassDialogContainer(onDismissRequest = { showResetDialog = false }) {
            Text(
                text = "Đặt lại mật khẩu",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = HitasColors.Ink,
                ),
            )
            Text(
                text = "Nhập email đã đăng ký để nhận liên kết đặt lại mật khẩu.",
                style = MaterialTheme.typography.bodySmall,
                color = HitasColors.InkMuted,
            )
            OutlinedTextField(
                value = resetEmail,
                onValueChange = { resetEmail = it },
                placeholder = { Text("ten@cuahang.com", color = HitasColors.InkSubtle) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                shape = GlassTokens.InputShape,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedPillButton(
                    text = "Đóng",
                    onClick = { showResetDialog = false },
                    modifier = Modifier.weight(1f),
                )
                HitasTintedButton(
                    text = "Gửi liên kết",
                    tintColor = HitasColors.Accent,
                    onClick = {
                        showResetDialog = false
                        onResetPassword(resetEmail)
                    },
                    height = 46.dp,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun AuthTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = if (selected) HitasColors.ContentCard else androidx.compose.ui.graphics.Color.Transparent,
        shadowElevation = if (selected) 2.dp else 0.dp,
        modifier = modifier.height(42.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) HitasColors.Accent else HitasColors.InkMuted,
                ),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun LabeledAuthField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingContent: (@Composable () -> Unit)? = null,
    errorText: String? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.SemiBold,
                color = HitasColors.Ink,
            ),
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(placeholder, color = HitasColors.InkSubtle) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            visualTransformation = visualTransformation,
            trailingIcon = trailingContent,
            isError = errorText != null,
            supportingText = errorText?.let { msg -> { Text(msg, color = HitasColors.Danger) } },
            shape = GlassTokens.InputShape,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
