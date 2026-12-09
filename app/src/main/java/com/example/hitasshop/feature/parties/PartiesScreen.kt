package com.example.hitasshop.feature.parties

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.hitasshop.domain.VndFormat
import com.example.hitasshop.domain.model.PartyType
import com.example.hitasshop.ui.components.HitasCard
import com.example.hitasshop.ui.components.GlassSurface
import com.example.hitasshop.ui.theme.GlassTint
import com.example.hitasshop.ui.theme.HitasColors
import com.example.hitasshop.ui.theme.TabularNumberStyle

@Composable
fun PartiesScreen(
    onSelectParty: (PartyType, String) -> Unit,
    onBack: () -> Unit = {},
    viewModel: PartiesViewModel = hiltViewModel(),
) {
    var tab by remember { mutableIntStateOf(0) }
    val customers by viewModel.customersOwing.collectAsState()
    val suppliers by viewModel.suppliersOwed.collectAsState()
    val totalReceivable by viewModel.totalReceivable.collectAsState()
    val totalPayable by viewModel.totalPayable.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(HitasColors.Background)
            .statusBarsPadding(),
    ) {
        Text(
            text = "Công nợ",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SegmentTab(
                title = "Khách nợ · ${VndFormat.format(totalReceivable)} đ",
                selected = tab == 0,
                onClick = { tab = 0 },
                modifier = Modifier.weight(1f),
            )
            SegmentTab(
                title = "Nợ NCC · ${VndFormat.format(totalPayable)} đ",
                selected = tab == 1,
                onClick = { tab = 1 },
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (tab == 0) {
                items(customers, key = { it.id }) { c ->
                    HitasCard(onClick = { onSelectParty(PartyType.CUSTOMER, c.id) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(c.name, style = MaterialTheme.typography.titleMedium)
                                if (c.phone.isNotBlank()) Text(c.phone, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                text = "${VndFormat.format(c.balance)} đ",
                                style = TabularNumberStyle.copy(color = HitasColors.Accent, fontWeight = FontWeight.Bold),
                                textAlign = TextAlign.End,
                            )
                        }
                    }
                }
            } else {
                items(suppliers, key = { it.id }) { s ->
                    HitasCard(onClick = { onSelectParty(PartyType.SUPPLIER, s.id) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(s.name, style = MaterialTheme.typography.titleMedium)
                                if (s.phone.isNotBlank()) Text(s.phone, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                text = "${VndFormat.format(s.balance)} đ",
                                style = TabularNumberStyle.copy(fontWeight = FontWeight.Bold),
                                textAlign = TextAlign.End,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SegmentTab(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (selected) {
        Surface(onClick = onClick, modifier = modifier, shape = CircleShape, color = HitasColors.Ink) {
            TabLabel(title, true)
        }
    } else {
        GlassSurface(modifier = modifier.clickable(onClick = onClick), shape = CircleShape, tint = GlassTint.Neutral) {
            TabLabel(title, false)
        }
    }
}

@Composable
private fun TabLabel(title: String, selected: Boolean) {
    Text(
        text = title,
        style = MaterialTheme.typography.bodySmall.copy(
            fontWeight = FontWeight.SemiBold,
            color = if (selected) Color.White else HitasColors.Ink,
        ),
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
    )
}
