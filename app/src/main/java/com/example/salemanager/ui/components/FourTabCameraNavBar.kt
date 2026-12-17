package com.example.salemanager.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
import com.example.salemanager.ui.theme.AppThemeStyle
import com.example.salemanager.ui.theme.GlassTint
import com.example.salemanager.ui.theme.GlassTokens
import com.example.salemanager.ui.theme.HitasColors
import com.example.salemanager.ui.theme.LocalAppThemeStyle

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
            .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        GlassSurface(
            shape = CircleShape,
            hazeState = LocalHazeState.current,
            modifier = Modifier
                .fillMaxWidth()
                .height(GlassTokens.TabBarHeight),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(GlassTokens.TabBarHeight)
                    .padding(horizontal = GlassTokens.TabBarPadding),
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

        Box(
            modifier = Modifier
                .size(GlassTokens.CenterScanSize)
                .minimumInteractiveComponentSize()
                .testTag("nav_camera_button")
                .tealGradientSurface(
                    shape = CircleShape,
                    endColor = HitasColors.AccentCameraEnd,
                    shadowElevation = 10.dp,
                )
                .clickable(onClick = onCameraClick),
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

@Composable
private fun FourTabItem(
    tab: NavTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isFlat = LocalAppThemeStyle.current == AppThemeStyle.FLAT
    val contentColor by animateColorAsState(
        targetValue = if (selected) HitasColors.Accent else HitasColors.Ink,
        animationSpec = tween(130),
        label = "nav_tab_tint_${tab.route}",
    )

    Box(
        modifier = modifier.fillMaxHeight(),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .then(
                    if (selected && !isFlat) {
                        Modifier.shadow(
                            elevation = 4.dp,
                            shape = CircleShape,
                            ambientColor = HitasColors.GlassShadow,
                            spotColor = HitasColors.GlassShadow,
                        )
                    } else {
                        Modifier
                    },
                )
                .clip(CircleShape)
                .then(
                    when {
                        selected && isFlat -> Modifier.background(HitasColors.FlatActiveTab)
                        selected -> Modifier.background(HitasColors.GlassActivePill)
                        else -> Modifier
                    },
                )
                .selectable(selected = selected, role = Role.Tab, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = tab.icon,
                contentDescription = tab.label,
                tint = contentColor,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}
