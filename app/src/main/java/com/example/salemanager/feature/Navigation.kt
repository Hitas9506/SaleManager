package com.example.salemanager.feature

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import com.example.salemanager.BuildConfig
import com.example.salemanager.core.AppNotificationBus
import com.example.salemanager.core.AppUpdateInfo
import com.example.salemanager.core.AppUpdateManager
import com.example.salemanager.feature.update.AppUpdateDialog
import com.example.salemanager.ui.components.HitasSnackbarHost
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.salemanager.core.SyncErrorLog
import com.example.salemanager.ui.components.HitasAlertBanner
import com.example.salemanager.ui.components.LocalSetSelectionMode
import com.example.salemanager.domain.PriceResolver
import com.example.salemanager.domain.PurchaseDraftLine
import com.example.salemanager.domain.model.PartyType
import com.example.salemanager.domain.model.UserProfile
import com.example.salemanager.domain.model.UserRole
import com.example.salemanager.domain.slip.SlipMode
import com.example.salemanager.feature.admin.AccountManagementScreen
import com.example.salemanager.feature.assistant.AssistantFab
import com.example.salemanager.feature.assistant.AssistantLink
import com.example.salemanager.feature.assistant.AssistantScreen
import com.example.salemanager.feature.catalog.LocalBulkPurchaseProducts
import com.example.salemanager.feature.catalog.LocalOpenCsvImport
import com.example.salemanager.feature.catalog.ProductEditScreen
import com.example.salemanager.feature.catalog.ProductListScreen
import com.example.salemanager.feature.dashboard.DashboardScreen
import com.example.salemanager.feature.importer.CsvImportScreen
import com.example.salemanager.feature.importer.PriceImportScreen
import com.example.salemanager.feature.importer.StockImportScreen
import com.example.salemanager.feature.invoice.InvoiceListScreen
import com.example.salemanager.feature.invoice.InvoiceScreen
import com.example.salemanager.ui.components.LocalCurrentUser
import com.example.salemanager.ui.components.LocalOpenAdminAccounts
import com.example.salemanager.ui.components.LocalOpenInvoices
import com.example.salemanager.ui.components.LocalOpenPurchases
import com.example.salemanager.feature.parties.CustomerEditScreen
import com.example.salemanager.feature.parties.DebtsScreen
import com.example.salemanager.feature.parties.PartyDetailScreen
import com.example.salemanager.feature.parties.SupplierEditScreen
import com.example.salemanager.feature.purchase.PurchaseDetailScreen
import com.example.salemanager.feature.purchase.PurchaseListScreen
import com.example.salemanager.feature.purchase.PurchaseScreen
import com.example.salemanager.feature.sale.SaleScreen
import com.example.salemanager.feature.settings.LocalOpenSettings
import com.example.salemanager.feature.settings.SettingsScreen
import com.example.salemanager.feature.slip.LocalNavigateToPurchase
import com.example.salemanager.feature.slip.PendingCartHostViewModel
import com.example.salemanager.feature.slip.PendingPurchaseLines
import com.example.salemanager.feature.slip.PendingSaleLines
import com.example.salemanager.feature.slip.SlipScanScreen
import com.example.salemanager.ui.components.FourTabCameraNavBar
import com.example.salemanager.ui.components.FourTabs
import com.example.salemanager.ui.components.NavMoreItem
import com.example.salemanager.ui.components.ProvideGlassEnvironment
import com.example.salemanager.ui.components.liquidGlassBackdrop
import com.example.salemanager.ui.theme.HitasColors
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

@Composable
fun StoreNavigation(
    currentUser: UserProfile? = null,
    onSignOut: () -> Unit = {},
    pendingCartHost: PendingCartHostViewModel = hiltViewModel(),
) {
    StoreNavigationShell(
        currentUser = currentUser,
        onSignOut = onSignOut,
        pendingSaleLines = pendingCartHost.pending,
        pendingPurchaseLines = pendingCartHost.pendingPurchase,
    )
}

