package com.example.hitasshop.feature.sale

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.hitasshop.domain.model.Customer
import com.example.hitasshop.ui.components.SearchField
import com.example.hitasshop.ui.theme.HitasColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerPicker(
    selectedCustomer: Customer?,
    customers: List<Customer>,
    customerQuery: String,
    customerMatches: List<Customer>,
    canQuickAdd: Boolean,
    onQueryChange: (String) -> Unit,
    onSelect: (String?) -> Unit,
    onQuickAdd: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var sheetOpen by remember { mutableStateOf(false) }

    Surface(
        onClick = { sheetOpen = true },
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = HitasColors.Surface,
        border = BorderStroke(1.dp, HitasColors.Border),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (selectedCustomer == null) "Khách lẻ" else selectedCustomer.name,
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = HitasColors.Ink,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
                selectedCustomer?.phone?.takeIf { it.isNotBlank() }?.let { phone ->
                    Text(phone, style = MaterialTheme.typography.bodySmall, color = HitasColors.InkMuted)
                }
            }
            if (selectedCustomer != null) {
                IconButton(
                    onClick = { onSelect(null) },
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Bỏ chọn khách",
                        tint = HitasColors.InkMuted,
                        modifier = Modifier.size(16.dp),
                    )
                }
            } else {
                Text(
                    text = "Chọn / thêm khách",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = HitasColors.Accent,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
            }
        }
    }

    if (sheetOpen) {
        ModalBottomSheet(
            onDismissRequest = { sheetOpen = false },
            containerColor = HitasColors.Background,
        ) {
            val shownList = if (customerQuery.isBlank()) customers.take(10) else customerMatches
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Chọn hoặc thêm khách", style = MaterialTheme.typography.headlineSmall)
                SearchField(
                    value = customerQuery,
                    onValueChange = onQueryChange,
                    placeholder = "Gõ tên khách...",
                )
                if (canQuickAdd) {
                    val trimmed = customerQuery.trim()
                    Surface(
                        onClick = {
                            onQuickAdd(trimmed)
                            sheetOpen = false
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = HitasColors.AccentTint,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = HitasColors.Accent)
                            Text(
                                text = "Thêm khách \"$trimmed\"",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = HitasColors.Accent,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                        }
                    }
                }
                LazyColumn(modifier = Modifier.height(260.dp)) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelect(null)
                                    sheetOpen = false
                                }
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Khách lẻ", style = MaterialTheme.typography.titleMedium)
                            if (selectedCustomer == null) {
                                Text("Đang chọn", color = HitasColors.Accent, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        HorizontalDivider(color = HitasColors.Border)
                    }
                    items(shownList, key = { it.id }) { c ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelect(c.id)
                                    sheetOpen = false
                                }
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(c.name, style = MaterialTheme.typography.titleMedium)
                                if (c.phone.isNotBlank()) {
                                    Text(c.phone, style = MaterialTheme.typography.bodySmall, color = HitasColors.InkMuted)
                                }
                            }
                            if (c.id == selectedCustomer?.id) {
                                Text("Đang chọn", color = HitasColors.Accent, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        HorizontalDivider(color = HitasColors.Border)
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
