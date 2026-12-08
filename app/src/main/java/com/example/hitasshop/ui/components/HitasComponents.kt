package com.example.hitasshop.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import com.example.hitasshop.ui.theme.GlassTint
import com.example.hitasshop.ui.theme.GlassTokens
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Close

import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.zIndex
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.sp
import com.example.hitasshop.R
import com.example.hitasshop.ui.theme.HitasColors


private val CameraGlyph: ImageVector by lazy {
    ImageVector.Builder("CameraGlyph", 24.dp, 24.dp, 24f, 24f)
        .apply {
            path(fill = androidx.compose.ui.graphics.SolidColor(Color.White)) {
                moveTo(4f, 7f); lineTo(9f, 7f); lineTo(10.5f, 4.5f); lineTo(13.5f, 4.5f); lineTo(15f, 7f); lineTo(20f, 7f); curveTo(21.1f, 7f, 22f, 7.9f, 22f, 9f); lineTo(22f, 18f); curveTo(22f, 19.1f, 21.1f, 20f, 20f, 20f); lineTo(4f, 20f); curveTo(2.9f, 20f, 2f, 19.1f, 2f, 18f); lineTo(2f, 9f); curveTo(2f, 7.9f, 2.9f, 7f, 4f, 7f); close()
            }
            path(fill = androidx.compose.ui.graphics.SolidColor(HitasColors.Accent)) { moveTo(12f, 10f); curveTo(9.8f, 10f, 8f, 11.8f, 8f, 14f); curveTo(8f, 16.2f, 9.8f, 18f, 12f, 18f); curveTo(14.2f, 18f, 16f, 16.2f, 16f, 14f); curveTo(16f, 11.8f, 14.2f, 10f, 12f, 10f); close() }
        }.build()
}

@Composable
fun HitasCard(
    modifier: Modifier = Modifier,
    isWarning: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val bg = if (isWarning) HitasColors.AccentTint else HitasColors.GlassStrong
    val border = if (isWarning) HitasColors.Accent else HitasColors.GlassBorder
    val shape = RoundedCornerShape(14.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clip(shape).clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = bg,
        border = BorderStroke(1.dp, border),
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun HitasAlertBanner(
    text: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    HitasCard(
        modifier = modifier,
        isWarning = true,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = "Cảnh báo",
                tint = HitasColors.Accent,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = HitasColors.Ink,
            )
        }
    }
}

@Composable
fun HitasDashedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(shape)
            .clickable(onClick = onClick)
            .drawBehind {
                drawRoundRect(
                    color = HitasColors.Border,
                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                    style = Stroke(
                        width = 1.2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f),
                    ),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = HitasColors.InkMuted,
        )
    }
}

@Composable
fun HitasPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = HitasColors.Accent,
            contentColor = HitasColors.OnAccent,
            disabledContainerColor = HitasColors.SurfaceSubtle,
            disabledContentColor = HitasColors.InkMuted,
        ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) HitasColors.OnAccent else HitasColors.InkMuted,
            ),
        )
    }
}

data class NavTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
)

val HitasBottomTabs = listOf(
    NavTab("dashboard", "Tổng quan", Icons.Default.Home),
    NavTab("sale", "Bán", Icons.Default.ShoppingCart),
    NavTab("catalog", "Kho", Icons.AutoMirrored.Filled.List),
)

private data class AddTileItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val iconBg: Color,
)

private val AddSheetItems = listOf(
    AddTileItem("purchase", "Nhập hàng", Icons.Default.ShoppingCart, HitasColors.PositiveTint),
    AddTileItem("customer/new", "Khách hàng", Icons.Default.Person, HitasColors.InfoTint),
    AddTileItem("supplier/new", "Nhà cung cấp", Icons.Default.Person, HitasColors.WarningTint),
    AddTileItem("import/prices", "Nạp bảng giá", Icons.AutoMirrored.Filled.List, HitasColors.PinkTint),
    AddTileItem("import/stock", "Nạp tồn kho", Icons.AutoMirrored.Filled.List, HitasColors.PurpleTint),
)

