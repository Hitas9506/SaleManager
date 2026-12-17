package com.example.salemanager.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.salemanager.R
import com.example.salemanager.ui.theme.AppThemeStyle
import com.example.salemanager.ui.theme.GlassTint
import com.example.salemanager.ui.theme.GlassTokens
import com.example.salemanager.ui.theme.HitasColors
import com.example.salemanager.ui.theme.LocalAppThemeStyle

private val CameraGlyph: ImageVector by lazy {
    ImageVector.Builder("CameraGlyph", 24.dp, 24.dp, 24f, 24f)
        .apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(4f, 7f); lineTo(9f, 7f); lineTo(10.5f, 4.5f); lineTo(13.5f, 4.5f); lineTo(15f, 7f); lineTo(20f, 7f); curveTo(21.1f, 7f, 22f, 7.9f, 22f, 9f); lineTo(22f, 18f); curveTo(22f, 19.1f, 21.1f, 20f, 20f, 20f); lineTo(4f, 20f); curveTo(2.9f, 20f, 2f, 19.1f, 2f, 18f); lineTo(2f, 9f); curveTo(2f, 7.9f, 2.9f, 7f, 4f, 7f); close()
            }
            path(fill = SolidColor(HitasColors.Accent)) {
                moveTo(12f, 10f); curveTo(9.8f, 10f, 8f, 11.8f, 8f, 14f); curveTo(8f, 16.2f, 9.8f, 18f, 12f, 18f); curveTo(14.2f, 18f, 16f, 16.2f, 16f, 14f); curveTo(16f, 11.8f, 14.2f, 10f, 12f, 10f); close()
            }
        }.build()
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HitasCard(
    modifier: Modifier = Modifier,
    isWarning: Boolean = false,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = GlassTokens.CardShape
    val clickModifier = when {
        onLongClick != null -> Modifier.combinedClickable(
            onClick = onClick ?: {},
            onLongClick = onLongClick,
        )
        onClick != null -> Modifier.clickable(onClick = onClick)
        else -> Modifier
    }
    if (isWarning) {
        val cardModifier = modifier.fillMaxWidth().clip(shape).then(clickModifier)
        Surface(
            modifier = cardModifier,
            shape = shape,
            color = HitasColors.DangerTint,
            border = BorderStroke(if (selected) 2.dp else 0.5.dp, if (selected) HitasColors.Accent else HitasColors.Danger),
            shadowElevation = 2.dp,
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    } else {
        val isFlat = LocalAppThemeStyle.current == AppThemeStyle.FLAT
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .clip(shape)
                .then(clickModifier),
            shape = shape,
            color = if (isFlat) HitasColors.FlatSurface else HitasColors.ContentCard,
            border = BorderStroke(
                width = when {
                    selected -> 2.dp
                    isFlat -> 1.dp
                    else -> 0.75.dp
                },
                color = when {
                    selected -> HitasColors.Accent
                    isFlat -> HitasColors.FlatBorder
                    else -> HitasColors.ContentCardBorder
                },
            ),
            shadowElevation = if (isFlat) 0.dp else 1.5.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                content = content,
            )
        }
    }
}

@Composable
fun HitasInputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    errorText: String? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    var focused by remember { mutableStateOf(false) }
    val borderColor = when {
        errorText != null -> HitasColors.Accent
        focused -> HitasColors.Ink
        else -> HitasColors.Border
    }
    Column(modifier = modifier) {
        Surface(
            shape = GlassTokens.InputShape,
            color = if (enabled) HitasColors.Surface else HitasColors.SurfaceMuted,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (errorText != null) HitasColors.Accent else HitasColors.InkMuted,
                    ),
                )
                Spacer(Modifier.height(2.dp))
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    enabled = enabled,
                    singleLine = singleLine,
                    textStyle = MaterialTheme.typography.titleMedium.copy(
                        color = if (enabled) HitasColors.Ink else HitasColors.InkMuted,
                    ),
                    cursorBrush = SolidColor(HitasColors.Accent),
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focused = it.isFocused },
                    decorationBox = { innerTextField ->
                        if (value.isEmpty() && placeholder.isNotEmpty()) {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.typography.bodyMedium.copy(color = HitasColors.InkMuted),
                            )
                        }
                        innerTextField()
                    },
                )
            }
        }
        if (errorText != null) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodySmall.copy(color = HitasColors.Accent),
                modifier = Modifier.padding(start = 12.dp, top = 4.dp),
            )
        }
    }
}

