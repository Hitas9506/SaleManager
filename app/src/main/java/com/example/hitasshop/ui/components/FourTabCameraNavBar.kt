package com.example.hitasshop.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.hitasshop.ui.theme.GlassTint
import com.example.hitasshop.ui.theme.GlassTokens
import com.example.hitasshop.ui.theme.HitasColors

val FourTabs = listOf(
    NavTab("overview", "Tổng quan", Icons.Default.Home),
    NavTab("sale", "Bán", Icons.Default.ShoppingCart),
    NavTab("stock", "Kho", Icons.AutoMirrored.Filled.List),
    NavTab("debts", "Công nợ", Icons.Default.Person),
)

private val CameraVector: ImageVector by lazy {
    ImageVector.Builder("FourTabCameraVector", 24.dp, 24.dp, 24f, 24f)
        .path(
            stroke = SolidColor(Color.White),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(4f, 8f)
            lineTo(7.5f, 8f)
            lineTo(9.2f, 5.5f)
            lineTo(14.8f, 5.5f)
            lineTo(16.5f, 8f)
            lineTo(20f, 8f)
            arcTo(2f, 2f, 0f, false, true, 22f, 10f)
            lineTo(22f, 18f)
            arcTo(2f, 2f, 0f, false, true, 20f, 20f)
            lineTo(4f, 20f)
            arcTo(2f, 2f, 0f, false, true, 2f, 18f)
            lineTo(2f, 10f)
            arcTo(2f, 2f, 0f, false, true, 4f, 8f)
            close()
            moveTo(12f, 10.5f)
            arcTo(3.5f, 3.5f, 0f, true, true, 11.99f, 10.5f)
            close()
        }
        .build()
}

@Composable
fun FourTabCameraNavBar(
    currentRoute: String?,
    onSelectRoute: (String) -> Unit,
    onCameraClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(GlassTokens.TabBarCorner),
            color = HitasColors.Surface.copy(alpha = 0.96f),
            border = BorderStroke(0.5.dp, HitasColors.Border),
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(GlassTokens.TabBarHeight),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(GlassTokens.TabBarHeight)
                    .padding(GlassTokens.TabBarPadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FourTabs.take(2).forEach { tab ->
                    FourTabItem(
                        tab = tab,
                        selected = currentRoute == tab.route,
                        onClick = { onSelectRoute(tab.route) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tab_${tab.route}"),
                    )
                }
                Spacer(Modifier.weight(0.9f))
                FourTabs.drop(2).forEach { tab ->
                    FourTabItem(
                        tab = tab,
                        selected = currentRoute == tab.route,
                        onClick = { onSelectRoute(tab.route) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tab_${tab.route}"),
                    )
                }
            }
        }

        GlassSurface(
            shape = CircleShape,
            tint = GlassTint.Red,
            modifier = Modifier
                .size(GlassTokens.CenterScanSize)
                .minimumInteractiveComponentSize()
                .testTag("nav_camera_button")
                .clip(CircleShape)
                .clickable(onClick = onCameraClick),
        ) {
            Box(
                modifier = Modifier.size(GlassTokens.CenterScanSize),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = CameraVector,
                    contentDescription = "Quét phiếu",
                    tint = HitasColors.OnAccent,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

@Composable
private fun FourTabItem(
    tab: NavTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(GlassTokens.TabItemCorner)
    val contentColor = if (selected) HitasColors.Accent else HitasColors.InkMuted
    val bgColor = if (selected) HitasColors.AccentTint else Color.Transparent

    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(shape)
            .background(bgColor)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = tab.icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = tab.label,
            color = contentColor,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
