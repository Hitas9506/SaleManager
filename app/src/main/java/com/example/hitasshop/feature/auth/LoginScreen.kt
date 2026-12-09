package com.example.hitasshop.feature.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.hitasshop.BuildConfig
import com.example.hitasshop.ui.components.HitasCard
import com.example.hitasshop.ui.components.HitasPrimaryButton
import com.example.hitasshop.ui.components.OutlinedPillButton
import com.example.hitasshop.ui.theme.HitasColors

@Composable
fun LoginScreen(
    state: AuthState,
    onSignIn: (email: String, password: String) -> Unit,
) {
    val context = LocalContext.current
    val quickAccount = remember(context) {
        val saved = FamilyCredentialPrefs.load(context)
        QuickFillAccounts.resolve(
            savedEmail = saved?.email.orEmpty(),
            savedPassword = saved?.password.orEmpty(),
            buildEmail = BuildConfig.FAMILY_EMAIL,
            buildPassword = BuildConfig.FAMILY_PASSWORD,
        )
    }

    var email by remember { mutableStateOf(quickAccount?.email.orEmpty()) }
    var password by remember { mutableStateOf(quickAccount?.password.orEmpty()) }
    var rememberAccount by remember { mutableStateOf(true) }

    val submitCredentials: (String, String) -> Unit = { e, p ->
        if (rememberAccount && e.isNotBlank() && p.isNotEmpty()) {
            FamilyCredentialPrefs.save(context, e, p)
        } else if (!rememberAccount) {
            FamilyCredentialPrefs.clear(context)
        }
        onSignIn(e, p)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(HitasColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.Start,
    ) {
        Text("HitasShop", style = MaterialTheme.typography.displayLarge)
        Spacer(Modifier.height(4.dp))
        Text("Quản lý bán hàng điện nước gia đình", style = MaterialTheme.typography.bodyMedium, color = HitasColors.InkMuted)
        Spacer(Modifier.height(20.dp))
        HitasCard {
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Mật khẩu") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = rememberAccount,
                    onCheckedChange = { rememberAccount = it },
                    colors = CheckboxDefaults.colors(checkedColor = HitasColors.Accent),
                )
                Text(
                    text = "Tự động điền & lưu để đăng nhập nhanh",
                    style = MaterialTheme.typography.bodySmall,
                    color = HitasColors.InkMuted,
                )
            }
            Spacer(Modifier.height(12.dp))
            if (state is AuthState.Error) {
                Text(state.message, style = MaterialTheme.typography.bodySmall, color = HitasColors.Danger)
                Spacer(Modifier.height(12.dp))
            }
            if (state is AuthState.Loading) {
                CircularProgressIndicator(color = HitasColors.Accent, modifier = Modifier.align(Alignment.CenterHorizontally))
            } else {
                HitasPrimaryButton(
                    text = "Đăng nhập",
                    onClick = { submitCredentials(email, password) },
                    modifier = Modifier.fillMaxWidth(),
                )
                quickAccount?.let { account ->
                    Spacer(Modifier.height(10.dp))
                    OutlinedPillButton(
                        text = "Đăng nhập nhanh (${account.label})",
                        onClick = {
                            email = account.email
                            password = account.password
                            submitCredentials(account.email, account.password)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
