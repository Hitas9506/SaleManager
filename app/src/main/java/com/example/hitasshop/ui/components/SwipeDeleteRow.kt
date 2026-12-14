package com.example.hitasshop.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.hitasshop.ui.theme.GlassTokens
import com.example.hitasshop.ui.theme.HitasColors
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
 * Light Liquid Glass snackbar host with crisp black text and bold Cyan undo button.
 */
@Composable
fun HitasSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    SnackbarHost(
        hostState = hostState,
        modifier = modifier,
    ) { data ->
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = HitasColors.Surface,
            border = BorderStroke(1.dp, HitasColors.Border),
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = data.visuals.message,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = HitasColors.Ink,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                data.visuals.actionLabel?.let { actionLabel ->
                    TextButton(onClick = { data.performAction() }) {
                        Text(
                            text = actionLabel,
                            color = HitasColors.Accent,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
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
