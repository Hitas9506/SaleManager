package com.example.salemanager.domain

import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import kotlin.random.Random

class InvoiceNumberTest {
    @Test
    fun `format is prefix date time and 4 random chars in store time zone`() {
        val n = InvoiceNumber.generate(
            prefix = "HD",
            now = Instant.parse("2026-12-05T03:04:05Z"),
            zone = ZoneId.of("Asia/Ho_Chi_Minh"),
            random = Random(1),
        )
        assertTrue(Regex("HD261205-100405-[A-Z0-9]{4}").matches(n))
    }
}
