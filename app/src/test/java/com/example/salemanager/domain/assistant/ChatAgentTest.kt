package com.example.salemanager.domain.assistant

import com.example.salemanager.data.memory.InMemoryStore
import com.example.salemanager.domain.Fixtures
import com.example.salemanager.domain.model.PriceKind
import com.example.salemanager.domain.model.PriceRule
import com.example.salemanager.domain.model.PriceTier
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class ChatAgentTest {
    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")
    private val clock = Clock.fixed(Instant.parse("2026-12-06T03:00:00Z"), zone)
    private val alt = Fixtures.wire().copy(
        id = "p2",
        name = "Dây điện 4.0",
        category = "Đồ điện",
        stockBase = 1000,
        prices = listOf(PriceRule("m", PriceTier.RETAIL, PriceKind.FIXED, 38_000)),
    )

    private fun store() = InMemoryStore().also { s ->
        runBlocking {
            s.upsert(Fixtures.wire().copy(category = "Đồ điện"))
            s.upsert(alt)
        }
    }

    private fun agent(gw: ModelGateway, s: InMemoryStore = store(), limit: Int = 50) = ChatAgent(
        gw,
        ToolExecutor(s, s, s, s, clock, zone),
        s,
        DailyQuota(FakeQuotaStore(), clock, zone, limit),
        clock,
        zone,
    )

    private fun search(q: String) =
        ModelReply.Calls(listOf(ToolCall("search_products", JsonObject(mapOf("query" to JsonPrimitive(q))))))

    @Test
    fun `plain reply is returned and the model sees the system prompt and today's date`() = runTest {
        val gw = FakeGateway(Result.success(ModelReply.Text("Xin chào")))
        val a = agent(gw).ask("chào", null, emptyList())
        assertEquals(AgentAnswer("Xin chào", emptyList(), false), a)
        assertEquals(AssistantPrompt.SYSTEM, gw.systems.single())
        assertTrue((gw.histories[0].last().parts[0] as ModelPart.Text).text.contains("2026-12-06"))
    }

    @Test
    fun `tool call round trip feeds the result back and returns sources`() = runTest {
        val gw = FakeGateway(
            Result.success(search("dây điện 2.5")),
            Result.success(ModelReply.Text("Còn 2 cuộn 5 m")),
        )
        val a = agent(gw).ask("dây điện 2.5 còn không", null, emptyList())
        assertEquals(
            listOf<SourceRef>(SourceRef.ProductRef("p1"), SourceRef.ProductRef("p2")),
            a.sources,
        )
        assertTrue(gw.histories[1].last().parts.single() is ModelPart.FunctionResponse)
    }

    @Test
    fun `photo of an item not in the catalog shows no product cards`() = runTest {
        val gw = FakeGateway(
            Result.success(search("máy khoan xyz")),
            Result.success(ModelReply.Text("Không thấy trong kho")),
        )
        val a = agent(gw).ask("", byteArrayOf(1, 2, 3), emptyList())
        assertTrue(a.sources.isEmpty())
        assertFalse(a.usedFallback)
    }

    @Test
    fun `endless tool calls stop at the round limit`() = runTest {
        val gw = FakeGateway(Result.success(search("dây")))
        val a = agent(gw).ask("dây", null, emptyList())
        assertEquals(ChatAgent.MAX_TOOL_ROUNDS, gw.calls)
        assertEquals(ChatAgent.GIVE_UP_TEXT, a.text)
    }

    @Test
    fun `unknown tool from the model does not crash the loop`() = runTest {
        val bad = ModelReply.Calls(listOf(ToolCall("drop_database", JsonObject(emptyMap()))))
        val a = agent(FakeGateway(Result.success(bad), Result.success(ModelReply.Text("ok"))))
            .ask("x", null, emptyList())
        assertEquals("ok", a.text)
    }


    @Test
    fun `transient gateway failure retries then returns reply`() = runTest {
        val gw = FakeGateway(Result.failure(IOException("offline")), Result.success(ModelReply.Text("ok")))
        val answer = agent(gw).ask("chào", null, emptyList())
        assertEquals("ok", answer.text)
        assertEquals(2, gw.calls)
    }

    @Test
    fun `gateway failure falls back to rule based alternatives`() = runTest {
        val a = agent(FakeGateway(Result.failure(IOException("offline"))))
            .ask("day dien 2.5", null, emptyList())
        assertTrue(a.usedFallback)
        assertTrue(a.text.startsWith(ChatAgent.UNAVAILABLE_TEXT))
        assertTrue(a.text.contains("Dây điện 4.0"))
        assertEquals(listOf<SourceRef>(SourceRef.ProductRef("p2")), a.sources)
    }

    @Test
    fun `fallback with no matching product only says unavailable`() = runTest {
        val a = agent(FakeGateway(Result.failure(IOException())))
            .ask("hôm nay trời đẹp", null, emptyList())
        assertEquals(ChatAgent.UNAVAILABLE_TEXT, a.text)
        assertTrue(a.sources.isEmpty())
    }

    @Test
    fun `exhausted quota skips the model`() = runTest {
        val gw = FakeGateway(Result.success(ModelReply.Text("x")))
        val ag = agent(gw, limit = 1)
        ag.ask("a", null, emptyList())
        val a = ag.ask("b", null, emptyList())
        assertEquals(1, gw.calls)
        assertTrue(a.text.startsWith(ChatAgent.QUOTA_TEXT))
        assertTrue(a.usedFallback)
    }

    private fun fail(f: AssistantFailure) = Result.failure<ModelReply>(ModelException(f))

    @Test
    fun `transient failures are retried with backoff then succeed`() = runTest {
        val gw = FakeGateway(
            fail(AssistantFailure.Timeout),
            fail(AssistantFailure.Timeout),
            Result.success(ModelReply.Text("ok")),
        )
        val a = agent(gw).ask("chào", null, emptyList())
        assertEquals("ok", a.text)
        assertEquals(3, gw.calls)
        assertEquals(2_000L, currentTime)
    }

    @Test
    fun `three transient failures fall back with the failure attached`() = runTest {
        val gw = FakeGateway(fail(AssistantFailure.RateLimited))
        val a = agent(gw).ask("dây điện 2.5", null, emptyList())
        assertEquals(3, gw.calls)
        assertTrue(a.usedFallback)
        assertEquals(AssistantFailure.RateLimited, a.failure)
    }

    @Test
    fun `offline and unauthorized are not retried`() = runTest {
        listOf(AssistantFailure.Offline, AssistantFailure.Unauthorized).forEach { f ->
            val gw = FakeGateway(fail(f))
            agent(gw).ask("x", null, emptyList())
            assertEquals(1, gw.calls)
        }
        assertEquals(0L, currentTime)
    }

    @Test
    fun `exhausted quota never reaches the gateway`() = runTest {
        val gw = FakeGateway(Result.success(ModelReply.Text("x")))
        val a = agent(gw, limit = 0).ask("chào", null, emptyList())
        assertEquals(0, gw.calls)
        assertTrue(a.text.startsWith(ChatAgent.QUOTA_TEXT))
    }

    @Test
    fun `no answer because of infrastructure refunds the quota, a real answer does not`() = runTest {
        val s = store()
        val quota = DailyQuota(FakeQuotaStore(), clock, zone, 5)
        val offlineAgent = ChatAgent(
            FakeGateway(fail(AssistantFailure.Offline)),
            ToolExecutor(s, s, s, s, clock, zone),
            s,
            quota,
            clock,
            zone,
        )
        offlineAgent.ask("x", null, emptyList())
        assertEquals(5, quota.remaining())

        val okAgent = ChatAgent(
            FakeGateway(Result.success(ModelReply.Text("ok"))),
            ToolExecutor(s, s, s, s, clock, zone),
            s,
            quota,
            clock,
            zone,
        )
        okAgent.ask("x", null, emptyList())
        assertEquals(4, quota.remaining())
    }

    @Test
    fun `clearly out-of-scope question refuses without calling gateway or consuming quota`() = runTest {
        val s = store()
        val quota = DailyQuota(FakeQuotaStore(), clock, zone, 5)
        val gw = FakeGateway(Result.success(ModelReply.Text("không nên gọi")))
        val a = ChatAgent(gw, ToolExecutor(s, s, s, s, clock, zone), s, quota, clock, zone)
        val ans = a.ask("Hôm nay thời tiết thế nào?", null, emptyList())
        assertEquals(0, gw.calls)
        assertEquals(5, quota.remaining())
        assertEquals(ChatAgent.OUT_OF_SCOPE_TEXT, ans.text)
    }

    @Test
    fun `ambiguous or injected out-of-scope reply from model refunds quota and strips marker`() = runTest {
        val s = store()
        val quota = DailyQuota(FakeQuotaStore(), clock, zone, 5)
        val gw = FakeGateway(Result.success(ModelReply.Text("${AssistantPrompt.OUT_OF_SCOPE_MARKER} Xin lỗi, mình chỉ hỗ trợ việc của cửa hàng.")))
        val a = ChatAgent(gw, ToolExecutor(s, s, s, s, clock, zone), s, quota, clock, zone)
        val ans = a.ask("Cái này là gì?", byteArrayOf(1, 2), emptyList())
        assertEquals(1, gw.calls)
        assertEquals(5, quota.remaining())
        assertEquals("Xin lỗi, mình chỉ hỗ trợ việc của cửa hàng.", ans.text)
    }

    @Test
    fun `search_products returns product location or Chưa ghi vị trí when blank`() = runTest {
        val s = InMemoryStore().also {
            it.upsert(Fixtures.wire().copy(id = "p_loc", name = "Ổ cắm Sino", location = "Kệ A2"))
            it.upsert(Fixtures.wire().copy(id = "p_noloc", name = "Công tắc đôi", location = ""))
        }
        val executor = ToolExecutor(s, s, s, s, clock, zone)
        val withLoc = executor.execute(ToolCall("search_products", JsonObject(mapOf("query" to JsonPrimitive("Ổ cắm")))))
        assertTrue(withLoc.json.toString().contains("Kệ A2"))
        val withoutLoc = executor.execute(ToolCall("search_products", JsonObject(mapOf("query" to JsonPrimitive("Công tắc")))))
        assertTrue(withoutLoc.json.toString().contains("Chưa ghi vị trí"))
    }

    @Test
    fun `follow-up like tìm mẫu tương tự is in scope and preserves prior history`() = runTest {
        assertFalse(AssistantScope.isClearlyOutOfScope("tìm mẫu tương tự", hasImage = false))
        val gw = FakeGateway(Result.success(ModelReply.Text("Có ổ cắm Sino tương tự.")))
        val prev = listOf(
            ModelMessage(Role.USER, listOf(ModelPart.Text("Đây là món hàng gì?"))),
            ModelMessage(Role.MODEL, listOf(ModelPart.Text("Trong ảnh là ổ cắm Vanlock. Kho không có."))),
        )
        val ans = agent(gw).ask("tìm mẫu tương tự", null, prev)
        assertEquals("Có ổ cắm Sino tương tự.", ans.text)
        assertEquals(3, gw.histories.single().size)
    }

    @Test
    fun `caps suggested product source cards at 5`() = runTest {
        val s = store().apply {
            (1..8).forEach { i ->
                upsert(Fixtures.wire().copy(id = "p_tape_$i", name = "Băng keo số $i", category = "Đồ điện", stockBase = 10L))
            }
        }
        val gw = FakeGateway(
            Result.success(
                ModelReply.Calls(
                    listOf(
                        ToolCall("search_products", JsonObject(mapOf("query" to JsonPrimitive("băng keo"), "limit" to JsonPrimitive(8)))),
                    ),
                ),
            ),
            Result.success(ModelReply.Text("Đây là 5 mẫu băng keo phù hợp.")),
        )
        val ans = ChatAgent(
            gw,
            ToolExecutor(s, s, s, s, clock, zone),
            s,
            DailyQuota(FakeQuotaStore(), clock, zone, 5),
            clock,
            zone,
        ).ask("tìm băng keo", null, emptyList())
        assertEquals(5, ans.sources.filterIsInstance<SourceRef.ProductRef>().size)
    }
}