@Composable
internal fun StoreNavigationShell(
    currentUser: UserProfile? = null,
    onSignOut: () -> Unit = {},
    pendingSaleLines: PendingSaleLines? = null,
    pendingPurchaseLines: PendingPurchaseLines? = null,
    saleContent: @Composable (onAddCustomer: () -> Unit, onAddProduct: () -> Unit, onOpenScan: () -> Unit, onSaved: (String) -> Unit) -> Unit = { onAddCustomer, onAddProduct, onOpenScan, onSaved ->
        SaleScreen(
            onAddCustomer = onAddCustomer,
            onAddProduct = onAddProduct,
            onOpenScan = onOpenScan,
            onSaved = onSaved,
            pendingSaleLines = pendingSaleLines,
        )
    },
    stockContent: @Composable (
        onAdd: () -> Unit,
        onEdit: (String) -> Unit,
        onOpenPurchase: () -> Unit,
        onOpenPriceImport: () -> Unit,
        onOpenStockImport: () -> Unit,
    ) -> Unit = { onAdd, onEdit, onOpenPurchase, onOpenPriceImport, onOpenStockImport ->
        ProductListScreen(
            onAdd = onAdd,
            onEdit = onEdit,
            onOpenPurchase = onOpenPurchase,
            onOpenPriceImport = onOpenPriceImport,
            onOpenStockImport = onOpenStockImport,
        )
    },
    debtsContent: @Composable (onSelectParty: (PartyType, String) -> Unit, onOpenPriceImport: () -> Unit) -> Unit = { onSelectParty, onOpenPriceImport ->
        DebtsScreen(
            onSelectParty = onSelectParty,
            onOpenPriceImport = onOpenPriceImport,
        )
    },
    assistantContent: @Composable (
        autoLaunchCamera: Boolean,
        onBack: () -> Unit,
        onOpenProduct: (String) -> Unit,
        onNavigate: (AssistantLink) -> Unit,
    ) -> Unit = { autoLaunchCamera, onBack, onOpenProduct, onNavigate ->
        AssistantScreen(
            onBack = onBack,
            onOpenProduct = onOpenProduct,
            onNavigate = onNavigate,
            autoLaunchCamera = autoLaunchCamera,
        )
    },
    overviewContent: @Composable (
        onImportExcel: () -> Unit,
        onOpenPurchase: () -> Unit,
        onOpenParties: () -> Unit,
        onOpenInvoice: (String) -> Unit,
        onOpenCatalog: () -> Unit,
        onSignOut: () -> Unit,
    ) -> Unit = { onImportExcel, onOpenPurchase, onOpenParties, onOpenInvoice, onOpenCatalog, signOut ->
        DashboardScreen(
            onImportExcel = onImportExcel,
            onOpenPurchase = onOpenPurchase,
            onOpenParties = onOpenParties,
            onOpenInvoice = onOpenInvoice,
            onOpenCatalog = onOpenCatalog,
            onSignOut = signOut,
        )
    },
    scanContent: @Composable (onBack: () -> Unit, onLoadedToCart: () -> Unit) -> Unit = { onBack, onLoadedToCart ->
        SlipScanScreen(
            onBack = onBack,
            onLoadedToCart = onLoadedToCart,
        )
    },
    priceImportContent: @Composable (onOpenStockImport: () -> Unit, onBack: () -> Unit) -> Unit = { onOpenStockImport, onBack ->
        PriceImportScreen(onOpenStockImport = onOpenStockImport, onBack = onBack)
    },
    stockImportContent: @Composable (onBack: () -> Unit) -> Unit = { onBack ->
        StockImportScreen(onBack = onBack)
    },
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val topRoutes = remember { FourTabs.map { it.route }.toSet() }
    val hazeState = remember { HazeState() }
    val backdropHazeState = remember { HazeState() }

    val navigateToTab: (String) -> Unit = { target ->
        navController.navigate(target) {
            popUpTo("overview") { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val openSaleAfterScan: () -> Unit = {
        navController.popBackStack("sale/scan", inclusive = true)
        navController.popBackStack("purchase/scan", inclusive = true)
        if (!navController.popBackStack("sale", inclusive = false)) {
            navigateToTab("sale")
        }
    }

    var selectionModeActive by remember { mutableStateOf(false) }
    var moreMenuExpanded by remember { mutableStateOf(false) }
    var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }

    LaunchedEffect(currentUser?.uid) {
        if (currentUser != null) {
            AppUpdateManager.fetchLatest().onSuccess { info ->
                if (info != null && info.isNewerThan(BuildConfig.VERSION_CODE)) {
                    availableUpdate = info
                }
            }
        }
    }

    availableUpdate?.let { info ->
        AppUpdateDialog(
            info = info,
            onDismiss = { availableUpdate = null },
        )
    }
    LaunchedEffect(route) {
        selectionModeActive = false
        moreMenuExpanded = false
    }
    BackHandler(enabled = moreMenuExpanded) {
        moreMenuExpanded = false
    }
    val navMoreItems = remember {
        listOf(
            NavMoreItem("debts", "Công nợ", "Sổ nợ & thu tiền", "debts", HitasColors.Warning),
            NavMoreItem("csv", "Nhập file CSV", "Nhập nhanh từ CSV", "import/csv", HitasColors.Positive),
            NavMoreItem("sale_scan", "Quét phiếu bán", "Chụp phiếu ra giỏ", "sale/scan", HitasColors.Accent),
            NavMoreItem("purchase_scan", "Quét phiếu nhập", "Chụp hóa đơn nhập", "purchase/scan", HitasColors.Info),
            NavMoreItem("purchase", "Nhập hàng", "Tạo phiếu nhập kho", "purchase", HitasColors.Positive),
            NavMoreItem("invoices", "Hóa đơn bán", "Lịch sử bán hàng", "invoices", HitasColors.Accent),
            NavMoreItem("purchases", "Phiếu nhập", "Lịch sử nhập hàng", "purchases", HitasColors.Info),
            NavMoreItem("settings", "Cài đặt", "VietQR & giao diện", "settings", HitasColors.InkMuted),
        )
    }

    ProvideGlassEnvironment(hazeState = hazeState, backdropHazeState = backdropHazeState) {
        CompositionLocalProvider(
            LocalSetSelectionMode provides { selectionModeActive = it },
            LocalCurrentUser provides currentUser,
            LocalOpenAdminAccounts provides if (currentUser?.role == UserRole.ADMIN) {
                { navController.navigate("admin/accounts") { launchSingleTop = true } }
            } else {
                null
            },
            LocalOpenInvoices provides { navController.navigate("invoices") { launchSingleTop = true } },
            LocalOpenPurchases provides { navController.navigate("purchases") { launchSingleTop = true } },
            LocalOpenSettings provides { navController.navigate("settings") },
            LocalOpenCsvImport provides { navController.navigate("import/csv") },
            LocalBulkPurchaseProducts provides { pickedProducts ->
                val draftLines = pickedProducts.mapNotNull { product ->
                    val unit = product.units.firstOrNull { it.id == product.purchaseUnitId }
                        ?: product.units.firstOrNull()
                        ?: return@mapNotNull null
                    val cost = PriceResolver.costPerUnit(product, unit.id) ?: 0L
                    PurchaseDraftLine(
                        productId = product.id,
                        unitId = unit.id,
                        qtyBase = unit.factor,
                        unitCost = cost,
                    )
                }
                if (draftLines.isNotEmpty() && pendingPurchaseLines != null) {
                    pendingPurchaseLines.offer(PendingPurchaseLines.Payload(lines = draftLines))
                }
                navController.navigate("purchase") { launchSingleTop = true }
            },
            LocalNavigateToPurchase provides {
                if (!navController.popBackStack("purchase", inclusive = false)) {
                    navController.navigate("purchase") {
                        popUpTo("sale/scan") { inclusive = true }
                        launchSingleTop = true
                    }
                }
            },
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .liquidGlassBackdrop()
                        .hazeSource(backdropHazeState),
                )
            NavHost(
                navController = navController,
                startDestination = "overview",
                modifier = Modifier.fillMaxSize(),
                enterTransition = { fadeIn(animationSpec = tween(140, easing = FastOutSlowInEasing)) },
                exitTransition = { fadeOut(animationSpec = tween(110, easing = FastOutSlowInEasing)) },
                popEnterTransition = { fadeIn(animationSpec = tween(140, easing = FastOutSlowInEasing)) },
                popExitTransition = { fadeOut(animationSpec = tween(110, easing = FastOutSlowInEasing)) },
            ) {
                composable("settings") {
                    SettingsScreen(
                        onBack = { navController.popBackStack() },
                        onSignOut = onSignOut,
                    )
                }
                composable("admin/accounts") {
                    if (currentUser?.role == UserRole.ADMIN) {
                        AccountManagementScreen(onBack = { navController.popBackStack() })
                    }
                }
                composable("assistant") {
                    assistantContent(
                        false,
                        { navController.popBackStack() },
                        { id -> navController.navigate("product/$id") },
                        { link ->
                            when (link) {
                                AssistantLink.Overview -> navigateToTab("overview")
                                AssistantLink.Stock -> navigateToTab("stock")
                                AssistantLink.Debts -> navigateToTab("debts")
                                AssistantLink.Purchase -> navController.navigate("purchase") { launchSingleTop = true }
                                is AssistantLink.ProductDetail -> navController.navigate("product/${link.productId}")
                                is AssistantLink.CustomerDetail -> navController.navigate("party/${PartyType.CUSTOMER.name}/${link.customerId}")
                            }
                        },
                    )
                }
                composable("assistant/camera") {
                    assistantContent(
                        true,
                        { navController.popBackStack() },
                        { id -> navController.navigate("product/$id") },
                        { link ->
                            when (link) {
                                AssistantLink.Overview -> navigateToTab("overview")
                                AssistantLink.Stock -> navigateToTab("stock")
                                AssistantLink.Debts -> navigateToTab("debts")
                                AssistantLink.Purchase -> navController.navigate("purchase") { launchSingleTop = true }
                                is AssistantLink.ProductDetail -> navController.navigate("product/${link.productId}")
                                is AssistantLink.CustomerDetail -> navController.navigate("party/${PartyType.CUSTOMER.name}/${link.customerId}")
                            }
                        },
                    )
                }
                composable("overview") {
                    overviewContent(
                        { navController.navigate("import/csv") },
                        { navController.navigate("purchase") },
                        { navigateToTab("debts") },
                        { number -> navController.navigate("invoice/$number") },
                        { navigateToTab("stock") },
                        onSignOut,
                    )
                }
                composable("sale") {
                    saleContent(
                        { navController.navigate("customer/new") },
                        { navController.navigate("product/new") },
                        { navController.navigate("sale/scan") },
                        { number -> navController.navigate("invoice/$number") },
                    )
                }
                composable("sale/scan") {
                    scanContent(
                        { navController.popBackStack() },
                        openSaleAfterScan,
                    )
                }
                composable("purchase/scan") {
                    SlipScanScreen(
                        onBack = { navController.popBackStack() },
                        onLoadedToCart = openSaleAfterScan,
                        onLoadedToPurchase = {
                            navController.popBackStack("purchase", inclusive = false)
                        },
                        initialMode = SlipMode.PURCHASE,
                    )
                }
                composable("stock") {
                    stockContent(
                        { navController.navigate("product/new") },
                        { id -> navController.navigate("product/$id") },
                        { navController.navigate("purchase") },
                        { navController.navigate("import/prices") },
                        { navController.navigate("import/stock") },
                    )
                }
                composable("debts") {
                    debtsContent(
                        { type, id -> navController.navigate("party/${type.name}/$id") },
                        { navController.navigate("import/prices") },
                    )
                }
                composable("purchase") {
                    PurchaseScreen(
                        onAddSupplier = { navController.navigate("supplier/new") },
                        onSaved = { navController.popBackStack() },
                        onBack = { navController.popBackStack() },
                        onOpenScan = { navController.navigate("purchase/scan") },
                        pendingPurchaseLines = pendingPurchaseLines,
                    )
                }
                composable("parties") {
                    debtsContent(
                        { type, id -> navController.navigate("party/${type.name}/$id") },
                        { navController.navigate("import/prices") },
                    )
                }
                composable("invoices") {
                    InvoiceListScreen(
                        onOpenInvoice = { num -> navController.navigate("invoice/$num") },
                        onBack = { navController.popBackStack() },
                    )
                }
                composable("purchases") {
                    PurchaseListScreen(
                        onOpenPurchase = { num -> navController.navigate("purchase/$num") },
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(
                    route = "purchase/{purchaseId}",
                    arguments = listOf(navArgument("purchaseId") { type = NavType.StringType }),
                ) {
                    PurchaseDetailScreen(
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(
                    route = "product/{productId}",
                    arguments = listOf(navArgument("productId") { type = NavType.StringType }),
                ) {
                    ProductEditScreen(
                        onSaved = { navController.popBackStack() },
                        onBack = { navController.popBackStack() },
                    )
                }
                composable("customer/new") {
                    CustomerEditScreen(
                        onSaved = { navController.popBackStack() },
                        onBack = { navController.popBackStack() },
                    )
                }
                composable("supplier/new") {
                    SupplierEditScreen(
                        onSaved = { navController.popBackStack() },
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(
                    route = "party/{type}/{partyId}",
                    arguments = listOf(
                        navArgument("type") { type = NavType.StringType },
                        navArgument("partyId") { type = NavType.StringType },
                    ),
                ) {
                    PartyDetailScreen(
                        onBack = { navController.popBackStack() },
                        onOpenPriceImport = { navController.navigate("import/prices") },
                    )
                }
                composable(
                    route = "invoice/{invoiceId}",
                    arguments = listOf(navArgument("invoiceId") { type = NavType.StringType }),
                ) {
                    InvoiceScreen(
                        onBack = { navController.popBackStack() },
                        onConfirmToSale = {
                            if (!navController.popBackStack()) {
                                navigateToTab("sale")
                            }
                        },
                    )
                }
                composable("import/prices") {
                    priceImportContent(
                        { navController.navigate("import/stock") },
                        { navController.popBackStack() },
                    )
                }
                composable("import/stock") {
                    stockImportContent { navController.popBackStack() }
                }
                composable("import/csv") {
                    CsvImportScreen(onBack = { navController.popBackStack() })
                }
            }

            val syncErrors by SyncErrorLog.errors.collectAsState()
            syncErrors.lastOrNull()?.let { syncErr ->
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .clickable { SyncErrorLog.dismissLatest() },
                ) {
                    HitasAlertBanner(text = "$syncErr (Chạm để ẩn)")
                }
            }

            val globalSnackbarHostState = remember { SnackbarHostState() }
            LaunchedEffect(Unit) {
                AppNotificationBus.messages.collect { message ->
                    globalSnackbarHostState.currentSnackbarData?.dismiss()
                    globalSnackbarHostState.showSnackbar(
                        message = message,
                        duration = SnackbarDuration.Short,
                    )
                }
            }
            HitasSnackbarHost(
                hostState = globalSnackbarHostState,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 8.dp, start = 12.dp, end = 12.dp)
                    .zIndex(50f),
            )

            if (route in topRoutes) {
                if (moreMenuExpanded) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.22f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { moreMenuExpanded = false },
                            ),
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 16.dp, bottom = 96.dp),
                ) {
                    AssistantFab(
                        visible = !selectionModeActive && !moreMenuExpanded && route != "sale" && route != "sale/scan" && route != "purchase/scan",
                        onClick = { navController.navigate("assistant") },
                    )
                }
                FourTabCameraNavBar(
                    currentRoute = route,
                    onSelectRoute = { target ->
                        if (target in topRoutes) {
                            navigateToTab(target)
                        } else {
                            navController.navigate(target) { launchSingleTop = true }
                        }
                    },
                    onCameraClick = { navController.navigate("assistant/camera") },
                    moreExpanded = moreMenuExpanded,
                    onToggleMore = { moreMenuExpanded = !moreMenuExpanded },
                    moreItems = navMoreItems,
                    onDismissMore = { moreMenuExpanded = false },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
        }
    }
}
