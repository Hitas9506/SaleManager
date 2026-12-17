package com.example.salemanager.feature.slip

import androidx.lifecycle.ViewModel
import com.example.salemanager.domain.SaleDraftLine
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PendingSaleLines @Inject constructor() {
    data class Payload(
        val lines: List<SaleDraftLine>,
        val customerName: String = "",
    )

    private val ref = AtomicReference<Payload?>(null)

    fun offer(payload: Payload) {
        ref.set(payload)
    }

    fun consume(): Payload? = ref.getAndSet(null)
}

@HiltViewModel
class PendingCartHostViewModel @Inject constructor(
    val pending: PendingSaleLines,
    val pendingPurchase: PendingPurchaseLines,
) : ViewModel()
