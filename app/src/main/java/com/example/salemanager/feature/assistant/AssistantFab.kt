package com.example.salemanager.feature.assistant

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.salemanager.ui.components.GlassSurface
import com.example.salemanager.ui.components.LocalHazeState
import com.example.salemanager.ui.components.SparkleVector
import com.example.salemanager.ui.theme.HitasColors

@Composable
fun AssistantFab(
    visible: Boolean,
    onClick: () -> Unit,
) {
    if (!visible) return
    GlassSurface(
        shape = CircleShape,
        hazeState = LocalHazeState.current,
        modifier = Modifier
            .testTag("assistant_fab")
            .size(52.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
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
