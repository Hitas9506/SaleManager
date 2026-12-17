package com.example.salemanager.domain.assistant

class FakeQuotaStore : QuotaStore {
    private var current: QuotaRecord? = null

    override fun get(): QuotaRecord? = current

    override fun put(record: QuotaRecord) {
        current = record
    }
}
