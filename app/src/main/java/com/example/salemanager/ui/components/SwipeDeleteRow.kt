package com.example.salemanager.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.salemanager.domain.TextFold
import com.example.salemanager.ui.theme.AppThemeStyle
import com.example.salemanager.ui.theme.GlassTokens
import com.example.salemanager.ui.theme.HitasColors
import com.example.salemanager.ui.theme.LocalAppThemeStyle
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Gmail / tdtstudentflow style progressive swipe-left-to-delete:
 * reveals the red delete strip strictly proportional to the horizontal swipe distance
 * so nothing is shown behind the card at rest and the red strip grows smoothly with the finger.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeDeleteRow(
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = GlassTokens.CardShape,
    content: @Composable () -> Unit,
) {
    var rowWidthPx by remember { mutableIntStateOf(0) }
    lateinit var dismissState: androidx.compose.material3.SwipeToDismissBoxState
    dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { target ->
            if (target == SwipeToDismissBoxValue.EndToStart && rowWidthPx > 0) {
                val draggedPx = -runCatching { dismissState.requireOffset() }.getOrDefault(0f)
                if (draggedPx >= rowWidthPx * 0.52f) {
                    onRequestDelete()
                }
            }
            false
        },
        positionalThreshold = { totalDistance -> totalDistance * 0.55f },
    )
    val density = LocalDensity.current

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier.onSizeChanged { rowWidthPx = it.width },
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            val offsetPx = runCatching { dismissState.requireOffset() }.getOrDefault(0f)
            val revealPx = (-offsetPx).coerceAtLeast(0f)
            Box(modifier = Modifier.fillMaxSize()) {
                if (revealPx > 1f) {
                    val revealDp = with(density) { revealPx.toDp() }
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .width(revealDp)
                            .fillMaxHeight()
                            .clip(shape)
                            .background(HitasColors.Danger),
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Xóa",
                            tint = Color.White,
                            modifier = Modifier
                                .padding(end = 20.dp)
                                .size(22.dp),
                        )
                    }
                }
            }
        },
        content = { content() },
    )
}

/**
 * Top-down floating capsule snackbar host that stays crisp & legible in both Liquid Glass
 * and Flat themes, honors Reduce Motion, supports horizontal (left/right) and upward swipe
 * to dismiss, and shows a semantic status dot.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HitasSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val reducedMotion = remember(context) { isReducedMotionEnabled(context) }
    val isLiquidGlass = LocalAppThemeStyle.current == AppThemeStyle.LIQUID_GLASS
    val currentData = hostState.currentSnackbarData

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
    ) {
        AnimatedContent(
            targetState = currentData,
            transitionSpec = {
                if (reducedMotion) {
                    fadeIn(tween(80)) togetherWith fadeOut(tween(80))
                } else {
                    (slideInVertically(tween(220)) { -it } + fadeIn(tween(180))) togetherWith
                        (slideOutVertically(tween(180)) { -it } + fadeOut(tween(140)))
                }
            },
            label = "HitasTopSnackbar",
        ) { data: SnackbarData? ->
            if (data != null) {
                val dismissState = rememberSwipeToDismissBoxState(
                    confirmValueChange = { value ->
                        if (value != SwipeToDismissBoxValue.Settled) {
                            data.dismiss()
                            true
                        } else {
                            false
                        }
                    },
                )
                var dragOffsetY by remember(data) { mutableFloatStateOf(0f) }

                SwipeToDismissBox(
                    state = dismissState,
                    backgroundContent = {},
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp)
                        .padding(horizontal = 4.dp),
                ) {
                    val dotColor = snackbarDotColor(data.visuals.message)
                    val shape = RoundedCornerShape(22.dp)
                    Surface(
                        shape = shape,
                        color = if (isLiquidGlass) HitasColors.GlassOpaqueSurface else HitasColors.Surface,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isLiquidGlass) HitasColors.GlassBorder else HitasColors.Border,
                        ),
                        shadowElevation = 10.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                translationY = dragOffsetY
                                alpha = (1f + dragOffsetY / 160f).coerceIn(0.35f, 1f)
                            }
                            .pointerInput(data) {
                                detectVerticalDragGestures(
                                    onDragEnd = {
                                        if (dragOffsetY < -36f) data.dismiss() else dragOffsetY = 0f
                                    },
                                    onDragCancel = { dragOffsetY = 0f },
                                    onVerticalDrag = { _, dragAmount ->
                                        val next = (dragOffsetY + dragAmount).coerceAtMost(0f)
                                        dragOffsetY = next
                                        if (next < -90f) data.dismiss()
                                    },
                                )
                            },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 56.dp)
                                .padding(
                                    start = 16.dp,
                                    end = if (data.visuals.actionLabel != null) 8.dp else 16.dp,
                                    top = 14.dp,
                                    bottom = 14.dp,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            StatusDot(color = dotColor, size = 10.dp)
                            Text(
                                text = data.visuals.message,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = 15.sp,
                                    lineHeight = 20.sp,
                                    color = HitasColors.Ink,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            data.visuals.actionLabel?.let { actionLabel ->
                                TextButton(onClick = { data.performAction() }) {
                                    Text(
                                        text = actionLabel,
                                        color = HitasColors.Accent,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun snackbarDotColor(message: String): Color {
    val folded = TextFold.fold(message)
    return when {
        folded.contains("khong") ||
            folded.contains("loi") ||
            folded.contains("that bai") ||
            folded.contains("da xoa") -> HitasColors.Danger
        folded.contains("het") ||
            folded.contains("thieu") ||
            folded.contains("canh bao") ||
            folded.contains("da khoa") -> HitasColors.Warning
        folded.contains("da luu") ||
            folded.contains("da them") ||
            folded.contains("da tao") ||
            folded.contains("da cap nhat") ||
            folded.contains("thanh cong") ||
            folded.contains("da nhap") ||
            folded.contains("da thu") ||
            folded.contains("da ban") ||
            folded.contains("da ghi no") ||
            folded.contains("da mo khoa") ||
            folded.contains("da chuyen") ||
            folded.contains("da gui") ||
            folded.contains("da sao chep") -> HitasColors.Positive
        else -> HitasColors.Accent
    }
}

/**
 * Displays a 5-second Undo Snackbar. If the user taps "Hoàn tác" within 5 seconds,
 * [onUndo] runs; otherwise the snackbar dismisses at 5 seconds and [onCommit] runs.
 */
suspend fun showUndoSnackbar(
    snackbarHostState: SnackbarHostState,
    message: String,
    durationMs: Long = 5_000L,
    onUndo: () -> Unit,
    onCommit: suspend () -> Unit = {},
) {
    snackbarHostState.currentSnackbarData?.dismiss()
    val result = withTimeoutOrNull(durationMs) {
        snackbarHostState.showSnackbar(
            message = message,
            actionLabel = "Hoàn tác",
            duration = SnackbarDuration.Indefinite,
        )
    }
    snackbarHostState.currentSnackbarData?.dismiss()
    if (result == SnackbarResult.ActionPerformed) {
        onUndo()
    } else {
        onCommit()
    }
}
