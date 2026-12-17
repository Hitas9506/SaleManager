package com.example.salemanager.ui.components

import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.salemanager.domain.model.UserProfile
import com.example.salemanager.ui.theme.AppThemeStyle
import com.example.salemanager.ui.theme.GlassTint
import com.example.salemanager.ui.theme.GlassTokens
import com.example.salemanager.ui.theme.HitasColors
import com.example.salemanager.ui.theme.LocalAppThemeStyle
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * Pure decision function for glass blur vs solid fallback.
 * Exposed for unit testing.
 */
fun shouldUseGlassBlur(
    sdkInt: Int,
    isPowerSaveMode: Boolean,
    reduceTransparency: Boolean,
): Boolean = sdkInt >= Build.VERSION_CODES.S && !isPowerSaveMode && !reduceTransparency

fun isReducedMotionEnabled(context: Context): Boolean = try {
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    ) == 0f
} catch (_: SecurityException) {
    false
}

val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }
val LocalBackdropHazeState = staticCompositionLocalOf<HazeState?> { null }
val LocalReduceTransparency = staticCompositionLocalOf { false }
val LocalSetSelectionMode = staticCompositionLocalOf<(Boolean) -> Unit> { {} }
val LocalOpenInvoices = staticCompositionLocalOf<(() -> Unit)?> { null }
val LocalOpenPurchases = staticCompositionLocalOf<(() -> Unit)?> { null }
val LocalCurrentUser = staticCompositionLocalOf<UserProfile?> { null }
val LocalOpenAdminAccounts = staticCompositionLocalOf<(() -> Unit)?> { null }

@Composable
fun ProvideGlassEnvironment(
    hazeState: HazeState,
    backdropHazeState: HazeState? = null,
    reduceTransparency: Boolean = false,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalHazeState provides hazeState,
        LocalBackdropHazeState provides backdropHazeState,
        LocalReduceTransparency provides reduceTransparency,
        content = content,
    )
}

@Composable
fun GlassSurface(
    shape: Shape,
    modifier: Modifier = Modifier,
    tint: GlassTint = GlassTint.Neutral,
    hazeState: HazeState? = null,
    enabled: Boolean = true,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    val context = LocalContext.current
    val themeStyle = LocalAppThemeStyle.current
    val isFlat = themeStyle == AppThemeStyle.FLAT
    val reduceTransparency = LocalReduceTransparency.current
    val isPowerSave = remember(context) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        pm?.isPowerSaveMode == true
    }
    val canBlur = !isFlat && shouldUseGlassBlur(
        sdkInt = Build.VERSION.SDK_INT,
        isPowerSaveMode = isPowerSave,
        reduceTransparency = reduceTransparency,
    )
    val useBlur = hazeState != null && canBlur

    val backgroundColor = when {
        !enabled -> HitasColors.SurfaceSubtle
        isFlat -> when (tint) {
            GlassTint.Neutral -> HitasColors.FlatSurface
            GlassTint.Red -> HitasColors.AccentTint
            GlassTint.Black -> HitasColors.SurfaceMuted
        }
        !canBlur -> when (tint) {
            GlassTint.Neutral -> GlassTokens.FallbackNeutralBackground
            GlassTint.Red -> GlassTokens.FallbackRedBackground
            GlassTint.Black -> GlassTokens.FallbackBlackBackground
        }
        else -> when (tint) {
            GlassTint.Neutral -> GlassTokens.NeutralGlassBackground
            GlassTint.Red -> GlassTokens.RedGlassBackground
            GlassTint.Black -> GlassTokens.BlackGlassBackground
        }
    }

    val hazeStyle = remember(backgroundColor) {
        HazeStyle(
            backgroundColor = HitasColors.Background,
            blurRadius = GlassTokens.BlurRadius,
            tint = HazeTint(color = backgroundColor),
        )
    }

    val baseModifier = modifier
        .then(
            if (!isFlat && enabled) {
                Modifier.shadow(
                    elevation = 8.dp,
                    shape = shape,
                    ambientColor = HitasColors.GlassShadow,
                    spotColor = HitasColors.GlassShadow,
                )
            } else {
                Modifier
            },
        )
        .clip(shape)
        .then(
            if (useBlur && enabled) {
                Modifier.hazeEffect(
                    state = requireNotNull(hazeState),
                    style = hazeStyle,
                )
            } else {
                Modifier.background(backgroundColor)
            },
        )
        .then(
            if (!isFlat && enabled) {
                Modifier.drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(HitasColors.GlassInnerSheen, Color.Transparent),
                            startY = 0f,
                            endY = size.height * 0.26f,
                        ),
                    )
                }
            } else {
                Modifier
            },
        )
        .then(
            if (isFlat) {
                Modifier.border(1.dp, HitasColors.FlatBorder, shape)
            } else {
                Modifier.border(
                    width = GlassTokens.LiquidBorderWidth,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            HitasColors.GlassSpecularTop,
                            HitasColors.GlassSpecularMid,
                            HitasColors.GlassSpecularBottom,
                        ),
                    ),
                    shape = shape,
                )
            },
        )

    Box(
        modifier = baseModifier,
        contentAlignment = contentAlignment,
        content = content,
    )
}

/**
 * App backdrop adapting between multi-tone Liquid Glass ambient mist and crisp Flat theme.
 */
fun Modifier.liquidGlassBackdrop(): Modifier = composed {
    if (LocalAppThemeStyle.current == AppThemeStyle.FLAT) {
        this.background(HitasColors.FlatBackground)
    } else {
        this.drawBehind {
            drawRect(HitasColors.Background)
            val radius = size.maxDimension * 0.85f
            if (radius > 0f) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(HitasColors.GlassAmbientSky, Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.14f),
                        radius = radius,
                    ),
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(HitasColors.GlassAmbientLavender, Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.24f),
                        radius = radius,
                    ),
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(HitasColors.GlassAmbientMint, Color.Transparent),
                        center = Offset(size.width * 0.18f, size.height * 0.78f),
                        radius = radius,
                    ),
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(HitasColors.GlassAmbientPeach, Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.88f),
                        radius = radius,
                    ),
                )
            }
        }
    }
}

/**
 * 160° diagonal gradient surface in Liquid Glass mode, or crisp solid flat color in Flat mode.
 */
fun Modifier.gradientSurface(
    shape: Shape,
    startColor: Color,
    endColor: Color,
    shadowColor: Color = endColor.copy(alpha = 0.35f),
    shadowElevation: Dp = 8.dp,
): Modifier = composed {
    if (LocalAppThemeStyle.current == AppThemeStyle.FLAT) {
        this
            .clip(shape)
            .background(endColor)
    } else {
        this
            .shadow(
                elevation = shadowElevation,
                shape = shape,
                ambientColor = shadowColor,
                spotColor = shadowColor,
            )
            .clip(shape)
            .drawWithContent {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(startColor, endColor),
                        start = Offset(0f, 0f),
                        end = Offset(size.width * 0.36f, size.height),
                    ),
                )
                drawContent()
            }
    }
}

/**
 * 160° diagonal teal gradient surface with soft teal shadow.
 */
fun Modifier.tealGradientSurface(
    shape: Shape,
    endColor: Color = HitasColors.AccentGradientEnd,
    shadowElevation: Dp = 8.dp,
): Modifier = gradientSurface(
    shape = shape,
    startColor = HitasColors.AccentGradientStart,
    endColor = endColor,
    shadowColor = HitasColors.Accent.copy(alpha = 0.35f),
    shadowElevation = shadowElevation,
)
