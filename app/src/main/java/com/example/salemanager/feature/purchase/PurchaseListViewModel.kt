package com.example.salemanager.feature.purchase

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.salemanager.domain.TextFold
import com.example.salemanager.domain.model.PurchaseInvoice
import com.example.salemanager.domain.repo.PurchaseRepository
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

enum class PurchaseDateFilter(val label: String) {
    ALL("Tất cả"),
    TODAY("Hôm nay"),
    WEEK("7 ngày"),
    MONTH("30 ngày"),
    THIS_MONTH("Tháng này"),
    LAST_MONTH("Tháng trước"),
    CUSTOM("Tùy chọn ngày"),
}

data class PurchaseListUiState(
    val purchases: List<PurchaseInvoice> = emptyList(),
    val query: String = "",
    val dateFilter: PurchaseDateFilter = PurchaseDateFilter.ALL,
    val customFrom: LocalDate? = null,
    val customTo: LocalDate? = null,
) {
    val activeFilterCount: Int
        get() = if (dateFilter != PurchaseDateFilter.ALL || customFrom != null || customTo != null) 1 else 0
}

@HiltViewModel
class PurchaseListViewModel(
    private val purchases: PurchaseRepository,
    private val clock: Clock,
    private val zone: ZoneId,
    computeDispatcher: CoroutineDispatcher,
) : ViewModel() {

    @Inject
    constructor(
        purchases: PurchaseRepository,
        clock: Clock,
        zone: ZoneId,
    ) : this(purchases, clock, zone, Dispatchers.Default)

    private val query = MutableStateFlow("")
    private val dateFilter = MutableStateFlow(PurchaseDateFilter.ALL)
    private val customRange = MutableStateFlow<Pair<LocalDate?, LocalDate?>>(null to null)

    val state: StateFlow<PurchaseListUiState> = combine(
        purchases.observePurchasesBetween(
            from = Instant.parse("2020-01-01T00:00:00Z"),
            to = clock.instant().plusSeconds(86_400L * 365),
        ),
        query,
        dateFilter,
        customRange,
    ) { allPurchases, q, df, range ->
        val today = clock.instant().atZone(zone).toLocalDate()
        val (fromInstant, toExclusiveInstant) = when (df) {
            PurchaseDateFilter.ALL -> null to null
            PurchaseDateFilter.TODAY -> today.atStartOfDay(zone).toInstant() to null
            PurchaseDateFilter.WEEK -> today.minusDays(6).atStartOfDay(zone).toInstant() to null
            PurchaseDateFilter.MONTH -> today.minusDays(29).atStartOfDay(zone).toInstant() to null
            PurchaseDateFilter.THIS_MONTH -> today.withDayOfMonth(1).atStartOfDay(zone).toInstant() to null
            PurchaseDateFilter.LAST_MONTH -> {
                val firstOfThisMonth = today.withDayOfMonth(1)
                firstOfThisMonth.minusMonths(1).atStartOfDay(zone).toInstant() to
                    firstOfThisMonth.atStartOfDay(zone).toInstant()
            }
            PurchaseDateFilter.CUSTOM -> {
                range.first?.atStartOfDay(zone)?.toInstant() to
                    range.second?.plusDays(1)?.atStartOfDay(zone)?.toInstant()
            }
        }
        val foldedQuery = TextFold.fold(q)

        val filtered = allPurchases
            .asSequence()
            .filter { p ->
                (fromInstant == null || !p.createdAt.isBefore(fromInstant)) &&
                    (toExclusiveInstant == null || p.createdAt.isBefore(toExclusiveInstant))
            }
            .filter { p ->
                if (foldedQuery.isEmpty()) {
                    true
                } else {
                    TextFold.fold(p.number).contains(foldedQuery) ||
                        TextFold.fold(p.supplierName).contains(foldedQuery) ||
                        p.lines.any { TextFold.fold(it.productName).contains(foldedQuery) }
                }
            }
            .sortedByDescending { it.createdAt }
            .toList()

        PurchaseListUiState(
            purchases = filtered,
            query = q,
            dateFilter = df,
            customFrom = range.first,
            customTo = range.second,
        )
    }.distinctUntilChanged()
        .flowOn(computeDispatcher)
        .stateIn(viewModelScope, SharingStarted.Eagerly, PurchaseListUiState())

    fun setQuery(q: String) {
        query.value = q
    }

    fun setDateFilter(filter: PurchaseDateFilter) {
        if (filter != PurchaseDateFilter.CUSTOM) {
            customRange.value = null to null
        }
        dateFilter.value = filter
    }

    fun setCustomDateRange(from: LocalDate?, to: LocalDate?) {
        customRange.value = from to to
        dateFilter.value = if (from == null && to == null) {
            PurchaseDateFilter.ALL
        } else {
            PurchaseDateFilter.CUSTOM
        }
    }

    fun resetFilters() {
        dateFilter.value = PurchaseDateFilter.ALL
        customRange.value = null to null
    }

    suspend fun deletePurchase(number: String): Boolean =
        runCatching { purchases.deletePurchase(number) }.isSuccess
}
