package com.example.hitasshop.feature.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val quickAccounts = remember {
        QuickFillAccounts.from(
            debug = BuildConfig.DEBUG,
            email = BuildConfig.DEMO_EMAIL,
            password = BuildConfig.DEMO_PASSWORD,
        )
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
        Text("Quản lý bán hàng điện nước", style = MaterialTheme.typography.bodyMedium, color = HitasColors.InkMuted)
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
            Spacer(Modifier.height(16.dp))
            if (state is AuthState.Error) {
                Text(state.message, style = MaterialTheme.typography.bodySmall, color = HitasColors.Accent)
                Spacer(Modifier.height(12.dp))
            }
            if (state is AuthState.Loading) {
                CircularProgressIndicator(color = HitasColors.Accent, modifier = Modifier.align(Alignment.CenterHorizontally))
            } else {
                HitasPrimaryButton(
                    text = "Đăng nhập",
                    onClick = { onSignIn(email, password) },
                    modifier = Modifier.fillMaxWidth(),
                )
                quickAccounts.forEach { account ->
                    Spacer(Modifier.height(10.dp))
                    OutlinedPillButton(
                        text = "Đăng nhập nhanh (${account.label})",
                        onClick = { onSignIn(account.email, account.password) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
