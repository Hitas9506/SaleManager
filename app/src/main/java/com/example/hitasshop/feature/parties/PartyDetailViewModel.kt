package com.example.hitasshop.feature.parties

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.hitasshop.domain.LedgerResult
import com.example.hitasshop.domain.PayPresets
import com.example.hitasshop.domain.model.PartyType
import com.example.hitasshop.domain.model.Payment
import com.example.hitasshop.domain.repo.PaymentRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class PartyDetailViewModel(
    val type: PartyType,
    val partyId: String,
    private val payments: PaymentRepository,
    private val clock: Clock,
) : ViewModel() {

    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        payments: PaymentRepository,
        clock: Clock,
    ) : this(
        type = PartyType.valueOf(savedStateHandle.get<String>("type") ?: PartyType.CUSTOMER.name),
        partyId = savedStateHandle.get<String>("partyId").orEmpty(),
        payments = payments,
        clock = clock,
    )

    private var pendingPaymentId: String? = null
    private var pendingKey: Pair<Long, String>? = null
    private var submitting = false

    val history: StateFlow<List<Payment>> = payments.observeFor(partyId)
        .map { list -> list.sortedByDescending { it.createdAt } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun presets(balance: Long): List<Long> = PayPresets.options(balance)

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
            }
            return res
        } finally {
            submitting = false
        }
    }
}
