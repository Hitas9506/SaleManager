package com.example.salemanager.domain.assistant

import com.example.salemanager.data.memory.InMemoryStore
import com.example.salemanager.domain.Fixtures
import com.example.salemanager.domain.SaleBuilder
import com.example.salemanager.domain.SaleDraft
import com.example.salemanager.domain.SaleDraftLine
import com.example.salemanager.domain.SaleOutcome
import com.example.salemanager.domain.model.Customer
import com.example.salemanager.domain.model.PartyType
import com.example.salemanager.domain.model.PriceTier
import com.example.salemanager.domain.model.Supplier
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

class ToolExecutorTest {
    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")
    private val clock = Clock.fixed(Instant.parse("2026-12-06T03:00:00Z"), zone)

    private fun store() = InMemoryStore().also { s ->
        runBlocking {
            s.upsert(Fixtures.wire().copy(category = "Đồ điện"))
            s.upsert(Customer("c1", "Anh Ba", phone = "0909123456", balance = 300_000))
            s.upsert(Customer("c2", "Chị Tư", phone = "0911000111", balance = 100_000))
            s.upsert(Supplier("s1", "Cadivi", phone = "0988777666", balance = 50_000))
        }
    }

    private fun exec(s: InMemoryStore) = ToolExecutor(s, s, s, s, clock, zone)

    private fun call(name: String, vararg a: Pair<String, String>) =
        ToolCall(name, JsonObject(a.associate { it.first to JsonPrimitive(it.second) }))

    private suspend fun sell(s: InMemoryStore, number: String, at: String) {
        val ok = SaleBuilder.build(
            SaleDraft(null, PriceTier.RETAIL, listOf(SaleDraftLine("p1", "roll", 1000)), 230_000),
            mapOf("p1" to s.get("p1")!!),
            null,
            number,
            Instant.parse(at),
        ) as SaleOutcome.Ok
        s.commit(ok)
    }

    @Test
    fun `search_products returns stock, prices and a product source`() = runTest {
        val r = exec(store()).execute(call("search_products", "query" to "day dien"))
        assertEquals(listOf<SourceRef>(SourceRef.ProductRef("p1")), r.sources)
        assertTrue(r.json.toString().contains("\"stockBase\":2500"))
    }

    @Test
    fun `search with no match returns a note and no sources`() = runTest {
        val r = exec(store()).execute(call("search_products", "query" to "máy khoan"))
        assertTrue(r.sources.isEmpty())
        assertTrue(r.json.toString().contains("Không có hàng khớp trong kho"))
    }

    @Test
    fun `sales_summary counts the whole last day in store time zone`() = runTest {
        val s = store()
        sell(s, "HD1", "2026-12-05T16:59:00Z")
        sell(s, "HD2", "2026-12-05T17:01:00Z")
        val r = exec(s).execute(call("sales_summary", "from" to "2026-12-05", "to" to "2026-12-05"))
        assertEquals(230_000L, r.json["revenue"]!!.jsonPrimitive.long)
        assertEquals(1, r.json["invoiceCount"]!!.jsonPrimitive.int)
    }

    @Test
    fun `sales_summary rejects reversed, too long and malformed ranges`() = runTest {
        val e = exec(store())
        listOf(
            "2026-12-06" to "2026-12-05",
            "2025-01-01" to "2026-12-06",
            "05/12/2026" to "2026-12-06",
        ).forEach { (f, t) ->
            assertTrue(
                "$f..$t",
                e.execute(call("sales_summary", "from" to f, "to" to t)).json.containsKey("error"),
            )
        }
    }

    @Test
    fun `top_debts is sorted, totals, and never exposes phone numbers`() = runTest {
        val s = store()
        val e = exec(s)
        val c = e.execute(call("top_debts", "party" to "CUSTOMER"))
        assertEquals(400_000L, c.json["total"]!!.jsonPrimitive.long)
        assertEquals(
            listOf(SourceRef.PartyRef(PartyType.CUSTOMER, "c1"), SourceRef.PartyRef(PartyType.CUSTOMER, "c2")),
            c.sources,
        )
        val all = c.json.toString() +
            e.execute(call("top_debts", "party" to "SUPPLIER")).json +
            e.execute(call("search_products", "query" to "dây")).json
        listOf("0909", "0911", "0988").forEach { assertFalse(it, all.contains(it)) }
    }

    @Test
    fun `unknown tool, missing argument and bad enum return errors instead of throwing`() = runTest {
        val e = exec(store())
        assertTrue(e.execute(call("drop_database")).json.containsKey("error"))
        assertTrue(e.execute(call("search_products")).json.containsKey("error"))
        assertTrue(e.execute(call("top_debts", "party" to "ALIEN")).json.containsKey("error"))
    }

    @Test
    fun `find_alternatives works with query or category when productId is absent`() = runTest {
        val s = store().apply {
            upsert(
                Fixtures.wire().copy(
                    id = "p_socket",
                    name = "Ổ cắm Sino 3 chấu",
                    category = "Đồ điện",
                    stockBase = 12,
                ),
            )
            upsert(
                Fixtures.wire().copy(
                    id = "p_switch",
                    name = "Công tắc đơn Panasonic",
                    category = "Đồ điện",
                    stockBase = 8,
                ),
            )
        }
        val e = exec(s)
        val byQuery = e.execute(call("find_alternatives", "query" to "ổ cắm"))
        val alts = byQuery.json["alternatives"]!!.jsonArray
        assertTrue(alts.any { it.jsonObject["id"]?.jsonPrimitive?.content == "p_socket" })
        assertTrue(byQuery.sources.contains(SourceRef.ProductRef("p_socket")))

        val byCategory = e.execute(call("find_alternatives", "category" to "Đồ điện"))
        assertTrue(byCategory.json["alternatives"]!!.jsonArray.isNotEmpty())
    }

