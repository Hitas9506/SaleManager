package com.example.hitasshop.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val HitasLightColors = lightColorScheme(
    primary = HitasColors.Accent,
    onPrimary = HitasColors.OnAccent,
    secondary = HitasColors.Ink,
    onSecondary = HitasColors.OnAccent,
    background = HitasColors.Background,
    onBackground = HitasColors.Ink,
    surface = HitasColors.Surface,
    onSurface = HitasColors.Ink,
    surfaceVariant = HitasColors.SurfaceSubtle,
    onSurfaceVariant = HitasColors.InkMuted,
    outline = HitasColors.Border,
    error = HitasColors.Danger,
    onError = HitasColors.OnAccent,
    errorContainer = HitasColors.DangerTint,
    onErrorContainer = HitasColors.OnDangerTint,
)

@Composable
fun HitasShopTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = HitasLightColors,
        typography = HitasTypography,
        shapes = HitasShapes,
        content = content,
    )
}
