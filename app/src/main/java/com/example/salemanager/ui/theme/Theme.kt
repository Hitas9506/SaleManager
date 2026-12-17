package com.example.salemanager.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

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

private val HitasFlatColors = lightColorScheme(
    primary = HitasColors.Accent,
    onPrimary = HitasColors.OnAccent,
    secondary = HitasColors.Ink,
    onSecondary = HitasColors.OnAccent,
    background = HitasColors.FlatBackground,
    onBackground = HitasColors.Ink,
    surface = HitasColors.FlatSurface,
    onSurface = HitasColors.Ink,
    surfaceVariant = HitasColors.SurfaceSubtle,
    onSurfaceVariant = HitasColors.InkMuted,
    outline = HitasColors.FlatBorder,
    error = HitasColors.Danger,
    onError = HitasColors.OnAccent,
    errorContainer = HitasColors.DangerTint,
    onErrorContainer = HitasColors.OnDangerTint,
)

@Composable
fun HitasShopTheme(
    initialStyle: AppThemeStyle? = null,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    var themeStyle by remember {
        mutableStateOf(
            initialStyle ?: runCatching { AppThemePrefs.load(context) }
                .getOrDefault(AppThemeStyle.FLAT),
        )
    }
    val colorScheme = if (themeStyle == AppThemeStyle.FLAT) HitasFlatColors else HitasLightColors

    CompositionLocalProvider(
        LocalAppThemeStyle provides themeStyle,
        LocalSetAppThemeStyle provides { next ->
            themeStyle = next
            runCatching { AppThemePrefs.save(context, next) }
        },
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = HitasTypography,
            shapes = HitasShapes,
            content = content,
        )
    }
}
