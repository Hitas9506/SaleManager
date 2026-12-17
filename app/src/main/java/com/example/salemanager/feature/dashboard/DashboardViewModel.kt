package com.example.salemanager.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.salemanager.domain.DateRange
import com.example.salemanager.domain.Report
import com.example.salemanager.domain.Summary
import com.example.salemanager.domain.model.Product
import com.example.salemanager.domain.model.PurchaseInvoice
import com.example.salemanager.domain.model.SaleInvoice
import com.example.salemanager.domain.repo.ProductRepository
import com.example.salemanager.domain.repo.PurchaseRepository
import com.example.salemanager.domain.repo.SaleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

data class DailyRevenuePoint(
    val label: String,
    val revenue: Long,
)

data class PurchaseSpendSummary(
    val todayTotal: Long = 0L,
    val todayCount: Int = 0,
    val monthTotal: Long = 0L,
    val monthCount: Int = 0,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DashboardViewModel(
    sales: SaleRepository,
    products: ProductRepository,
    purchases: PurchaseRepository,
    clock: Clock,
    private val zone: ZoneId,
    computeDispatcher: CoroutineDispatcher,
) : ViewModel() {

    @Inject
    constructor(
        sales: SaleRepository,
        products: ProductRepository,
        purchases: PurchaseRepository,
        clock: Clock,
        zone: ZoneId,
    ) : this(sales, products, purchases, clock, zone, Dispatchers.Default)

    private val currentDateFlow: Flow<LocalDate> = flow {
        while (true) {
            val nowZoned = clock.instant().atZone(zone)
            val date = nowZoned.toLocalDate()
            emit(date)
            val nextMidnight = date.plusDays(1).atStartOfDay(zone)
            val waitMs = Duration.between(nowZoned, nextMidnight).toMillis().coerceAtLeast(1L)
            delay(waitMs)
        }
    }.distinctUntilChanged()

    private val initialDate = LocalDate.now(clock.withZone(zone))
    private val shortDateFmt = DateTimeFormatter.ofPattern("dd/MM", Locale("vi", "VN"))

    val dateLabel: String = DateTimeFormatter
        .ofPattern("EEEE, dd/MM", Locale("vi", "VN"))
        .format(initialDate)
        .replaceFirstChar { it.uppercase() }

    private val todayInvoices: Flow<List<SaleInvoice>> = currentDateFlow.flatMapLatest { date ->
        val range = DateRange.ofDay(date, zone)
        sales.observeSalesBetween(range.from, range.toExclusive)
    }

    val today: StateFlow<Summary> = todayInvoices
        .map(Report::summarize)
        .distinctUntilChanged()
        .flowOn(computeDispatcher)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Summary(0, 0, 0, 0))

    val weeklyRevenue: StateFlow<List<DailyRevenuePoint>> = currentDateFlow.flatMapLatest { endDate ->
        val startDate = endDate.minusDays(6)
        val range = DateRange.ofDays(startDate, endDate, zone).getOrThrow()
        sales.observeSalesBetween(range.from, range.toExclusive).map { invoices ->
            val byDay = invoices.groupBy { it.createdAt.atZone(zone).toLocalDate() }
            (0L..6L).map { offset ->
                val day = startDate.plusDays(offset)
                val dayTotal = byDay[day].orEmpty().sumOf { it.total }
                DailyRevenuePoint(
                    label = shortDateFmt.format(day),
                    revenue = dayTotal,
                )
            }
        }
    }
        .distinctUntilChanged()
        .flowOn(computeDispatcher)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentSales: StateFlow<List<SaleInvoice>> = todayInvoices
        .map { list -> list.sortedByDescending { it.createdAt }.take(5) }
        .distinctUntilChanged()
        .flowOn(computeDispatcher)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val thisMonth: StateFlow<Summary> = currentDateFlow
        .map { YearMonth.from(it) }
        .distinctUntilChanged()
        .flatMapLatest { ym ->
            val range = DateRange.ofMonth(ym, zone)
            sales.observeSalesBetween(range.from, range.toExclusive)
        }
        .map(Report::summarize)
        .distinctUntilChanged()
        .flowOn(computeDispatcher)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Summary(0, 0, 0, 0))

    private val todayPurchases: Flow<List<PurchaseInvoice>> = currentDateFlow.flatMapLatest { date ->
        val range = DateRange.ofDay(date, zone)
        purchases.observePurchasesBetween(range.from, range.toExclusive)
    }

    private val monthPurchases: Flow<List<PurchaseInvoice>> = currentDateFlow
        .map { YearMonth.from(it) }
        .distinctUntilChanged()
        .flatMapLatest { ym ->
            val range = DateRange.ofMonth(ym, zone)
            purchases.observePurchasesBetween(range.from, range.toExclusive)
        }

    val purchaseSpend: StateFlow<PurchaseSpendSummary> = combine(todayPurchases, monthPurchases) { todayList, monthList ->
        PurchaseSpendSummary(
            todayTotal = todayList.sumOf { it.total },
            todayCount = todayList.size,
            monthTotal = monthList.sumOf { it.total },
            monthCount = monthList.size,
        )
    }
        .distinctUntilChanged()
        .flowOn(computeDispatcher)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PurchaseSpendSummary())

    val needsReview: StateFlow<List<Product>> = products.observeAll()
        .map { list -> list.filter { it.stockBase < 0L }.sortedBy { it.name.lowercase() } }
        .distinctUntilChanged()
        .flowOn(computeDispatcher)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}
