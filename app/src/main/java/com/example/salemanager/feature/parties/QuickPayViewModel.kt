package com.example.salemanager.feature.parties

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.salemanager.core.StoreEventPublisher
import com.example.salemanager.domain.LedgerResult
import com.example.salemanager.domain.import.MoneyParser
import com.example.salemanager.domain.repo.PaymentRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Clock
import java.util.UUID
import javax.inject.Inject

data class QuickPayState(
    val party: PartyRow? = null,
    val amountText: String = "",
    val note: String = "",
    val saving: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class QuickPayViewModel @Inject constructor(
    private val payments: PaymentRepository,
    private val clock: Clock,
    private val eventPublisher: StoreEventPublisher? = null,
) : ViewModel() {
    private val _state = MutableStateFlow(QuickPayState())
    val state: StateFlow<QuickPayState> = _state.asStateFlow()

    private var pendingPaymentId: String? = null

    fun openFor(party: PartyRow) {
        pendingPaymentId = UUID.randomUUID().toString()
        _state.value = QuickPayState(party = party)
    }

    fun dismiss() {
        pendingPaymentId = null
        _state.value = QuickPayState()
    }

    fun applyPreset(amount: Long) {
        _state.value = _state.value.copy(amountText = amount.toString(), error = null)
    }

    fun setAmountText(value: String) {
        _state.value = _state.value.copy(amountText = value, error = null)
    }

    fun setNote(value: String) {
        _state.value = _state.value.copy(note = value, error = null)
    }

    suspend fun submit(): Boolean {
        val current = _state.value
        val target = current.party ?: return false
        if (current.saving) return false

        val amount = MoneyParser.parse(current.amountText) ?: 0L
        if (amount <= 0L) {
            _state.value = current.copy(error = "Số tiền phải lớn hơn 0")
            return false
        }

        val paymentId = pendingPaymentId ?: UUID.randomUUID().toString().also { pendingPaymentId = it }
        _state.value = current.copy(saving = true, error = null)
        return try {
            when (
                payments.record(
                    type = target.type,
                    partyId = target.id,
                    amount = amount,
                    note = current.note.trim(),
                    now = clock.instant(),
                    paymentId = paymentId,
                )
            ) {
                is LedgerResult.Ok -> {
                    pendingPaymentId = null
                    _state.value = QuickPayState()
                    viewModelScope.launch {
                        eventPublisher?.publishPayment(target.name, amount, paymentId)
                    }
                    true
                }
                LedgerResult.NonPositive -> {
                    _state.value = _state.value.copy(saving = false, error = "Số tiền phải lớn hơn 0")
                    false
                }
                LedgerResult.ExceedsBalance -> {
                    _state.value = _state.value.copy(saving = false, error = "Số tiền vượt quá số nợ")
                    false
                }
            }
        } catch (e: Throwable) {
            _state.value = _state.value.copy(saving = false, error = e.message ?: "Không ghi được thanh toán")
            false
        }
    }
}
