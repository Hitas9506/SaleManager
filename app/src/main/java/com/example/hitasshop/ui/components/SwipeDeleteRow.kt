package com.example.hitasshop.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.hitasshop.ui.theme.GlassTokens
import com.example.hitasshop.ui.theme.HitasColors
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Wraps a list item so swiping from right to left reveals a red "Xóa" action
 * and triggers [onRequestDelete] (typically opening a red [ConfirmActionDialog]).
 * The row snaps back immediately until confirmation so accidental swipes never delete data.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeDeleteRow(
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = GlassTokens.CardShape,
    content: @Composable () -> Unit,
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { target ->
            if (target == SwipeToDismissBoxValue.EndToStart) {
                onRequestDelete()
            }
            false
        },
        positionalThreshold = { totalDistance -> totalDistance * 0.30f },
    )

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .background(HitasColors.Danger)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Xóa",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "Xóa",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
        },
        content = { content() },
    )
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
