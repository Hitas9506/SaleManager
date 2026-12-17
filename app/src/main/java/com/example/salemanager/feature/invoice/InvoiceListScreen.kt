package com.example.salemanager.feature.invoice

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.salemanager.domain.VndFormat
import com.example.salemanager.domain.model.SaleInvoice
import com.example.salemanager.feature.common.HiddenItemsPrefs
import com.example.salemanager.ui.components.ActionTone
import com.example.salemanager.ui.components.ConfirmActionDialog
import com.example.salemanager.ui.components.FilterActionButton
import com.example.salemanager.ui.components.FilterChip
import com.example.salemanager.ui.components.GlassCircleButton
import com.example.salemanager.ui.components.GlassSurface
import com.example.salemanager.ui.components.HitasCard
import com.example.salemanager.ui.components.HitasSnackbarHost
import com.example.salemanager.ui.components.HitasTintedButton
import com.example.salemanager.ui.components.LocalHazeState
import com.example.salemanager.ui.components.OutlinedPillButton
import com.example.salemanager.ui.components.SearchField
import com.example.salemanager.ui.components.StatusDot
import com.example.salemanager.ui.components.SwipeDeleteRow
import com.example.salemanager.ui.components.liquidGlassBackdrop
import com.example.salemanager.ui.theme.GlassTokens
import com.example.salemanager.ui.theme.HitasColors
import com.example.salemanager.ui.theme.TabularNumberStyle
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val invoiceListTimeFmt = DateTimeFormatter
    .ofPattern("dd/MM/yyyy · HH:mm")
    .withZone(ZoneId.systemDefault())

private val dateInputFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy")

