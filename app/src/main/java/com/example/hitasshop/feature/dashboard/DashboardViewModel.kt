package com.example.hitasshop.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.hitasshop.domain.DateRange
import com.example.hitasshop.domain.Report
import com.example.hitasshop.domain.Summary
import com.example.hitasshop.domain.model.Product
import com.example.hitasshop.domain.model.SaleInvoice
import com.example.hitasshop.domain.repo.ProductRepository
import com.example.hitasshop.domain.repo.SaleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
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

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DashboardViewModel @Inject constructor(
    sales: SaleRepository,
    products: ProductRepository,
    clock: Clock,
    zone: ZoneId,
) : ViewModel() {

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
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Summary(0, 0, 0, 0))

    val recentSales: StateFlow<List<SaleInvoice>> = todayInvoices
        .map { list -> list.sortedByDescending { it.createdAt }.take(5) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val thisMonth: StateFlow<Summary> = currentDateFlow
        .map { YearMonth.from(it) }
        .distinctUntilChanged()
        .flatMapLatest { ym ->
            val range = DateRange.ofMonth(ym, zone)
            sales.observeSalesBetween(range.from, range.toExclusive)
        }
        .map(Report::summarize)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Summary(0, 0, 0, 0))

    val needsReview: StateFlow<List<Product>> = products.observeAll()
        .map { list -> list.filter { it.stockBase < 0L }.sortedBy { it.name.lowercase() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}
