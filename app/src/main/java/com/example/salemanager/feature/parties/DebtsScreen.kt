package com.example.salemanager.feature.parties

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.salemanager.core.AppNotificationBus
import com.example.salemanager.domain.VndFormat
import com.example.salemanager.domain.model.PartyType
import com.example.salemanager.feature.common.HiddenItemsPrefs
import com.example.salemanager.ui.components.ActionTone
import com.example.salemanager.ui.components.CategorySwatch
import com.example.salemanager.ui.components.ConfirmActionDialog
import com.example.salemanager.ui.components.GlassCircleButton
import com.example.salemanager.ui.components.GlassPillButton
import com.example.salemanager.ui.components.GlassSurface
import com.example.salemanager.ui.components.HitasAlertBanner
import com.example.salemanager.ui.components.HitasCard
import com.example.salemanager.ui.components.HitasSnackbarHost
import com.example.salemanager.ui.components.HitasTintedButton
import com.example.salemanager.ui.components.LocalHazeState
import com.example.salemanager.ui.components.LocalSetSelectionMode
import com.example.salemanager.ui.components.OutlinedPillButton
import com.example.salemanager.ui.components.SearchField
import com.example.salemanager.ui.components.StatusDot
import com.example.salemanager.ui.components.SwipeDeleteRow
import com.example.salemanager.ui.components.showUndoSnackbar
import com.example.salemanager.ui.components.tealGradientSurface
import com.example.salemanager.ui.theme.GlassTokens
import com.example.salemanager.ui.theme.HitasColors
import com.example.salemanager.ui.theme.TabularNumberStyle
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
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }

    val hazeState = LocalHazeState.current
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var quickAddType by remember { mutableStateOf<PartyType?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var confirmDeleteRow by remember { mutableStateOf<PartyRow?>(null) }
    var selectedIds by remember { mutableStateOf(emptySet<String>()) }
    val inSelectionMode = selectedIds.isNotEmpty()
    val setSelectionMode = LocalSetSelectionMode.current
    DisposableEffect(inSelectionMode) {
        setSelectionMode(inSelectionMode)
        onDispose { setSelectionMode(false) }
    }
    var confirmBulkDelete by remember { mutableStateOf(false) }
    var hiddenCustomers by remember {
        mutableStateOf(HiddenItemsPrefs.load(context, HiddenItemsPrefs.KEY_CUSTOMERS))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hiddenCustomers = HiddenItemsPrefs.load(context, HiddenItemsPrefs.KEY_CUSTOMERS)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.setSegment(PartySegment.CUSTOMERS)
    }

    val visibleRows = remember(state.rows, hiddenCustomers) {
        state.rows.filter { it.id !in hiddenCustomers }
    }
    val visibleTotal = remember(visibleRows) { visibleRows.sumOf { it.balance } }
    val totalLabel = "Tổng khách nợ: ${VndFormat.format(visibleTotal)} đ"

    // Self-heal any customer previously hidden locally by purging it from Firestore.
    LaunchedEffect(hiddenCustomers, state.rows) {
        state.rows
            .filter { it.id in hiddenCustomers }
            .forEach { row ->
                val res = viewModel.deleteCustomer(row.id)
                if (res?.hardDeleted == true) {
                    hiddenCustomers = HiddenItemsPrefs.unhide(context, HiddenItemsPrefs.KEY_CUSTOMERS, row.id)
                }
            }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(if (hazeState != null) Modifier.hazeSource(hazeState) else Modifier)
            .statusBarsPadding(),
    ) {
        if (inSelectionMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    GlassCircleButton(
                        onClick = { selectedIds = emptySet() },
                        icon = Icons.Default.Close,
                        contentDescription = "Hủy chọn",
                    )
                    Text(
                        text = "Đã chọn ${selectedIds.size}",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = HitasColors.Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val allSelected = visibleRows.isNotEmpty() && visibleRows.all { it.id in selectedIds }
                TextButton(
                    onClick = {
                        selectedIds = if (allSelected) emptySet() else visibleRows.map { it.id }.toSet()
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
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Công nợ",
                    style = MaterialTheme.typography.headlineLarge,
                    color = HitasColors.Ink,
                )
                GlassPillButton(
                    text = "Thêm khách",
                    onClick = {
                        infoMessage = null
                        quickAddType = PartyType.CUSTOMER
                    },
                    textColor = HitasColors.Accent,
                    modifier = Modifier.testTag("quick_add_party"),
                )
            }
        }

        SearchField(
            value = state.query,
            onValueChange = viewModel::setQuery,
            placeholder = "Tìm tên khách hàng...",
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
                color = HitasColors.Ink,
            )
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
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 4.dp,
                bottom = navBottom + if (inSelectionMode) 224.dp else 168.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(visibleRows, key = { it.id }) { row ->
                val isSelected = row.id in selectedIds
                val toggleSelection = {
                    selectedIds = if (isSelected) selectedIds - row.id else selectedIds + row.id
                }
                val cardContent: @Composable () -> Unit = {
                    PartyDebtRowCard(
                        row = row,
                        selected = isSelected,
                        onClick = {
                            if (inSelectionMode) {
                                toggleSelection()
                            } else {
                                onSelectParty(row.type, row.id)
                            }
                        },
                        onLongClick = { selectedIds = selectedIds + row.id },
                        onAvatarClick = toggleSelection,
                        onPayClick = { quickPayViewModel.openFor(row) },
                    )
                }
                if (inSelectionMode) {
                    cardContent()
                } else {
                    SwipeDeleteRow(
                        onRequestDelete = { confirmDeleteRow = row },
                    ) {
                        cardContent()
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
                .padding(bottom = navBottom + 96.dp, start = 16.dp, end = 16.dp)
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
                    onClick = { selectedIds = emptySet() },
                    modifier = Modifier.weight(1f),
                )
                HitasTintedButton(
                    text = "Xóa (${selectedIds.size})",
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

    if (confirmBulkDelete && selectedIds.isNotEmpty()) {
        val count = selectedIds.size
        ConfirmActionDialog(
            title = "Xóa $count khách hàng đã chọn?",
            message = "Xóa $count khách hàng đang chọn khỏi danh sách công nợ? Thao tác này cũng xóa số nợ liên quan.",
            confirmLabel = "Xóa tất cả",
            tone = ActionTone.DELETE,
            onConfirm = {
                val toDelete = selectedIds.toList()
                confirmBulkDelete = false
                selectedIds = emptySet()
                scope.launch {
                    toDelete.forEach { id ->
                        val result = viewModel.deleteCustomer(id)
                        if (result == null || !result.hardDeleted) {
                            hiddenCustomers = HiddenItemsPrefs.hide(context, HiddenItemsPrefs.KEY_CUSTOMERS, id)
                        }
                    }
                    snackbarHostState.showSnackbar(
                        message = "Đã xóa $count khách hàng",
                        duration = SnackbarDuration.Short,
                    )
                }
            },
            onDismiss = { confirmBulkDelete = false },
        )
    }

    confirmDeleteRow?.let { row ->
        val debtNote = if (row.balance > 0L) {
            " Khách hàng này đang còn nợ ${VndFormat.format(row.balance)} đ."
        } else {
            ""
        }
        ConfirmActionDialog(
            title = "Xóa khách hàng?",
            message = "Xóa \"${row.name}\" khỏi danh sách công nợ?$debtNote Bạn có 5 giây để hoàn tác.",
            confirmLabel = "Xóa khách",
            tone = ActionTone.DELETE,
            onConfirm = {
                confirmDeleteRow = null
                scope.launch {
                    val result = viewModel.deleteCustomer(row.id)
                    if (result == null || !result.hardDeleted) {
                        hiddenCustomers = HiddenItemsPrefs.hide(context, HiddenItemsPrefs.KEY_CUSTOMERS, row.id)
                    }
                    showUndoSnackbar(
                        snackbarHostState = snackbarHostState,
                        message = "Đã xóa ${row.name}",
                        onUndo = {
                            hiddenCustomers = HiddenItemsPrefs.unhide(context, HiddenItemsPrefs.KEY_CUSTOMERS, row.id)
                            if (result != null) {
                                scope.launch { viewModel.restoreCustomer(result.snapshot) }
                            }
                        },
                    )
                }
            },
            onDismiss = { confirmDeleteRow = null },
        )
    }

    quickAddType?.let { type ->
        val quickAddVm = remember(type) { viewModel.newQuickAddViewModel(type) }
        PartyQuickAddSheet(
            viewModel = quickAddVm,
            onDone = { res ->
                quickAddType = null
                infoMessage = if (res is PartyQuickAddResult.Existing) {
                    if (res.id in hiddenCustomers) {
                        hiddenCustomers = HiddenItemsPrefs.unhide(context, HiddenItemsPrefs.KEY_CUSTOMERS, res.id)
                        null
                    } else {
                        "Đã có trong danh sách"
                    }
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
                    val paidAmount = payState.amountText.toLongOrNull() ?: 0L
                    val partyName = payState.party?.name.orEmpty()
                    if (quickPayViewModel.submit()) {
                        AppNotificationBus.post("Đã thu nợ ${VndFormat.format(paidAmount)} đ của $partyName")
                    }
                }
            },
            onDismiss = quickPayViewModel::dismiss,
        )
    }
}

@Composable
private fun PartyDebtRowCard(
    row: PartyRow,
    selected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onAvatarClick: () -> Unit = {},
    onPayClick: () -> Unit,
) {
    HitasCard(
        selected = selected,
        onClick = onClick,
        onLongClick = onLongClick,
        contentPadding = PaddingValues(start = 8.dp, top = 8.dp, bottom = 8.dp, end = 10.dp),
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
                    .clickable(onClick = onAvatarClick),
                contentAlignment = Alignment.Center,
            ) {
                CategorySwatch(
                    category = row.type.name,
                    name = row.name,
                    size = 48.dp,
                    cornerRadius = GlassTokens.InnerCardCorner,
                )
                if (selected) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(HitasColors.Accent.copy(alpha = 0.88f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Đã chọn",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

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
                        color = HitasColors.Ink,
                    )
                }
                val canPay = row.balance > 0L
                val actionLabel = if (row.type == PartyType.CUSTOMER) "Thu" else "Trả"
                Box(
                    modifier = Modifier
                        .height(40.dp)
                        .minimumInteractiveComponentSize()
                        .then(
                            if (canPay) {
                                Modifier.tealGradientSurface(shape = CircleShape, shadowElevation = 6.dp)
                            } else {
                                Modifier
                                    .clip(CircleShape)
                                    .background(HitasColors.SurfaceSubtle)
                            },
                        )
                        .clickable(enabled = canPay, onClick = onPayClick)
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (canPay) HitasColors.OnAccent else HitasColors.InkMuted,
                        ),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}
