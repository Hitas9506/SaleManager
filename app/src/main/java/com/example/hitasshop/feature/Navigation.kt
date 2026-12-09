package com.example.hitasshop.feature

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.hitasshop.ui.components.ProvideGlassEnvironment
import dev.chrisbanes.haze.HazeState
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.hitasshop.feature.catalog.ProductEditScreen
import com.example.hitasshop.feature.catalog.ProductListScreen
import com.example.hitasshop.feature.dashboard.DashboardScreen
import com.example.hitasshop.feature.importer.PriceImportScreen
import com.example.hitasshop.feature.importer.StockImportScreen
import com.example.hitasshop.feature.assistant.AssistantFab
import com.example.hitasshop.feature.assistant.AssistantScreen
import com.example.hitasshop.feature.invoice.InvoiceScreen
import com.example.hitasshop.feature.parties.CustomerEditScreen
import com.example.hitasshop.feature.parties.PartiesScreen
import com.example.hitasshop.feature.parties.PartyDetailScreen
import com.example.hitasshop.feature.parties.SupplierEditScreen
import com.example.hitasshop.feature.purchase.PurchaseScreen
import com.example.hitasshop.feature.sale.SaleScreen
import com.example.hitasshop.data.firestore.StarterProductSeeder
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import com.example.hitasshop.ui.components.FloatingPillNavBar
import com.example.hitasshop.ui.components.HitasBottomTabs
import com.example.hitasshop.ui.theme.HitasColors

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
fun StoreNavigation(onSignOut: () -> Unit = {}, seedViewModel: StoreSeedViewModel = hiltViewModel()) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val topRoutes = remember { HitasBottomTabs.map { it.route }.toSet() }
    var addSheetOpen by rememberSaveable { mutableStateOf(false) }
    val hazeState = remember { HazeState() }
    LaunchedEffect(Unit) { seedViewModel.seed() }

    BackHandler(enabled = addSheetOpen) {
        addSheetOpen = false
    }

    ProvideGlassEnvironment(hazeState = hazeState) {
        Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = "dashboard",
            modifier = Modifier.fillMaxSize(),
        ) {
            composable("assistant") {
                AssistantScreen(onBack = { navController.popBackStack() })
            }
            composable("dashboard") {
                DashboardScreen(
                    onImportExcel = { navController.navigate("import/prices") },
                    onOpenPurchase = { navController.navigate("purchase") },
                    onOpenParties = { navController.navigate("parties") },
                    onOpenInvoice = { number -> navController.navigate("invoice/$number") },
                    onOpenCatalog = { navController.navigate("catalog") },
                    onSignOut = onSignOut,
                )
            }
            composable("sale") {
                SaleScreen(
                    onAddCustomer = { navController.navigate("customer/new") },
                    onAddProduct = { navController.navigate("product/new") },
                    onSaved = { number -> navController.navigate("invoice/$number") },
                )
            }
            composable("purchase") {
                PurchaseScreen(
                    onAddSupplier = { navController.navigate("supplier/new") },
                    onSaved = { navController.popBackStack() },
                    onBack = { navController.popBackStack() },
                )
            }
            composable("catalog") {
                ProductListScreen(
                    onAdd = { navController.navigate("product/new") },
                    onEdit = { id -> navController.navigate("product/$id") },
                )
            }
            composable("parties") {
                PartiesScreen(
                    onSelectParty = { type, id -> navController.navigate("party/${type.name}/$id") },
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
                PartyDetailScreen(onBack = { navController.popBackStack() })
            }
            composable(
                route = "invoice/{invoiceId}",
                arguments = listOf(navArgument("invoiceId") { type = NavType.StringType }),
            ) {
                InvoiceScreen(onBack = { navController.popBackStack() })
            }
            composable("import/prices") {
                PriceImportScreen(
                    onOpenStockImport = { navController.navigate("import/stock") },
                    onBack = { navController.popBackStack() },
                )
            }
            composable("import/stock") {
                StockImportScreen(onBack = { navController.popBackStack() })
            }
        }


        if (route in topRoutes) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 16.dp, bottom = 110.dp),
            ) {
                AssistantFab(
                    visible = route != "sale",
                    onClick = {
                        addSheetOpen = false
                        navController.navigate("assistant")
                    },
                )
            }
            FloatingPillNavBar(
                currentRoute = route,
                onSelectRoute = { target ->
                    addSheetOpen = false
                    navController.navigate(target) {
                        popUpTo("dashboard") { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onAssistantClick = {
                    addSheetOpen = false
                    navController.navigate("assistant")
                },
                onCameraClick = {
                    addSheetOpen = false
                    navController.navigate("assistant")
                },
                expanded = addSheetOpen,
                onExpandedChange = { addSheetOpen = it },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
    }

}