    @Test
    fun `search_products supports category and stockStatus filters without query`() = runTest {
        val s = store().apply {
            upsert(
                Fixtures.wire().copy(
                    id = "p_out",
                    name = "Bóng đèn LED 9W",
                    category = "Đồ điện",
                    stockBase = 0L,
                ),
            )
            upsert(
                Fixtures.wire().copy(
                    id = "p_low",
                    name = "Cầu dao nhỏ",
                    category = "Đồ điện",
                    stockBase = 3L,
                ),
            )
            upsert(
                Fixtures.wire().copy(
                    id = "p_water",
                    name = "Ống nước PVC 21",
                    category = "Đồ nước",
                    stockBase = 0L,
                ),
            )
        }
        val e = exec(s)
        val outElec = e.execute(call("search_products", "category" to "Đồ điện", "stockStatus" to "OUT_OF_STOCK"))
        val outIds = outElec.json["matches"]!!.jsonArray.map { it.jsonObject["id"]!!.jsonPrimitive.content }
        assertEquals(listOf("p_out"), outIds)

        val lowAll = e.execute(call("search_products", "stockStatus" to "LOW_STOCK"))
        val lowIds = lowAll.json["matches"]!!.jsonArray.map { it.jsonObject["id"]!!.jsonPrimitive.content }
        assertTrue(lowIds.contains("p_low"))
    }

    @Test
    fun `search_products returns availableCategories when no match`() = runTest {
        val r = exec(store()).execute(call("search_products", "query" to "máy khoan"))
        assertTrue(r.json.toString().contains("Không có hàng khớp trong kho"))
        val cats = r.json["availableCategories"]!!.jsonArray.map { it.jsonPrimitive.content }
        assertTrue(cats.contains("Đồ điện"))
    }

    @Test
    fun `top_debts filters by customer name query without exposing phone`() = runTest {
        val s = store().apply {
            upsert(Customer("c3", "Anh Năm", phone = "0977123456", balance = 0L))
        }
        val e = exec(s)
        val r = e.execute(call("top_debts", "party" to "CUSTOMER", "query" to "chị tư"))
        val items = r.json["items"]!!.jsonArray
        assertEquals(1, items.size)
        assertEquals("c2", items[0].jsonObject["id"]!!.jsonPrimitive.content)
        assertFalse(r.json.toString().contains("0911"))

        val zeroDebt = e.execute(call("top_debts", "party" to "CUSTOMER", "query" to "anh năm"))
        assertEquals(1, zeroDebt.json["items"]!!.jsonArray.size)
        assertEquals(0L, zeroDebt.json["total"]!!.jsonPrimitive.long)
    }

    @Test
    fun `find_alternatives suggests only functionally similar items and never unrelated category items`() = runTest {
        val s = store().apply {
            upsert(Fixtures.wire().copy(id = "p_tape_elec", name = "Băng keo điện", category = "Đồ điện", stockBase = 50L))
            upsert(Fixtures.wire().copy(id = "p_tape_water", name = "Băng tan quấn ống nước", category = "Đồ nước", stockBase = 40L))
            upsert(Fixtures.wire().copy(id = "p_socket", name = "Ổ cắm điện 3 chấu", category = "Đồ điện", stockBase = 20L))
            upsert(Fixtures.wire().copy(id = "p_plate", name = "Mặt nạ 3 lỗ Panasonic", category = "Đồ điện", stockBase = 15L))
            upsert(Fixtures.wire().copy(id = "p_led", name = "Bóng đèn LED 9W", category = "Đồ điện", stockBase = 30L))
        }
        val e = exec(s)
        val res = e.execute(call("find_alternatives", "query" to "băng keo trong", "category" to "Đồ điện"))
        val ids = res.json["alternatives"]!!.jsonArray.map { it.jsonObject["id"]!!.jsonPrimitive.content }
        assertTrue(ids.contains("p_tape_elec"))
        assertTrue(ids.contains("p_tape_water"))
        assertFalse(ids.contains("p_socket"))
        assertFalse(ids.contains("p_plate"))
        assertFalse(ids.contains("p_led"))
    }

    @Test
    fun `find_alternatives caps results at 5 and returns empty when no functional match exists`() = runTest {
        val s = store().apply {
            (1..8).forEach { i ->
                upsert(Fixtures.wire().copy(id = "p_tape_$i", name = "Băng keo số $i", category = "Đồ điện", stockBase = 10L))
            }
            upsert(Fixtures.wire().copy(id = "p_socket", name = "Ổ cắm điện", category = "Đồ điện", stockBase = 10L))
        }
        val e = exec(s)
        val capped = e.execute(
            ToolCall(
                "find_alternatives",
                JsonObject(mapOf("query" to JsonPrimitive("băng keo"), "limit" to JsonPrimitive(10))),
            ),
        )
        assertEquals(5, capped.json["alternatives"]!!.jsonArray.size)

        val noMatch = e.execute(call("find_alternatives", "query" to "máy hàn", "category" to "Đồ điện"))
        assertTrue(noMatch.json["alternatives"]!!.jsonArray.isEmpty())
    }
}
