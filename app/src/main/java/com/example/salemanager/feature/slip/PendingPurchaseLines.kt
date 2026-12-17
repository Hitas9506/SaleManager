package com.example.salemanager.feature.slip

import com.example.salemanager.domain.PurchaseDraftLine
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PendingPurchaseLines @Inject constructor() {
    data class Payload(
        val lines: List<PurchaseDraftLine>,
        val supplierName: String = "",
    )

    private val ref = AtomicReference<Payload?>(null)

    fun offer(payload: Payload) {
        ref.set(payload)
    }

    fun consume(): Payload? = ref.getAndSet(null)
}
