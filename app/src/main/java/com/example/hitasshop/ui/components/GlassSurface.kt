package com.example.hitasshop.ui.components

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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.hitasshop.ui.theme.GlassTint
import com.example.hitasshop.ui.theme.GlassTokens
import com.example.hitasshop.ui.theme.HitasColors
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
    hazeState: HazeState? = LocalBackdropHazeState.current,
    enabled: Boolean = true,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    val context = LocalContext.current
    val reduceTransparency = LocalReduceTransparency.current
    val isPowerSave = remember(context) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        pm?.isPowerSaveMode == true
    }
    val useBlur = hazeState != null && shouldUseGlassBlur(
        sdkInt = Build.VERSION.SDK_INT,
        isPowerSaveMode = isPowerSave,
        reduceTransparency = reduceTransparency,
    )

    val backgroundColor = when {
        !enabled -> HitasColors.SurfaceSubtle
        useBlur -> when (tint) {
            GlassTint.Neutral -> GlassTokens.NeutralGlassBackground
            GlassTint.Red -> GlassTokens.RedGlassBackground
            GlassTint.Black -> GlassTokens.BlackGlassBackground
        }
        else -> when (tint) {
            GlassTint.Neutral -> GlassTokens.FallbackNeutralBackground
            GlassTint.Red -> GlassTokens.FallbackRedBackground
            GlassTint.Black -> GlassTokens.FallbackBlackBackground
        }
    }

    val hazeStyle = remember(backgroundColor) {
        HazeStyle(
            backgroundColor = Color.Transparent,
            blurRadius = GlassTokens.BlurRadius,
            tint = HazeTint(color = backgroundColor),
        )
    }

    val innerHighlightBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                GlassTokens.InnerHighlightTop,
                GlassTokens.InnerHighlightMid,
                GlassTokens.InnerHighlightBottom,
            ),
        )
    }

    val sheenBrush = remember(tint, enabled) {
        when {
            !enabled -> null
            tint == GlassTint.Neutral -> Brush.verticalGradient(
                0.0f to Color.White.copy(alpha = 0.42f),
                0.45f to Color.White.copy(alpha = 0.08f),
                1.0f to Color.Transparent,
            )
            else -> Brush.verticalGradient(
                0.0f to Color.White.copy(alpha = 0.24f),
                0.4f to Color.Transparent,
                1.0f to Color.Transparent,
            )
        }
    }

    val baseModifier = modifier
        .shadow(
            elevation = if (enabled) 10.dp else 0.dp,
            shape = shape,
            ambientColor = HitasColors.Shadow,
            spotColor = HitasColors.ShadowStrong,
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
        .then(if (sheenBrush != null) Modifier.background(sheenBrush) else Modifier)
        .border(GlassTokens.InnerHighlightWidth, innerHighlightBrush, shape)
        .border(GlassTokens.OuterBorderWidth, GlassTokens.OuterBorderColor, shape)

    Box(
        modifier = baseModifier,
        contentAlignment = contentAlignment,
        content = content,
    )
}

/**
 * Soft cool off-white ambient canvas behind glass layers so Haze blur refracts realistic light depth.
 */
fun Modifier.liquidGlassBackdrop(): Modifier = this.background(
    Brush.linearGradient(
        0.0f to Color(0xFFDCECF8),
        0.35f to Color(0xFFEBF3F9),
        0.70f to Color(0xFFE3EEF7),
        1.0f to Color(0xFFD9EAF6),
    ),
)
