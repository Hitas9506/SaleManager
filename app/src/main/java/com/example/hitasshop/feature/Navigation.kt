package com.example.hitasshop.feature

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.hitasshop.data.firestore.StarterProductSeeder
import com.example.hitasshop.domain.model.PartyType
import com.example.hitasshop.feature.assistant.AssistantFab
import com.example.hitasshop.feature.assistant.AssistantScreen
import com.example.hitasshop.feature.catalog.ProductEditScreen
import com.example.hitasshop.feature.catalog.ProductListScreen
import com.example.hitasshop.feature.dashboard.DashboardScreen
import com.example.hitasshop.feature.importer.PriceImportScreen
import com.example.hitasshop.feature.importer.StockImportScreen
import com.example.hitasshop.feature.invoice.InvoiceScreen
import com.example.hitasshop.feature.parties.CustomerEditScreen
import com.example.hitasshop.feature.parties.DebtsScreen
import com.example.hitasshop.feature.parties.PartyDetailScreen
import com.example.hitasshop.feature.parties.SupplierEditScreen
import com.example.hitasshop.feature.purchase.PurchaseScreen
import com.example.hitasshop.feature.sale.SaleScreen
import com.example.hitasshop.feature.settings.LocalOpenSettings
import com.example.hitasshop.feature.settings.SettingsScreen
import com.example.hitasshop.feature.slip.PendingCartHostViewModel
import com.example.hitasshop.feature.slip.PendingSaleLines
import com.example.hitasshop.feature.slip.SlipScanScreen
import com.example.hitasshop.ui.components.FourTabCameraNavBar
import com.example.hitasshop.ui.components.FourTabs
import com.example.hitasshop.ui.components.ProvideGlassEnvironment
import com.example.hitasshop.ui.components.liquidGlassBackdrop
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

@HiltViewModel
class StoreSeedViewModel @Inject constructor(
    private val seeder: StarterProductSeeder,
) : ViewModel() {
    sealed interface State {
        data object Idle : State
        data object Loading : State
        data class Completed(val result: StarterProductSeeder.Result) : State
    }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    suspend fun seed() {
        if (_state.value !is State.Idle) return
        _state.value = State.Loading
        _state.value = State.Completed(seeder.seedIfNeeded())
    }

    suspend fun retry() {
        val current = _state.value as? State.Completed ?: return
        if (current.result !is StarterProductSeeder.Result.Failed) return
        _state.value = State.Loading
        _state.value = State.Completed(seeder.seedIfNeeded())
    }
}

@Composable
fun StoreNavigation(
    onSignOut: () -> Unit = {},
    seedViewModel: StoreSeedViewModel = hiltViewModel(),
    pendingCartHost: PendingCartHostViewModel = hiltViewModel(),
) {
    LaunchedEffect(Unit) { seedViewModel.seed() }
    StoreNavigationShell(
        onSignOut = onSignOut,
        pendingSaleLines = pendingCartHost.pending,
    )
}

@Composable
internal fun StoreNavigationShell(
    onSignOut: () -> Unit = {},
    pendingSaleLines: PendingSaleLines? = null,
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

    ProvideGlassEnvironment(hazeState = hazeState, backdropHazeState = backdropHazeState) {
        CompositionLocalProvider(LocalOpenSettings provides { navController.navigate("settings") }) {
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
            ) {
                composable("settings") {
                    SettingsScreen(onBack = { navController.popBackStack() })
                }
                composable("assistant") {
                    AssistantScreen(
                        onBack = { navController.popBackStack() },
                        onOpenProduct = { id -> navController.navigate("product/$id") },
                    )
                }
                composable("overview") {
                    overviewContent(
                        { navController.navigate("import/prices") },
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
                        { navigateToTab("sale") },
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
                    )
                }
                composable("parties") {
                    debtsContent(
                        { type, id -> navController.navigate("party/${type.name}/$id") },
                        { navController.navigate("import/prices") },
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
                    InvoiceScreen(onBack = { navController.popBackStack() })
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
            }

            if (route in topRoutes) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 16.dp, bottom = 104.dp),
                ) {
                    AssistantFab(
                        visible = route != "sale" && route != "sale/scan",
                        onClick = { navController.navigate("assistant") },
                    )
                }
                FourTabCameraNavBar(
                    currentRoute = route,
                    onSelectRoute = navigateToTab,
                    onCameraClick = { navController.navigate("sale/scan") },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
        }
    }
}
