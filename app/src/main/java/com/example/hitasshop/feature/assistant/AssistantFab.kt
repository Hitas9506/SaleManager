package com.example.hitasshop.feature.assistant

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.hitasshop.ui.components.SparkleVector
import com.example.hitasshop.ui.theme.HitasColors

@Composable
fun AssistantFab(
    visible: Boolean,
    onClick: () -> Unit,
) {
    if (!visible) return
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = HitasColors.Surface,
        border = BorderStroke(0.5.dp, HitasColors.Border),
        shadowElevation = 6.dp,
        modifier = Modifier
            .testTag("assistant_fab")
            .size(52.dp),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = SparkleVector,
                contentDescription = "Trợ lý AI",
                tint = HitasColors.Ink,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}
