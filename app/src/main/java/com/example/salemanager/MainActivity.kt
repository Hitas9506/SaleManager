package com.example.salemanager

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.salemanager.core.StoreSyncService
import com.example.salemanager.feature.StoreNavigation
import com.example.salemanager.feature.auth.AuthState
import com.example.salemanager.feature.auth.AuthViewModel
import com.example.salemanager.feature.auth.LoginScreen
import com.example.salemanager.ui.components.SplashScreen
import com.example.salemanager.ui.components.liquidGlassBackdrop
import com.example.salemanager.ui.theme.HitasColors
import com.example.salemanager.ui.theme.HitasShopTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        setContent {
            HitasShopTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    var showSplash by remember { mutableStateOf(true) }
                    if (showSplash) {
                        SplashScreen { showSplash = false }
                    } else {
                        val authVm: AuthViewModel = hiltViewModel()
                        val authState by authVm.state.collectAsState()
                        when (val s = authState) {
                            is AuthState.SignedIn -> {
                                val ctx = LocalContext.current
                                val notifPermissionLauncher = rememberLauncherForActivityResult(
                                    ActivityResultContracts.RequestPermission(),
                                ) {}
                                LaunchedEffect(s.profile.uid) {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        val granted = ContextCompat.checkSelfPermission(
                                            ctx,
                                            Manifest.permission.POST_NOTIFICATIONS,
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (!granted) {
                                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    }
                                    StoreSyncService.start(ctx)
                                }
                                key(s.profile.uid) {
                                    StoreNavigation(
                                        currentUser = s.profile,
                                        onSignOut = {
                                            StoreSyncService.stop(ctx)
                                            authVm.signOut()
                                        },
                                    )
                                }
                            }
                            AuthState.Restoring -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .liquidGlassBackdrop(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(color = HitasColors.Accent)
                                }
                            }
                            else -> {
                                LoginScreen(
                                    state = s,
                                    onSignIn = authVm::signIn,
                                    onRegister = authVm::register,
                                    onResetPassword = authVm::sendPasswordReset,
                                    onClearMessage = authVm::clearMessage,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