@Composable
fun GlassCircleButton(
    onClick: () -> Unit,
    icon: ImageVector = Icons.AutoMirrored.Filled.ArrowBack,
    contentDescription: String = "Quay lại",
    tint: GlassTint = GlassTint.Neutral,
    iconTint: Color = HitasColors.Ink,
    size: Dp = GlassTokens.CircleButtonSize,
    modifier: Modifier = Modifier,
) {
    GlassSurface(
        shape = CircleShape,
        tint = tint,
        hazeState = LocalBackdropHazeState.current,
        modifier = modifier
            .size(size)
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier.size(size),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
fun GlassPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: GlassTint = GlassTint.Neutral,
    textColor: Color = HitasColors.Ink,
) {
    GlassSurface(
        shape = CircleShape,
        tint = tint,
        modifier = modifier
            .height(40.dp)
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = textColor,
                ),
            )
        }
    }
}

@Composable
fun HitasAlertBanner(
    text: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(14.dp)
    Surface(
        shape = shape,
        color = HitasColors.DangerTint,
        border = BorderStroke(1.dp, HitasColors.Danger.copy(alpha = 0.28f)),
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = "Cảnh báo",
                tint = HitasColors.Danger,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = HitasColors.OnDangerTint,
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
    val shape = GlassTokens.CardShape
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(shape)
            .clickable(onClick = onClick)
            .drawBehind {
                drawRoundRect(
                    color = HitasColors.Border,
                    cornerRadius = CornerRadius(GlassTokens.CardCorner.toPx(), GlassTokens.CardCorner.toPx()),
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
    val shape = CircleShape
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(GlassTokens.BottomActionHeight)
            .minimumInteractiveComponentSize()
            .then(
                if (enabled) {
                    Modifier.tealGradientSurface(shape = shape, shadowElevation = 8.dp)
                } else {
                    Modifier
                        .clip(shape)
                        .background(HitasColors.SurfaceSubtle)
                },
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = if (enabled) HitasColors.OnAccent else HitasColors.InkMuted,
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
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
                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 700f),
                    initialOffsetY = { it / 4 },
                ) + fadeIn(animationSpec = tween(120)),
                exit = slideOutVertically(
                    animationSpec = spring(dampingRatio = 0.92f, stiffness = 750f),
                    targetOffsetY = { it / 4 },
                ) + fadeOut(animationSpec = tween(100)),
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
                    .clickable(onClick = {
                        if (expanded) onExpandedChange(false)
                        onCameraClick()
                    }),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = CameraGlyph,
                    contentDescription = "Quét mã",
                    tint = HitasColors.OnAccent,
                    modifier = Modifier.size(24.dp),
                )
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
                if (selected) Modifier.background(HitasColors.GlassActivePill, pillShape) else Modifier,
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
        animationSpec = spring(dampingRatio = 0.88f, stiffness = 700f),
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
                if (expanded) Modifier.background(HitasColors.GlassActivePill, pillShape) else Modifier,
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
                        contentDescription = "Sale Manager Logo",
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
                    GlassCircleButton(
                        onClick = onActionClick,
                        icon = icon,
                        contentDescription = "Thêm",
                    )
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
    isGlass: Boolean = true,
) {
    val shape = RoundedCornerShape(GlassTokens.ChipCorner)
    if (isGlass) {
        GlassSurface(
            shape = shape,
            tint = if (selected) GlassTint.Black else GlassTint.Neutral,
            modifier = modifier
                .height(GlassTokens.ChipHeight)
                .minimumInteractiveComponentSize()
                .clip(shape)
                .clickable(onClick = onClick),
        ) {
            Box(
                modifier = Modifier
                    .height(GlassTokens.ChipHeight)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) HitasColors.Ink else HitasColors.InkMuted,
                    ),
                )
            }
        }
    } else {
        Surface(
            onClick = onClick,
            modifier = modifier
                .height(GlassTokens.ChipHeight)
                .minimumInteractiveComponentSize(),
            shape = shape,
            color = if (selected) HitasColors.AccentTint else HitasColors.Surface,
            border = if (!selected) BorderStroke(1.dp, HitasColors.Border) else BorderStroke(1.dp, HitasColors.Accent.copy(alpha = 0.45f)),
        ) {
            Box(
                modifier = Modifier
                    .height(GlassTokens.ChipHeight)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) HitasColors.OnAccentTint else HitasColors.Ink,
                    ),
                )
            }
        }
    }
}