@Composable
fun InvoiceListScreen(
    onOpenInvoice: (String) -> Unit,
    onBack: () -> Unit,
    viewModel: InvoiceListViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val hazeState = LocalHazeState.current
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val visibleInvoices = state.invoices
    val totalAmount = remember(visibleInvoices) { visibleInvoices.sumOf { it.total } }

    var selectedNumbers by remember { mutableStateOf(emptySet<String>()) }
    val inSelectionMode = selectedNumbers.isNotEmpty()
    var confirmDeleteInvoice by remember { mutableStateOf<SaleInvoice?>(null) }
    var confirmBulkDelete by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .liquidGlassBackdrop(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            if (inSelectionMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        GlassCircleButton(
                            onClick = { selectedNumbers = emptySet() },
                            icon = Icons.Default.Close,
                            contentDescription = "Hủy chọn",
                        )
                        Text(
                            text = "Đã chọn ${selectedNumbers.size}",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = HitasColors.Ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val allSelected = visibleInvoices.isNotEmpty() && visibleInvoices.all { it.number in selectedNumbers }
                    TextButton(
                        onClick = {
                            selectedNumbers = if (allSelected) emptySet() else visibleInvoices.map { it.number }.toSet()
                        },
                    ) {
                        Text(
                            text = if (allSelected) "Bỏ chọn" else "Chọn tất cả",
                            color = HitasColors.Accent,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GlassCircleButton(onClick = onBack)
                    Text(
                        text = "Quản lý hóa đơn",
                        style = MaterialTheme.typography.headlineMedium.copy(color = HitasColors.Ink),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SearchField(
                    value = state.query,
                    onValueChange = viewModel::setQuery,
                    placeholder = "Tìm mã hóa đơn, khách, tên hàng...",
                    modifier = Modifier.weight(1f),
                )
                FilterActionButton(
                    activeCount = state.activeFilterCount,
                    onClick = { showFilterSheet = true },
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${visibleInvoices.size} hóa đơn · Tổng ${VndFormat.format(totalAmount)} đ",
                    style = TabularNumberStyle.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HitasColors.InkMuted,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (state.activeFilterCount > 0) {
                    Text(
                        text = "Xóa lọc",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = HitasColors.Accent,
                        ),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = viewModel::resetFilters)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 4.dp,
                    bottom = navBottom + if (inSelectionMode) 110.dp else 28.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (visibleInvoices.isEmpty()) {
                    item {
                        HitasCard {
                            Text(
                                text = "Không có hóa đơn nào phù hợp với bộ lọc hiện tại.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = HitasColors.InkMuted,
                            )
                        }
                    }
                } else {
                    items(visibleInvoices, key = { it.number }) { inv ->
                        val isSelected = inv.number in selectedNumbers
                        val toggleSelection = {
                            selectedNumbers = if (isSelected) {
                                selectedNumbers - inv.number
                            } else {
                                selectedNumbers + inv.number
                            }
                        }
                        val cardContent: @Composable () -> Unit = {
                            InvoiceSummaryRowCard(
                                invoice = inv,
                                selected = isSelected,
                                onClick = {
                                    if (inSelectionMode) {
                                        toggleSelection()
                                    } else {
                                        onOpenInvoice(inv.number)
                                    }
                                },
                                onLongClick = { selectedNumbers = selectedNumbers + inv.number },
                                onAvatarClick = toggleSelection,
                            )
                        }
                        if (inSelectionMode) {
                            cardContent()
                        } else {
                            SwipeDeleteRow(onRequestDelete = { confirmDeleteInvoice = inv }) {
                                cardContent()
                            }
                        }
                    }
                }
            }
        }

        if (inSelectionMode) {
            GlassSurface(
                shape = GlassTokens.CardShape,
                hazeState = hazeState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = navBottom + 16.dp, start = 16.dp, end = 16.dp)
                    .fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedPillButton(
                        text = "Hủy",
                        onClick = { selectedNumbers = emptySet() },
                        modifier = Modifier.weight(1f),
                    )
                    HitasTintedButton(
                        text = "Xóa (${selectedNumbers.size})",
                        tintColor = HitasColors.Danger,
                        onClick = { confirmBulkDelete = true },
                        height = 46.dp,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        HitasSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 10.dp, start = 16.dp, end = 16.dp),
        )
    }

    if (showFilterSheet) {
        InvoiceFilterSheet(
            statusFilter = state.statusFilter,
            dateFilter = state.dateFilter,
            customFrom = state.customFrom,
            customTo = state.customTo,
            onSelectStatus = viewModel::setStatusFilter,
            onSelectDatePreset = viewModel::setDateFilter,
            onApplyCustomRange = viewModel::setCustomDateRange,
            onReset = viewModel::resetFilters,
            onDismiss = { showFilterSheet = false },
        )
    }

    confirmDeleteInvoice?.let { inv ->
        ConfirmActionDialog(
            title = "Xóa hóa đơn?",
            message = "Xóa vĩnh viễn hóa đơn ${inv.number} khỏi hệ thống? Thao tác này không thể hoàn tác.",
            confirmLabel = "Xóa hóa đơn",
            tone = ActionTone.DELETE,
            onConfirm = {
                confirmDeleteInvoice = null
                scope.launch {
                    val ok = viewModel.deleteInvoice(inv.number)
                    if (ok) {
                        HiddenItemsPrefs.unhide(context, HiddenItemsPrefs.KEY_INVOICES, inv.number)
                    }
                    snackbarHostState.showSnackbar(
                        message = if (ok) "Đã xóa hóa đơn ${inv.number}" else "Không xóa được hóa đơn, kiểm tra kết nối.",
                        duration = SnackbarDuration.Short,
                    )
                }
            },
            onDismiss = { confirmDeleteInvoice = null },
        )
    }

    if (confirmBulkDelete && selectedNumbers.isNotEmpty()) {
        val count = selectedNumbers.size
        ConfirmActionDialog(
            title = "Xóa $count hóa đơn đã chọn?",
            message = "Xóa vĩnh viễn $count hóa đơn đang chọn khỏi hệ thống? Thao tác này không thể hoàn tác.",
            confirmLabel = "Xóa tất cả",
            tone = ActionTone.DELETE,
            onConfirm = {
                val toDelete = selectedNumbers.toList()
                confirmBulkDelete = false
                selectedNumbers = emptySet()
                scope.launch {
                    var deletedCount = 0
                    toDelete.forEach { num ->
                        if (viewModel.deleteInvoice(num)) {
                            deletedCount++
                            HiddenItemsPrefs.unhide(context, HiddenItemsPrefs.KEY_INVOICES, num)
                        }
                    }
                    snackbarHostState.showSnackbar(
                        message = if (deletedCount == count) {
                            "Đã xóa $deletedCount hóa đơn"
                        } else {
                            "Đã xóa $deletedCount/$count hóa đơn"
                        },
                        duration = SnackbarDuration.Short,
                    )
                }
            },
            onDismiss = { confirmBulkDelete = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun InvoiceFilterSheet(
    statusFilter: InvoiceStatusFilter,
    dateFilter: InvoiceDateFilter,
    customFrom: LocalDate?,
    customTo: LocalDate?,
    onSelectStatus: (InvoiceStatusFilter) -> Unit,
    onSelectDatePreset: (InvoiceDateFilter) -> Unit,
    onApplyCustomRange: (LocalDate?, LocalDate?) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var fromText by remember(customFrom) { mutableStateOf(customFrom?.format(dateInputFmt).orEmpty()) }
    var toText by remember(customTo) { mutableStateOf(customTo?.format(dateInputFmt).orEmpty()) }
    var pickingForFrom by remember { mutableStateOf<Boolean?>(null) }

    val fromDigits = fromText.filter(Char::isDigit)
    val toDigits = toText.filter(Char::isDigit)
    val parsedFrom = parseFormattedDate(fromText)
    val parsedTo = parseFormattedDate(toText)

    val fromError = when {
        fromDigits.isNotEmpty() && fromDigits.length < 8 -> "Nhập đủ dd/MM/yyyy"
        fromDigits.length == 8 && parsedFrom == null -> "Ngày không hợp lệ"
        else -> null
    }
    val toError = when {
        toDigits.isNotEmpty() && toDigits.length < 8 -> "Nhập đủ dd/MM/yyyy"
        toDigits.length == 8 && parsedTo == null -> "Ngày không hợp lệ"
        parsedFrom != null && parsedTo != null && parsedFrom.isAfter(parsedTo) -> "Phải sau Từ ngày"
        else -> null
    }
    val hasInputError = fromError != null || toError != null

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = HitasColors.Surface,
        contentColor = HitasColors.Ink,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Bộ lọc hóa đơn",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        color = HitasColors.Ink,
                    ),
                )
                if (statusFilter != InvoiceStatusFilter.ALL || dateFilter != InvoiceDateFilter.ALL || fromText.isNotEmpty() || toText.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            fromText = ""
                            toText = ""
                            onReset()
                        },
                    ) {
                        Text(
                            text = "Đặt lại",
                            color = HitasColors.Accent,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            Text(
                text = "Trạng thái",
                style = MaterialTheme.typography.labelLarge.copy(color = HitasColors.Ink),
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InvoiceStatusFilter.entries.forEach { sf ->
                    FilterChip(
                        text = sf.label,
                        selected = statusFilter == sf,
                        onClick = { onSelectStatus(sf) },
                        isGlass = false,
                    )
                }
            }

            Text(
                text = "Thời gian nhanh",
                style = MaterialTheme.typography.labelLarge.copy(color = HitasColors.Ink),
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InvoiceDateFilter.entries
                    .filter { it != InvoiceDateFilter.CUSTOM }
                    .forEach { df ->
                        FilterChip(
                            text = df.label,
                            selected = dateFilter == df,
                            onClick = {
                                fromText = ""
                                toText = ""
                                onSelectDatePreset(df)
                            },
                            isGlass = false,
                        )
                    }
            }

            Text(
                text = "Theo khoảng ngày",
                style = MaterialTheme.typography.labelLarge.copy(color = HitasColors.Ink),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Từ ngày",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.Medium,
                            color = HitasColors.InkMuted,
                        ),
                    )
                    OutlinedTextField(
                        value = fromText,
                        onValueChange = { fromText = formatDateTyping(it) },
                        placeholder = { Text("dd/MM/yyyy", color = HitasColors.InkSubtle) },
                        trailingIcon = {
                            IconButton(onClick = { pickingForFrom = true }) {
                                Icon(
                                    imageVector = Icons.Default.DateRange,
                                    contentDescription = "Chọn từ ngày",
                                    tint = HitasColors.Accent,
                                )
                            }
                        },
                        isError = fromError != null,
                        supportingText = fromError?.let { msg -> { Text(msg, color = HitasColors.Danger) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = GlassTokens.InputShape,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Đến ngày",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.Medium,
                            color = HitasColors.InkMuted,
                        ),
                    )
                    OutlinedTextField(
                        value = toText,
                        onValueChange = { toText = formatDateTyping(it) },
                        placeholder = { Text("dd/MM/yyyy", color = HitasColors.InkSubtle) },
                        trailingIcon = {
                            IconButton(onClick = { pickingForFrom = false }) {
                                Icon(
                                    imageVector = Icons.Default.DateRange,
                                    contentDescription = "Chọn đến ngày",
                                    tint = HitasColors.Accent,
                                )
                            }
                        },
                        isError = toError != null,
                        supportingText = toError?.let { msg -> { Text(msg, color = HitasColors.Danger) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = GlassTokens.InputShape,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            HitasTintedButton(
                text = "Áp dụng",
                tintColor = HitasColors.Accent,
                enabled = !hasInputError,
                onClick = {
                    if (parsedFrom != null || parsedTo != null) {
                        onApplyCustomRange(parsedFrom, parsedTo)
                    }
                    onDismiss()
                },
                height = 48.dp,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    pickingForFrom?.let { isFrom ->
        val initialDate = (if (isFrom) parsedFrom else parsedTo) ?: LocalDate.now()
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { pickingForFrom = null },
            colors = DatePickerDefaults.colors(containerColor = HitasColors.Surface),
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            val formatted = picked.format(dateInputFmt)
                            if (isFrom) {
                                fromText = formatted
                            } else {
                                toText = formatted
                            }
                        }
                        pickingForFrom = null
                    },
                ) {
                    Text("Chọn", color = HitasColors.Accent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pickingForFrom = null }) {
                    Text("Hủy", color = HitasColors.InkMuted)
                }
            },
        ) {
            DatePicker(
                state = pickerState,
                colors = DatePickerDefaults.colors(
                    containerColor = HitasColors.Surface,
                    selectedDayContainerColor = HitasColors.Accent,
                    todayDateBorderColor = HitasColors.Accent,
                    todayContentColor = HitasColors.Accent,
                ),
            )
        }
    }
}

private fun formatDateTyping(raw: String): String {
    val digits = raw.filter(Char::isDigit).take(8)
    return buildString {
        digits.forEachIndexed { i, ch ->
            if (i == 2 || i == 4) append('/')
            append(ch)
        }
    }
}

private fun parseFormattedDate(text: String): LocalDate? {
    val digits = text.filter(Char::isDigit)
    if (digits.length != 8) return null
    return runCatching { LocalDate.parse(text, dateInputFmt) }.getOrNull()
}

@Composable
private fun InvoiceSummaryRowCard(
    invoice: SaleInvoice,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onAvatarClick: () -> Unit,
) {
    val isPaid = invoice.debt <= 0L
    HitasCard(
        selected = selected,
        onClick = onClick,
        onLongClick = onLongClick,
        contentPadding = PaddingValues(start = 8.dp, top = 8.dp, bottom = 8.dp, end = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(GlassTokens.InnerCardShape)
                    .background(if (selected) HitasColors.Accent else if (isPaid) HitasColors.PositiveTint else HitasColors.PeachTint)
                    .clickable(onClick = onAvatarClick),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Đã chọn",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                } else {
                    Text(
                        text = if (isPaid) "Đủ" else "Nợ",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = if (isPaid) HitasColors.OnPositiveTint else HitasColors.OnPeachTint,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = invoice.customerName.ifBlank { "Khách lẻ" },
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HitasColors.Ink,
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${invoice.number} · ${invoice.lines.size} món",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        color = HitasColors.InkMuted,
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = invoiceListTimeFmt.format(invoice.createdAt),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 11.sp,
                        color = HitasColors.InkSubtle,
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "${VndFormat.format(invoice.total)} đ",
                    style = TabularNumberStyle.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = HitasColors.Ink,
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
                if (!isPaid) {
                    Surface(
                        shape = CircleShape,
                        color = HitasColors.DangerTint,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            StatusDot(color = HitasColors.Danger, size = 5.dp)
                            Text(
                                text = "Nợ ${VndFormat.format(invoice.debt)}đ",
                                style = TabularNumberStyle.copy(
                                    fontSize = 10.sp,
                                    color = HitasColors.OnDangerTint,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }
    }
}