@Composable
fun FloatingPillNavBar(
    currentRoute: String?,
    onSelectRoute: (String) -> Unit,
    onAssistantClick: () -> Unit,
    onCameraClick: () -> Unit = {},
    expanded: Boolean = false,
    onExpandedChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val reducedMotion = remember(context) { isReducedMotionEnabled(context) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (reducedMotion) {
            if (expanded) {
                AddSheetGrid(
                    onItemClick = { route ->
                        onExpandedChange(false)
                        onSelectRoute(route)
                    },
                )
                Spacer(Modifier.height(10.dp))
            }
        } else {
            AnimatedVisibility(
                visible = expanded,
                enter = slideInVertically(
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f),
                    initialOffsetY = { it / 3 },
                ) + fadeIn(animationSpec = spring(stiffness = 420f)),
                exit = slideOutVertically(
                    animationSpec = spring(dampingRatio = 0.9f, stiffness = 500f),
                    targetOffsetY = { it / 3 },
                ) + fadeOut(animationSpec = spring(stiffness = 500f)),
            ) {
                Column {
                    AddSheetGrid(
                        onItemClick = { route ->
                            onExpandedChange(false)
                            onSelectRoute(route)
                        },
                    )
                    Spacer(Modifier.height(10.dp))
                }
            }
        }

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            GlassSurface(
                shape = RoundedCornerShape(GlassTokens.TabBarCorner),
                tint = GlassTint.Neutral,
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
                    HitasBottomTabs.take(2).forEach { tab ->
                        NavTabItem(
                            tab = tab,
                            selected = currentRoute == tab.route,
                            onClick = {
                                if (expanded) onExpandedChange(false)
                                onSelectRoute(tab.route)
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    NavTabItem(
                        tab = HitasBottomTabs[2],
                        selected = currentRoute == HitasBottomTabs[2].route,
                        onClick = {
                            if (expanded) onExpandedChange(false)
                            onSelectRoute(HitasBottomTabs[2].route)
                        },
                        modifier = Modifier.weight(1f),
                    )
                    AddTabButton(
                        expanded = expanded,
                        reducedMotion = reducedMotion,
                        onClick = { onExpandedChange(!expanded) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            GlassSurface(
                shape = CircleShape,
                tint = GlassTint.Red,
                modifier = Modifier
                    .size(GlassTokens.CenterScanSize)
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable(onClick = {
                        if (expanded) onExpandedChange(false)
                        onCameraClick()
                    }),
            ) {
                Box(
                    modifier = Modifier.size(GlassTokens.CenterScanSize),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = CameraGlyph,
                        contentDescription = "Quét mã",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AddSheetGrid(
    onItemClick: (String) -> Unit,
) {
    GlassSurface(
        shape = RoundedCornerShape(GlassTokens.AddSheetCorner),
        tint = GlassTint.Neutral,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("add_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(GlassTokens.AddSheetPadding),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val rows = AddSheetItems.chunked(3)
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    rowItems.forEach { item ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(GlassTokens.AddTileHeight)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(GlassTokens.AddTileCorner))
                                .background(Color.White.copy(alpha = 0.40f))
                                .clickable { onItemClick(item.route) }
                                .padding(horizontal = 6.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(GlassTokens.AddTileIconSize)
                                    .clip(RoundedCornerShape(GlassTokens.AddTileIconCorner))
                                    .background(item.iconBg),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = HitasColors.Ink,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = HitasColors.Ink,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    repeat(3 - rowItems.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun NavTabItem(
    tab: NavTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentColor = if (selected) HitasColors.Accent else HitasColors.Ink
    val pillShape = RoundedCornerShape(GlassTokens.TabItemCorner)
    Column(
        modifier = modifier
            .height(56.dp)
            .minimumInteractiveComponentSize()
            .clip(pillShape)
            .then(
                if (selected) Modifier.background(Color.White.copy(alpha = 0.55f), pillShape) else Modifier,
            )
            .semantics {
                role = Role.Tab
                this.selected = selected
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = tab.icon,
            contentDescription = tab.label,
            tint = contentColor,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = tab.label,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 10.5.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AddTabButton(
    expanded: Boolean,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 45f else 0f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f),
        label = "add_rotation",
    )
    val effectiveRotation = if (reducedMotion) (if (expanded) 45f else 0f) else rotation
    val contentColor = if (expanded) HitasColors.Accent else HitasColors.Ink
    val pillShape = RoundedCornerShape(GlassTokens.TabItemCorner)
    Column(
        modifier = modifier
            .height(56.dp)
            .minimumInteractiveComponentSize()
            .testTag("nav_add_button")
            .clip(pillShape)
            .then(
                if (expanded) Modifier.background(Color.White.copy(alpha = 0.55f), pillShape) else Modifier,
            )
            .semantics {
                stateDescription = if (expanded) "Đang mở" else "Đang đóng"
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Default.Add,
            contentDescription = if (expanded) "Đóng bảng Thêm" else "Mở bảng Thêm",
            tint = contentColor,
            modifier = Modifier.size(20.dp).rotate(effectiveRotation),
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "Thêm",
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 10.5.sp,
                fontWeight = if (expanded) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
            ),
            maxLines = 1,
        )
    }
}

@Composable
fun AppHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionIcon: ImageVector? = Icons.Default.Add,
    onActionClick: (() -> Unit)? = null,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = HitasColors.Surface,
        border = BorderStroke(0.5.dp, HitasColors.Border),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .border(0.5.dp, HitasColors.Border, RoundedCornerShape(8.dp))
                        .background(HitasColors.Surface),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_hitas_logo),
                        contentDescription = "HitasShop Logo",
                        modifier = Modifier.size(34.dp),
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineLarge,
                )
            }
            actionIcon?.let { icon ->
                if (onActionClick != null) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(9999.dp))
                            .background(HitasColors.Ink)
                            .clickable(onClick = onActionClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = "Thêm",
                            tint = HitasColors.OnAccent,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FilterChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = if (selected) {
        Pair(HitasColors.Ink, HitasColors.OnAccent)
    } else {
        Pair(HitasColors.Surface, HitasColors.Ink)
    }
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(9999.dp),
        color = colors.first,
        border = if (!selected) BorderStroke(1.dp, HitasColors.Border) else null,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.SemiBold,
                color = colors.second,
            ),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "Tìm tên hàng, mã...",
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(text = placeholder, color = HitasColors.InkMuted) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = HitasColors.InkMuted) },
        singleLine = true,
        shape = RoundedCornerShape(9999.dp),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = HitasColors.Border,
            focusedBorderColor = HitasColors.Ink,
            focusedLabelColor = HitasColors.Ink,
            unfocusedLabelColor = HitasColors.InkMuted,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}

enum class StockStatus { InStock, LowStock, OutOfStock }

@Composable
fun StockBadge(
    quantity: Long,
    unitName: String,
    status: StockStatus,
    modifier: Modifier = Modifier,
) {
    val (bg, textColor, text) = when (status) {
        StockStatus.InStock -> Triple(HitasColors.PositiveTint, HitasColors.OnPositiveTint, "Còn $quantity $unitName")
        StockStatus.LowStock -> Triple(HitasColors.WarningTint, HitasColors.OnWarningTint, "Sắp hết · Còn $quantity $unitName")
        StockStatus.OutOfStock -> Triple(HitasColors.AccentTint, HitasColors.OnAccentTint, "Hết hàng")
    }
    val icon = when (status) {
        StockStatus.LowStock -> Icons.Default.Warning
        StockStatus.OutOfStock -> Icons.Default.Close
        else -> null
    }
    Surface(
        modifier = modifier
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .height(24.dp),
        shape = RoundedCornerShape(9999.dp),
        color = bg,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            icon?.let {
                Icon(
                    imageVector = it,
                    contentDescription = "Cảnh báo",
                    tint = textColor,
                    modifier = Modifier.size(12.dp),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Medium,
                    color = textColor,
                ),
            )
        }
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = RoundedCornerShape(9999.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (enabled) HitasColors.Ink else HitasColors.SurfaceSubtle,
            contentColor = if (enabled) HitasColors.OnAccent else HitasColors.InkMuted,
        ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) HitasColors.OnAccent else HitasColors.InkMuted,
            ),
        )
    }
}

@Composable
fun OutlinedPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
) {
    val colors = if (selected) {
        ButtonDefaults.buttonColors(
            containerColor = HitasColors.Ink,
            contentColor = HitasColors.OnAccent,
        )
    } else {
        ButtonDefaults.buttonColors(
            containerColor = HitasColors.Surface,
            contentColor = HitasColors.Ink,
        )
    }
    Button(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = RoundedCornerShape(9999.dp),
        colors = colors,
        border = if (!selected) BorderStroke(1.dp, HitasColors.Border) else null,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold,
                color = if (selected) HitasColors.OnAccent else HitasColors.Ink,
            ),
        )
    }
}