@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "Tìm tên hàng, mã...",
    modifier: Modifier = Modifier,
    isGlass: Boolean = true,
) {
    if (isGlass) {
        GlassSurface(
            shape = CircleShape,
            tint = GlassTint.Neutral,
            hazeState = LocalBackdropHazeState.current,
            modifier = modifier
                .fillMaxWidth()
                .height(GlassTokens.SearchHeight),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(GlassTokens.SearchHeight)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = HitasColors.Ink,
                    modifier = Modifier.size(20.dp),
                )
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp,
                        color = HitasColors.Ink,
                    ),
                    cursorBrush = SolidColor(HitasColors.Accent),
                    modifier = Modifier.weight(1f),
                    decorationBox = { innerTextField ->
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 14.sp,
                                    color = HitasColors.InkSubtle,
                                ),
                            )
                        }
                        innerTextField()
                    },
                )
            }
        }
    } else {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(text = placeholder, color = HitasColors.InkMuted) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = HitasColors.InkMuted) },
            singleLine = true,
            shape = RoundedCornerShape(GlassTokens.SearchCorner),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = HitasColors.Surface,
                unfocusedContainerColor = HitasColors.Surface,
                unfocusedBorderColor = HitasColors.Border,
                focusedBorderColor = HitasColors.Ink,
                focusedLabelColor = HitasColors.Ink,
                unfocusedLabelColor = HitasColors.InkMuted,
            ),
            modifier = modifier.fillMaxWidth(),
        )
    }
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
        StockStatus.InStock -> Triple(HitasColors.PositiveTint, HitasColors.Positive, "Còn $quantity $unitName")
        StockStatus.LowStock -> Triple(HitasColors.WarningTint, HitasColors.OnWarningTint, "Sắp hết · Còn $quantity $unitName")
        StockStatus.OutOfStock -> Triple(HitasColors.AccentTint, HitasColors.OnAccentTint, "Hết hàng")
    }
    val icon = when (status) {
        StockStatus.LowStock, StockStatus.OutOfStock -> Icons.Default.Warning
        else -> null
    }
    Surface(
        modifier = modifier.height(24.dp),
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
fun HitasTintedButton(
    text: String,
    tintColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = GlassTokens.BottomActionHeight,
) {
    val shape = CircleShape
    val (startColor, endColor) = when (tintColor) {
        HitasColors.Positive -> HitasColors.PositiveGradientStart to HitasColors.PositiveGradientEnd
        HitasColors.Danger -> HitasColors.DangerGradientStart to HitasColors.DangerGradientEnd
        HitasColors.Warning -> HitasColors.WarningGradientStart to HitasColors.WarningGradientEnd
        else -> HitasColors.AccentGradientStart to HitasColors.AccentGradientEnd
    }
    Box(
        modifier = modifier
            .height(height)
            .minimumInteractiveComponentSize()
            .then(
                if (enabled) {
                    Modifier.gradientSurface(
                        shape = shape,
                        startColor = startColor,
                        endColor = endColor,
                        shadowElevation = 8.dp,
                    )
                } else {
                    Modifier
                        .clip(shape)
                        .background(HitasColors.SurfaceSubtle)
                },
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = if (enabled) HitasColors.OnAccent else HitasColors.InkMuted,
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(GlassTokens.BottomActionCorner)
    GlassSurface(
        shape = shape,
        tint = GlassTint.Black,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .height(GlassTokens.BottomActionHeight)
            .minimumInteractiveComponentSize()
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(GlassTokens.BottomActionHeight),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (enabled) HitasColors.Ink else HitasColors.InkMuted,
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun OutlinedPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
) {
    val shape = RoundedCornerShape(9999.dp)
    GlassSurface(
        shape = shape,
        tint = if (selected) GlassTint.Black else GlassTint.Neutral,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().height(48.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) HitasColors.OnAccent else HitasColors.Ink,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun HitasDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val isFlat = LocalAppThemeStyle.current == AppThemeStyle.FLAT
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        shape = GlassTokens.CardShape,
        containerColor = if (isFlat) HitasColors.FlatSurface else HitasColors.Surface,
        tonalElevation = 0.dp,
        shadowElevation = if (isFlat) 2.dp else 10.dp,
        border = if (isFlat) BorderStroke(1.dp, HitasColors.FlatBorder) else null,
        modifier = modifier.widthIn(min = 168.dp),
        content = content,
    )
}

@Composable
fun HitasDropdownMenuItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    DropdownMenuItem(
        text = {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = HitasColors.Ink,
                ),
            )
        },
        onClick = onClick,
        leadingIcon = icon?.let { ic ->
            {
                Icon(
                    imageVector = ic,
                    contentDescription = null,
                    tint = HitasColors.Ink,
                    modifier = Modifier.size(20.dp),
                )
            }
        },
        modifier = modifier,
    )
}
