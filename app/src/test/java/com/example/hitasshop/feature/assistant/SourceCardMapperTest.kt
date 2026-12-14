package com.example.hitasshop.feature.assistant

import com.example.hitasshop.data.memory.InMemoryStore
import com.example.hitasshop.domain.Fixtures
import com.example.hitasshop.domain.assistant.SourceRef
import com.example.hitasshop.domain.model.Customer
import com.example.hitasshop.domain.model.PartyType
import com.example.hitasshop.domain.model.Supplier
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class SourceCardMapperTest {
    @Test
    fun `party card shows balance, customer link, hides suppliers and missing records`() = runTest {
        val s = InMemoryStore().also {
            it.upsert(Customer("c1", "Anh Ba", balance = 300_000))
            it.upsert(Supplier("s1", "Ngọc Vinh", balance = 100_000))
        }
        val m = SourceCardMapper(s, s, s)
        assertEquals(
            SourceCard(
                title = "Anh Ba",
                subtitle = "Còn nợ: 300.000 đ",
                productId = null,
                link = AssistantLink.CustomerDetail("c1"),
                linkLabel = "Xem công nợ",
            ),
            m.map(SourceRef.PartyRef(PartyType.CUSTOMER, "c1")),
        )
        assertNull(m.map(SourceRef.PartyRef(PartyType.SUPPLIER, "s1")))
        assertNull(m.map(SourceRef.ProductRef("zzz")))
    }

    @Test
    fun `summary ref maps to visual RevenueCardData with Overview link and product maps to ProductDetail`() = runTest {
        val s = InMemoryStore().also {
            it.upsert(Fixtures.wire(stockBase = 2_000L, stockValue = 400_000L))
        }
        val m = SourceCardMapper(s, s, s)

        val summaryCard = m.map(
            SourceRef.SummaryRef(
                from = LocalDate.of(2026, 12, 12),
                to = LocalDate.of(2026, 12, 12),
                revenue = 16_000L,
                grossProfit = 6_000L,
                invoiceCount = 1,
                debtIssued = 0L,
            ),
        )
        assertEquals("Doanh thu 12/12/2026", summaryCard?.title)
        assertEquals(AssistantLink.Overview, summaryCard?.link)
        assertEquals("Xem trang doanh thu", summaryCard?.linkLabel)
        assertEquals(
            RevenueCardData(
                periodLabel = "Doanh thu 12/12/2026",
                revenue = 16_000L,
                grossProfit = 6_000L,
                invoiceCount = 1,
                debtIssued = 0L,
            ),
            summaryCard?.revenueData,
        )

        val productCard = m.map(SourceRef.ProductRef("p1"))
        assertEquals("p1", productCard?.productId)
        assertEquals(AssistantLink.ProductDetail("p1"), productCard?.link)
        assertEquals("Xem sản phẩm", productCard?.linkLabel)
    }
}
