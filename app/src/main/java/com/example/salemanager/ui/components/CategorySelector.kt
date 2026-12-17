package com.example.salemanager.ui.components

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.salemanager.domain.catalog.DefaultCategories
import com.example.salemanager.ui.theme.HitasColors

object CategoryPrefs {
    private const val PREFS = "hitas_category_prefs"
    private const val KEY_CUSTOM = "custom_categories"

    fun load(context: Context): List<String> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_CUSTOM, emptySet())
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
    }

    fun add(context: Context, name: String): List<String> {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return load(context)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val next = (prefs.getStringSet(KEY_CUSTOM, emptySet()) ?: emptySet()).toMutableSet()
        next.add(trimmed)
        prefs.edit().putStringSet(KEY_CUSTOM, next).apply()
        return next.toList()
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CategorySelector(
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    extraCategories: List<String> = emptyList(),
    label: String = "Danh mục hàng",
) {
    val context = LocalContext.current
    var showSheet by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var customCategories by remember { mutableStateOf(CategoryPrefs.load(context)) }
    var newCategoryText by remember { mutableStateOf("") }

    val allCategories = remember(extraCategories, customCategories, selected) {
        DefaultCategories.merge(extraCategories + customCategories + listOfNotNull(selected.takeIf { it.isNotBlank() }))
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(color = HitasColors.Ink),
        )
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showSheet = true },
            shape = RoundedCornerShape(16.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = selected.ifBlank { "Chọn danh mục..." },
                    style = MaterialTheme.typography.bodyLarge.copy(
                        color = if (selected.isBlank()) HitasColors.InkMuted else HitasColors.Ink,
                        fontWeight = if (selected.isBlank()) FontWeight.Normal else FontWeight.Medium,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "Chọn",
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = HitasColors.Accent,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }

    if (showSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSheet = false },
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
                    Text(
                        text = "Chọn danh mục",
                        style = MaterialTheme.typography.headlineSmall.copy(color = HitasColors.Ink),
                    )
                    GlassPillButton(
                        text = "+ Thêm loại mới",
                        onClick = { showAddDialog = true },
                        textColor = HitasColors.Accent,
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    allCategories.forEach { cat ->
                        val isSelected = selected.equals(cat, ignoreCase = true)
                        FilterChip(
                            text = cat,
                            selected = isSelected,
                            onClick = {
                                onSelect(cat)
                                showSheet = false
                            },
                            isGlass = true,
                        )
                    }
                }

                if (selected.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = HitasColors.Positive,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Đang chọn: $selected",
                            style = MaterialTheme.typography.bodySmall.copy(color = HitasColors.Ink),
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = {
                showAddDialog = false
                newCategoryText = ""
            },
            containerColor = HitasColors.Surface,
            title = {
                Text(
                    text = "Thêm danh mục mới",
                    style = MaterialTheme.typography.titleLarge.copy(color = HitasColors.Ink),
                )
            },
            text = {
                OutlinedTextField(
                    value = newCategoryText,
                    onValueChange = { newCategoryText = it },
                    label = { Text("Tên danh mục") },
                    placeholder = { Text("Ví dụ: Ống nhựa, Sơn...") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = newCategoryText.trim()
                        if (trimmed.isNotEmpty()) {
                            customCategories = CategoryPrefs.add(context, trimmed)
                            onSelect(trimmed)
                            newCategoryText = ""
                            showAddDialog = false
                            showSheet = false
                        }
                    },
                ) {
                    Text(
                        text = "Thêm",
                        color = HitasColors.Accent,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showAddDialog = false
                        newCategoryText = ""
                    },
                ) {
                    Text("Hủy", color = HitasColors.Ink)
                }
            },
        )
    }
}
