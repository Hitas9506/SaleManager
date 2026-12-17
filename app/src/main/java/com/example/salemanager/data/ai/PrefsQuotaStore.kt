package com.example.salemanager.data.ai

import android.content.Context
import com.example.salemanager.domain.assistant.QuotaRecord
import com.example.salemanager.domain.assistant.QuotaStore
import java.time.LocalDate

class PrefsQuotaStore(
    context: Context,
    name: String = "assistant_quota",
) : QuotaStore {
    private val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    override fun get(): QuotaRecord? {
        val dateStr = prefs.getString(KEY_DATE, null) ?: return null
        val date = runCatching { LocalDate.parse(dateStr) }.getOrNull() ?: return null
        val used = prefs.getInt(KEY_USED, 0)
        return QuotaRecord(date, used)
    }

    override fun put(record: QuotaRecord) {
        prefs.edit()
            .putString(KEY_DATE, record.date.toString())
            .putInt(KEY_USED, record.used)
            .apply()
    }

    private companion object {
        const val KEY_DATE = "date"
        const val KEY_USED = "used"
    }
}
