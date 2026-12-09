package com.example.hitasshop

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.hitasshop.feature.StoreNavigation
import com.example.hitasshop.feature.auth.AuthState
import com.example.hitasshop.feature.auth.AuthViewModel
import com.example.hitasshop.feature.auth.LoginScreen
import com.example.hitasshop.ui.components.SplashScreen
import com.example.hitasshop.ui.theme.HitasColors
import com.example.hitasshop.ui.theme.HitasShopTheme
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
                Surface(modifier = Modifier.fillMaxSize(), color = HitasColors.Background) {
                    var showSplash by remember { mutableStateOf(true) }
                    if (showSplash) {
                        SplashScreen { showSplash = false }
                    } else {
                        val authVm: AuthViewModel = hiltViewModel()
                        val authState by authVm.state.collectAsState()
                        if (authState is AuthState.SignedIn) {
                        StoreNavigation(onSignOut = authVm::signOut)
                        } else {
                            LoginScreen(state = authState, onSignIn = authVm::signIn)
                        }
                    }
                }
            }
        }
    }
}

