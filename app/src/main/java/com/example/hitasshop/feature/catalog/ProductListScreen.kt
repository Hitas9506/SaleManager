package com.example.hitasshop.feature.catalog

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.hitasshop.domain.VndFormat
import com.example.hitasshop.ui.components.FilterChip
import com.example.hitasshop.ui.components.GlassCircleButton
import com.example.hitasshop.ui.components.HitasCard
import com.example.hitasshop.ui.components.LocalHazeState
import com.example.hitasshop.ui.components.SearchField
import com.example.hitasshop.ui.theme.HitasColors
import com.example.hitasshop.ui.theme.TabularNumberStyle
import dev.chrisbanes.haze.hazeSource

@Composable
fun ProductListScreen(
    onAdd: () -> Unit,
    onEdit: (String) -> Unit,
    viewModel: ProductListViewModel = hiltViewModel(),
) {
    val rows by viewModel.items.collectAsState()
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Tất cả") }

    val categories = remember(rows) {
        listOf("Tất cả") + rows.map { it.product.category }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val filtered = remember(rows, query, selectedCategory) {
        rows.filter { row ->
            val matchCat = selectedCategory == "Tất cả" || row.product.category == selectedCategory
            val q = query.trim()
            val matchQuery = q.isEmpty() ||
                row.product.name.contains(q, ignoreCase = true) ||
                row.product.supplierCodes.values.any { it.contains(q, ignoreCase = true) }
            matchCat && matchQuery
        }
    }

    val hazeState = LocalHazeState.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(HitasColors.Background),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .then(if (hazeState != null) Modifier.hazeSource(hazeState) else Modifier),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = statusTop + 178.dp,
                bottom = navBottom + 120.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(filtered, key = { it.product.id }) { row ->
                val p = row.product
                val costUnit = p.currentCost?.let { c -> p.units.find { it.id == c.unitId }?.name }
                val costLabel = p.currentCost?.let { c ->
                    "${VndFormat.format(c.amount)} đ" + (costUnit?.let { "/$it" } ?: "")
                } ?: "Chưa có giá vốn"
                val isAlert = row.negativeStock || p.stockBase <= 0L
                val fillFraction = when {
                    p.stockBase <= 0L -> 0.12f
                    p.stockBase >= 2000L -> 0.85f
                    else -> (p.stockBase / 2500f).coerceIn(0.18f, 0.85f)
                }

                HitasCard(onClick = { onEdit(p.id) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = p.name,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = costLabel,
                            style = TabularNumberStyle,
                            textAlign = TextAlign.End,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(HitasColors.SurfaceMuted),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fillFraction)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(if (isAlert) HitasColors.Accent else HitasColors.Positive),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isAlert) {
                            Surface(
                                shape = CircleShape,
                                color = HitasColors.AccentTint,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        Icons.Default.Warning,
                                        contentDescription = "Cảnh báo tồn",
                                        tint = HitasColors.OnAccentTint,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = if (row.negativeStock) "Còn ${row.stockText}" else "Hết hàng",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = HitasColors.OnAccentTint,
                                            fontWeight = FontWeight.Medium,
                                        ),
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "Còn ${row.stockText}",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = HitasColors.Positive,
                                    fontWeight = FontWeight.Medium,
                                ),
                            )
                        }
                        Text(
                            text = "${p.units.size} đơn vị bán",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Kho hàng", style = MaterialTheme.typography.headlineMedium)
                GlassCircleButton(
                    onClick = onAdd,
                    icon = Icons.Default.Add,
                    contentDescription = "Thêm hàng",
                )
            }

            SearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = "Tìm tên hàng, mã...",
                isGlass = true,
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        text = cat,
                        selected = cat == selectedCategory,
                        onClick = { selectedCategory = cat },
                        isGlass = true,
                    )
                }
            }
        }
    }
}
