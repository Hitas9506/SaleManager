package com.example.salemanager.feature.parties

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.salemanager.core.StoreEventPublisher
import com.example.salemanager.domain.LedgerResult
import com.example.salemanager.domain.PayPresets
import com.example.salemanager.domain.model.Customer
import com.example.salemanager.domain.model.PartyType
import com.example.salemanager.domain.model.Payment
import com.example.salemanager.domain.model.SaleInvoice
import com.example.salemanager.domain.repo.CustomerRepository
import com.example.salemanager.domain.repo.PaymentRepository
import com.example.salemanager.domain.repo.SaleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.util.UUID
import javax.inject.Inject

data class DebtInvoiceUi(
    val invoice: SaleInvoice,
    val remainingDebt: Long,
)

@HiltViewModel
class PartyDetailViewModel(
    val type: PartyType,
    val partyId: String,
    private val payments: PaymentRepository,
    private val sales: SaleRepository?,
    private val customers: CustomerRepository?,
    private val clock: Clock,
    private val eventPublisher: StoreEventPublisher? = null,
) : ViewModel() {

    constructor(
        type: PartyType,
        partyId: String,
        payments: PaymentRepository,
        clock: Clock,
    ) : this(type, partyId, payments, null, null, clock, null)

    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        payments: PaymentRepository,
        sales: SaleRepository,
        customers: CustomerRepository,
        clock: Clock,
        eventPublisher: StoreEventPublisher,
    ) : this(
        type = PartyType.valueOf(savedStateHandle.get<String>("type") ?: PartyType.CUSTOMER.name),
        partyId = savedStateHandle.get<String>("partyId").orEmpty(),
        payments = payments,
        sales = sales,
        customers = customers,
        clock = clock,
        eventPublisher = eventPublisher,
    )

    private var pendingPaymentId: String? = null
    private var pendingKey: Pair<Long, String>? = null
    private var submitting = false

    val customer: StateFlow<Customer?> = (customers?.observeCustomers() ?: flowOf(emptyList()))
        .map { list -> list.firstOrNull { it.id == partyId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val history: StateFlow<List<Payment>> = payments.observeFor(partyId)
        .map { list -> list.sortedByDescending { it.createdAt } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val debtInvoices: StateFlow<List<DebtInvoiceUi>> = combine(
        sales?.observeSalesForCustomer(partyId) ?: flowOf(emptyList()),
        payments.observeFor(partyId),
    ) { invoices, paymentList ->
        val creditInvoices = invoices
            .filter { it.debt > 0L }
            .sortedBy { it.createdAt }
        if (creditInvoices.isEmpty()) return@combine emptyList()

        val remaining = creditInvoices.associate { it.number to it.debt }.toMutableMap()
        val untaggedPayments = mutableListOf<Payment>()

        for (p in paymentList.sortedBy { it.createdAt }) {
            val match = INVOICE_TAG_REGEX.find(p.note)
            if (match != null) {
                var left = p.amount
                val numbers = match.groupValues[1].split(',').map { it.trim() }.filter { it.isNotEmpty() }
                for (num in numbers) {
                    if (left <= 0L) break
                    val due = remaining[num] ?: 0L
                    if (due > 0L) {
                        val applied = minOf(left, due)
                        remaining[num] = due - applied
                        left -= applied
                    }
                }
                if (left > 0L) {
                    for (inv in creditInvoices) {
                        if (left <= 0L) break
                        val due = remaining[inv.number] ?: 0L
                        if (due > 0L) {
                            val applied = minOf(left, due)
                            remaining[inv.number] = due - applied
                            left -= applied
                        }
                    }
                }
            } else {
                untaggedPayments += p
            }
        }

        for (p in untaggedPayments) {
            var left = p.amount
            for (inv in creditInvoices) {
                if (left <= 0L) break
                val due = remaining[inv.number] ?: 0L
                if (due > 0L) {
                    val applied = minOf(left, due)
                    remaining[inv.number] = due - applied
                    left -= applied
                }
            }
        }

        creditInvoices
            .mapNotNull { inv ->
                val rem = remaining[inv.number] ?: 0L
                if (rem > 0L) DebtInvoiceUi(invoice = inv, remainingDebt = rem) else null
            }
            .sortedByDescending { it.invoice.createdAt }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun presets(balance: Long): List<Long> = PayPresets.options(balance)

    suspend fun paySelectedInvoices(
        selected: List<DebtInvoiceUi>,
        amountText: String,
        note: String,
    ): LedgerResult {
        val tag = if (selected.isNotEmpty()) {
            "[HD:${selected.joinToString(",") { it.invoice.number }}]"
        } else {
            ""
        }
        val combinedNote = listOf(tag, note.trim()).filter { it.isNotEmpty() }.joinToString(" ")
        return pay(amountText, combinedNote)
    }

    suspend fun pay(amountText: String, note: String): LedgerResult {
        if (submitting) throw IllegalStateException("Đang ghi nhận phiếu")
        val cleaned = amountText.trim().replace(".", "").replace(",", "")
        val amount = cleaned.toLongOrNull() ?: return LedgerResult.NonPositive
        val trimmedNote = note.trim()
        val key = amount to trimmedNote
        if (pendingKey != key) {
            pendingKey = key
            pendingPaymentId = UUID.randomUUID().toString()
        }
        val paymentId = pendingPaymentId ?: UUID.randomUUID().toString().also { pendingPaymentId = it }
        submitting = true
        try {
            val res = payments.record(type, partyId, amount, trimmedNote, clock.instant(), paymentId)
            if (res is LedgerResult.Ok) {
                pendingPaymentId = null
                pendingKey = null
                val targetName = customer.value?.name ?: "khách hàng"
                viewModelScope.launch {
                    eventPublisher?.publishPayment(targetName, amount, paymentId)
                }
            }
            return res
        } finally {
            submitting = false
        }
    }

    private companion object {
        val INVOICE_TAG_REGEX = Regex("\\[HD:([^\\]]+)]")
    }
}
