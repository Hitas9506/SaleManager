package com.example.salemanager.data.ai

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.salemanager.domain.assistant.DailyQuota
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class PrefsQuotaStoreTest {
    @Test
    fun differentPreferenceNamesDoNotShareCounters() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        ctx.getSharedPreferences("assistant_quota_test", Context.MODE_PRIVATE).edit().clear().commit()
        ctx.getSharedPreferences("slip_quota_test", Context.MODE_PRIVATE).edit().clear().commit()

        val clock = Clock.fixed(Instant.parse("2026-12-06T03:00:00Z"), ZoneOffset.UTC)
        val assistantQuota = DailyQuota(PrefsQuotaStore(ctx, "assistant_quota_test"), clock, ZoneOffset.UTC, limit = 50)
        val slipQuota = DailyQuota(PrefsQuotaStore(ctx, "slip_quota_test"), clock, ZoneOffset.UTC, limit = 30)

        assistantQuota.tryAcquire()
        assistantQuota.tryAcquire()

        assertEquals(48, assistantQuota.remaining())
        assertEquals(30, slipQuota.remaining())

        slipQuota.tryAcquire()
        assertEquals(48, assistantQuota.remaining())
        assertEquals(29, slipQuota.remaining())
    }
}
