package com.example.salemanager.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.salemanager.domain.catalog.DefaultCategories
import com.example.salemanager.domain.catalog.StockFilter
import com.example.salemanager.ui.theme.GlassTint
import com.example.salemanager.ui.theme.GlassTokens
import com.example.salemanager.ui.theme.HitasColors
import androidx.compose.foundation.clickable

val FilterLineVector: ImageVector by lazy {
    ImageVector.Builder("HitasFilterLineVector", 24.dp, 24.dp, 24f, 24f)
        .path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(4f, 6f)
            lineTo(20f, 6f)
            moveTo(7f, 12f)
            lineTo(17f, 12f)
            moveTo(10f, 18f)
            lineTo(14f, 18f)
        }
        .build()
}

@Composable
fun FilterActionButton(
    activeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val active = activeCount > 0
    val contentTint = if (active) HitasColors.OnAccentTint else HitasColors.Ink
    GlassSurface(
        modifier = modifier
            .height(GlassTokens.SearchHeight)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        tint = if (active) GlassTint.Red else GlassTint.Neutral,
        hazeState = LocalBackdropHazeState.current,
    ) {
        Row(
            modifier = Modifier
                .height(GlassTokens.SearchHeight)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = FilterLineVector,
                contentDescription = null,
                tint = contentTint,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "Lọc",
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = contentTint,
                ),
                maxLines = 1,
                softWrap = false,
            )
            if (active) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(HitasColors.Accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = activeCount.toString(),
                        color = HitasColors.OnAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
fun ActiveFilterStrip(
    labels: List<String>,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (labels.isEmpty()) return
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            labels.forEach { label ->
                Surface(
                    shape = CircleShape,
                    color = HitasColors.AccentTint,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = HitasColors.OnAccentTint,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
        TextButton(onClick = onClearAll) {
            Text(
                text = "Xóa lọc",
                color = HitasColors.Accent,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CatalogFilterSheet(
    showStockFilter: Boolean,
    selectedStock: StockFilter,
    onSelectStock: (StockFilter) -> Unit,
    categories: List<String>,
    selectedCategory: String?,
    onSelectCategory: (String?) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = HitasColors.Surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Bộ lọc", style = MaterialTheme.typography.headlineSmall)
                TextButton(onClick = onClearAll) {
                    Text("Đặt lại", color = HitasColors.Accent, fontWeight = FontWeight.SemiBold)
                }
            }

            if (showStockFilter) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Trạng thái tồn kho", style = MaterialTheme.typography.titleMedium, color = HitasColors.Ink)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StockFilter.entries.forEach { sf ->
                            FilterChip(
                                text = stockFilterLabel(sf),
                                selected = selectedStock == sf,
                                onClick = { onSelectStock(sf) },
                                isGlass = true,
                            )
                        }
                    }
                }
            }

            val mergedCategories = DefaultCategories.PRESETS
            if (mergedCategories.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Danh mục", style = MaterialTheme.typography.titleMedium, color = HitasColors.Ink)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            text = "Tất cả",
                            selected = selectedCategory == null,
                            onClick = { onSelectCategory(null) },
                            isGlass = true,
                        )
                        mergedCategories.forEach { cat ->
                            FilterChip(
                                text = cat,
                                selected = selectedCategory == cat,
                                onClick = { onSelectCategory(if (selectedCategory == cat) null else cat) },
                                isGlass = true,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            HitasPrimaryButton(
                text = "Áp dụng",
                onClick = onDismiss,
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

fun stockFilterLabel(sf: StockFilter): String = when (sf) {
    StockFilter.ALL -> "Tất cả"
    StockFilter.IN_STOCK -> "Còn hàng"
    StockFilter.OUT_OF_STOCK -> "Hết hàng"
    StockFilter.NEGATIVE -> "Tồn âm"
}
