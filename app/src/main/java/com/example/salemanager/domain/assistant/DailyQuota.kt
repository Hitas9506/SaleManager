package com.example.salemanager.domain.assistant

import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

data class QuotaRecord(val date: LocalDate, val used: Int)

interface QuotaStore {
    fun get(): QuotaRecord?
    fun put(record: QuotaRecord)
}

class DailyQuota(
    private val store: QuotaStore,
    private val clock: Clock,
    private val zone: ZoneId,
    val limit: Int = 50,
) {
    private fun today(): LocalDate = clock.instant().atZone(zone).toLocalDate()

    private fun currentUsed(): Int {
        val today = today()
        val record = store.get()
        return if (record != null && record.date == today) record.used else 0
    }

    @Synchronized
    fun tryAcquire(): Boolean {
        val today = today()
        val used = currentUsed()
        if (used >= limit) return false
        store.put(QuotaRecord(today, used + 1))
        return true
    }

    @Synchronized
    fun refund() {
        val today = today()
        val used = currentUsed()
        if (used > 0) {
            store.put(QuotaRecord(today, used - 1))
        }
    }

    @Synchronized
    fun remaining(): Int = (limit - currentUsed()).coerceAtLeast(0)
}
