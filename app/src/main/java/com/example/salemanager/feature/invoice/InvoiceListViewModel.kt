package com.example.salemanager.feature.invoice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.salemanager.domain.TextFold
import com.example.salemanager.domain.model.SaleInvoice
import com.example.salemanager.domain.repo.SaleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

enum class InvoiceDateFilter(val label: String) {
    ALL("Tất cả"),
    TODAY("Hôm nay"),
    WEEK("7 ngày"),
    MONTH("30 ngày"),
    THIS_MONTH("Tháng này"),
    LAST_MONTH("Tháng trước"),
    CUSTOM("Tùy chọn ngày"),
}

enum class InvoiceStatusFilter(val label: String) {
    ALL("Tất cả"),
    PAID("Đã thanh toán"),
    DEBT("Ghi nợ"),
}

data class InvoiceListUiState(
    val invoices: List<SaleInvoice> = emptyList(),
    val query: String = "",
    val dateFilter: InvoiceDateFilter = InvoiceDateFilter.ALL,
    val statusFilter: InvoiceStatusFilter = InvoiceStatusFilter.ALL,
    val customFrom: LocalDate? = null,
    val customTo: LocalDate? = null,
) {
    val activeFilterCount: Int
        get() = (if (statusFilter != InvoiceStatusFilter.ALL) 1 else 0) +
            (if (dateFilter != InvoiceDateFilter.ALL || customFrom != null || customTo != null) 1 else 0)
}

@HiltViewModel
class InvoiceListViewModel(
    private val sales: SaleRepository,
    private val clock: Clock,
    private val zone: ZoneId,
    computeDispatcher: CoroutineDispatcher,
) : ViewModel() {

    @Inject
    constructor(
        sales: SaleRepository,
        clock: Clock,
        zone: ZoneId,
    ) : this(sales, clock, zone, Dispatchers.Default)

    private val query = MutableStateFlow("")
    private val dateFilter = MutableStateFlow(InvoiceDateFilter.ALL)
    private val statusFilter = MutableStateFlow(InvoiceStatusFilter.ALL)
    private val customRange = MutableStateFlow<Pair<LocalDate?, LocalDate?>>(null to null)

    val state: StateFlow<InvoiceListUiState> = combine(
        sales.observeSalesBetween(
            from = Instant.parse("2020-01-01T00:00:00Z"),
            to = clock.instant().plusSeconds(86_400L * 365),
        ),
        query,
        dateFilter,
        statusFilter,
        customRange,
    ) { allSales, q, df, sf, range ->
        val today = clock.instant().atZone(zone).toLocalDate()
        val (fromInstant, toExclusiveInstant) = when (df) {
            InvoiceDateFilter.ALL -> null to null
            InvoiceDateFilter.TODAY -> today.atStartOfDay(zone).toInstant() to null
            InvoiceDateFilter.WEEK -> today.minusDays(6).atStartOfDay(zone).toInstant() to null
            InvoiceDateFilter.MONTH -> today.minusDays(29).atStartOfDay(zone).toInstant() to null
            InvoiceDateFilter.THIS_MONTH -> today.withDayOfMonth(1).atStartOfDay(zone).toInstant() to null
            InvoiceDateFilter.LAST_MONTH -> {
                val firstOfThisMonth = today.withDayOfMonth(1)
                firstOfThisMonth.minusMonths(1).atStartOfDay(zone).toInstant() to
                    firstOfThisMonth.atStartOfDay(zone).toInstant()
            }
            InvoiceDateFilter.CUSTOM -> {
                range.first?.atStartOfDay(zone)?.toInstant() to
                    range.second?.plusDays(1)?.atStartOfDay(zone)?.toInstant()
            }
        }
        val foldedQuery = TextFold.fold(q)

        val filtered = allSales
            .asSequence()
            .filter { inv ->
                (fromInstant == null || !inv.createdAt.isBefore(fromInstant)) &&
                    (toExclusiveInstant == null || inv.createdAt.isBefore(toExclusiveInstant))
            }
            .filter { inv ->
                when (sf) {
                    InvoiceStatusFilter.ALL -> true
                    InvoiceStatusFilter.PAID -> inv.debt <= 0L
                    InvoiceStatusFilter.DEBT -> inv.debt > 0L
                }
            }
            .filter { inv ->
                if (foldedQuery.isEmpty()) {
                    true
                } else {
                    TextFold.fold(inv.number).contains(foldedQuery) ||
                        TextFold.fold(inv.customerName).contains(foldedQuery) ||
                        inv.lines.any { TextFold.fold(it.productName).contains(foldedQuery) }
                }
            }
            .sortedByDescending { it.createdAt }
            .toList()

        InvoiceListUiState(
            invoices = filtered,
            query = q,
            dateFilter = df,
            statusFilter = sf,
            customFrom = range.first,
            customTo = range.second,
        )
    }.distinctUntilChanged()
        .flowOn(computeDispatcher)
        .stateIn(viewModelScope, SharingStarted.Eagerly, InvoiceListUiState())

    fun setQuery(q: String) {
        query.value = q
    }

    fun setDateFilter(filter: InvoiceDateFilter) {
        if (filter != InvoiceDateFilter.CUSTOM) {
            customRange.value = null to null
        }
        dateFilter.value = filter
    }

    fun setStatusFilter(filter: InvoiceStatusFilter) {
        statusFilter.value = filter
    }

    fun setCustomDateRange(from: LocalDate?, to: LocalDate?) {
        customRange.value = from to to
        dateFilter.value = if (from == null && to == null) {
            InvoiceDateFilter.ALL
        } else {
            InvoiceDateFilter.CUSTOM
        }
    }

    fun resetFilters() {
        statusFilter.value = InvoiceStatusFilter.ALL
        dateFilter.value = InvoiceDateFilter.ALL
        customRange.value = null to null
    }

    suspend fun deleteInvoice(number: String): Boolean =
        runCatching { sales.deleteSale(number) }.isSuccess
}
