package com.example.hitasshop.feature.parties

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.hitasshop.domain.VndFormat
import com.example.hitasshop.domain.model.PartyType
import com.example.hitasshop.domain.model.PriceTier
import com.example.hitasshop.ui.components.CategorySwatch
import com.example.hitasshop.ui.components.FilterChip
import com.example.hitasshop.ui.components.HitasAlertBanner
import com.example.hitasshop.ui.components.HitasCard
import com.example.hitasshop.ui.components.LocalHazeState
import com.example.hitasshop.ui.components.SearchField
import com.example.hitasshop.ui.components.StatusDot
import com.example.hitasshop.ui.theme.HitasColors
import com.example.hitasshop.ui.theme.TabularNumberStyle
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.launch

@Composable
fun DebtsScreen(
    onSelectParty: (PartyType, String) -> Unit,
    onOpenPriceImport: (() -> Unit)? = null,
    viewModel: PartyListViewModel = hiltViewModel(),
    quickPayViewModel: QuickPayViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val payState by quickPayViewModel.state.collectAsState()
    val scope = rememberCoroutineScope()

    val hazeState = LocalHazeState.current
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var quickAddType by remember { mutableStateOf<PartyType?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }

    val quickAddLabel = if (state.segment == PartySegment.CUSTOMERS) "Thêm khách" else "Thêm NCC"
    val totalLabel = if (state.segment == PartySegment.CUSTOMERS) {
        "Tổng phải thu: ${VndFormat.format(state.total)} đ"
    } else {
        "Tổng phải trả: ${VndFormat.format(state.total)} đ"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(HitasColors.Background)
            .then(if (hazeState != null) Modifier.hazeSource(hazeState) else Modifier)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Công nợ",
                style = MaterialTheme.typography.headlineLarge,
                color = HitasColors.Ink,
            )
            OutlinedButton(
                onClick = {
                    infoMessage = null
                    quickAddType = if (state.segment == PartySegment.CUSTOMERS) {
                        PartyType.CUSTOMER
                    } else {
                        PartyType.SUPPLIER
                    }
                },
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.testTag("quick_add_party"),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = HitasColors.Accent),
            ) {
                Text(quickAddLabel, fontWeight = FontWeight.SemiBold)
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(48.dp),
            shape = RoundedCornerShape(24.dp),
            color = HitasColors.SurfaceMuted,
            border = BorderStroke(0.5.dp, HitasColors.Border),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf(
                    PartySegment.CUSTOMERS to "Khách hàng",
                    PartySegment.SUPPLIERS to "Nhà cung cấp",
                ).forEach { (seg, label) ->
                    val selected = state.segment == seg
                    val itemShape = RoundedCornerShape(20.dp)
                    Surface(
                        shape = itemShape,
                        color = if (selected) HitasColors.Surface else Color.Transparent,
                        shadowElevation = if (selected) 2.dp else 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .minimumInteractiveComponentSize()
                            .clip(itemShape)
                            .clickable { viewModel.setSegment(seg) },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) HitasColors.Accent else HitasColors.InkMuted,
                                ),
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        SearchField(
            value = state.query,
            onValueChange = viewModel::setQuery,
            placeholder = "Tìm tên khách hoặc nhà cung cấp...",
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = totalLabel,
                style = TabularNumberStyle.copy(fontWeight = FontWeight.SemiBold),
                color = if (state.total > 0L) HitasColors.Accent else HitasColors.InkMuted,
            )
            if (state.segment == PartySegment.SUPPLIERS && onOpenPriceImport != null) {
                TextButton(onClick = onOpenPriceImport) {
                    Text("Nhập bảng giá", color = HitasColors.Accent, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        infoMessage?.let { msg ->
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                HitasAlertBanner(text = msg)
            }
        }
        state.error?.let { err ->
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                HitasAlertBanner(text = err)
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .testTag("party_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = navBottom + 120.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(state.rows, key = { it.id }) { row ->
                PartyDebtRowCard(
                    row = row,
                    onClick = { onSelectParty(row.type, row.id) },
                    onCycleTier = {
                        scope.launch { viewModel.cycleTier(row.id) }
                    },
                    onPayClick = { quickPayViewModel.openFor(row) },
                )
            }
        }
    }

    quickAddType?.let { type ->
        val quickAddVm = remember(type) { viewModel.newQuickAddViewModel(type) }
        PartyQuickAddSheet(
            viewModel = quickAddVm,
            onDone = { res ->
                quickAddType = null
                infoMessage = if (res is PartyQuickAddResult.Existing) {
                    "Đã có trong danh sách"
                } else {
                    null
                }
            },
            onDismiss = { quickAddType = null },
        )
    }

    if (payState.party != null) {
        PaySheet(
            state = payState,
            onSelectPreset = quickPayViewModel::applyPreset,
            onAmountChange = quickPayViewModel::setAmountText,
            onNoteChange = quickPayViewModel::setNote,
            onSubmit = {
                scope.launch {
                    quickPayViewModel.submit()
                }
            },
            onDismiss = quickPayViewModel::dismiss,
        )
    }
}

@Composable
private fun PartyDebtRowCard(
    row: PartyRow,
    onClick: () -> Unit,
    onCycleTier: () -> Unit,
    onPayClick: () -> Unit,
) {
    HitasCard(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CategorySwatch(
                category = row.type.name,
                name = row.name,
                size = 42.dp,
                cornerRadius = 12.dp,
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = row.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = HitasColors.Ink,
                )
                if (row.phone.isNotBlank()) {
                    Text(
                        text = row.phone,
                        style = MaterialTheme.typography.bodySmall,
                        color = HitasColors.InkMuted,
                    )
                }
                row.tier?.let { tier ->
                    FilterChip(
                        text = tierLabel(tier),
                        selected = true,
                        onClick = onCycleTier,
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatusDot(
                        color = if (row.balance > 0L) HitasColors.Accent else HitasColors.Positive,
                        size = 6.dp,
                    )
                    Text(
                        text = if (row.balance > 0L) "${VndFormat.format(row.balance)} đ" else "0 đ",
                        style = TabularNumberStyle.copy(fontWeight = FontWeight.Bold),
                        color = if (row.balance > 0L) HitasColors.Accent else HitasColors.InkMuted,
                    )
                }
                OutlinedButton(
                    onClick = onPayClick,
                    enabled = row.balance > 0L,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (row.balance > 0L) HitasColors.Accent else HitasColors.InkMuted,
                    ),
                ) {
                    Text(if (row.type == PartyType.CUSTOMER) "Thu" else "Trả")
                }
            }
        }
    }
}

private fun tierLabel(tier: PriceTier): String = when (tier) {
    PriceTier.RETAIL -> "Lẻ"
    PriceTier.CONTRACTOR -> "Thợ"
    PriceTier.WALK_IN -> "Vãng lai"
}
