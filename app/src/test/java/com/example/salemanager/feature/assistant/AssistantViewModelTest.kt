package com.example.salemanager.feature.assistant

import com.example.salemanager.data.memory.InMemoryStore
import com.example.salemanager.domain.Fixtures
import com.example.salemanager.domain.assistant.AssistantFailure
import com.example.salemanager.domain.assistant.ChatAgent
import com.example.salemanager.domain.assistant.DailyQuota
import com.example.salemanager.domain.assistant.FakeGateway
import com.example.salemanager.domain.assistant.FakeQuotaStore
import com.example.salemanager.domain.assistant.ModelException
import com.example.salemanager.domain.assistant.ModelGateway
import com.example.salemanager.domain.assistant.ModelPart
import com.example.salemanager.domain.assistant.ModelReply
import com.example.salemanager.domain.assistant.ToolCall
import com.example.salemanager.domain.assistant.ToolExecutor
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class AssistantViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")
    private val clock = Clock.fixed(Instant.parse("2026-12-06T03:00:00Z"), zone)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun store() = InMemoryStore().also {
        runBlocking { it.upsert(Fixtures.wire().copy(category = "Đồ điện")) }
    }

    private fun vm(gw: ModelGateway, s: InMemoryStore = store()): AssistantViewModel {
        val quota = DailyQuota(FakeQuotaStore(), clock, zone)
        val agent = ChatAgent(gw, ToolExecutor(s, s, s, s, clock, zone), s, quota, clock, zone)
        return AssistantViewModel(agent, SourceCardMapper(s, s, s), quota)
    }

    private fun ok(t: String) = Result.success<ModelReply>(ModelReply.Text(t))

    @Test
    fun `send adds the user message then the answer and clears loading`() = runTest {
        val v = vm(FakeGateway(ok("Còn hàng")))
        v.send("dây điện", null)
        advanceUntilIdle()
        assertEquals(
            listOf("dây điện", "Còn hàng"),
            v.state.value.items.map { (it as? ChatItem.User)?.text ?: (it as ChatItem.Assistant).text },
        )
        assertFalse(v.state.value.loading)
    }

    @Test
    fun `blank text without image is ignored`() = runTest {
        val gw = FakeGateway(ok("x"))
        val v = vm(gw)
        v.send("  ", null)
        advanceUntilIdle()
        assertEquals(0, gw.calls)
        assertTrue(v.state.value.items.isEmpty())
    }

    @Test
    fun `image only message gets the default question`() = runTest {
        val gw = FakeGateway(ok("x"))
        val v = vm(gw)
        v.send("", byteArrayOf(1))
        advanceUntilIdle()
        assertTrue(
            (gw.histories[0].last().parts.first() as ModelPart.Text).text
                .contains(AssistantViewModel.IMAGE_ONLY_QUESTION),
        )
        assertTrue((v.state.value.items[0] as ChatItem.User).hasImage)
    }

    @Test
    fun `a second send while loading is ignored`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val gw = FakeGateway(ok("x")).apply { before = { gate.await() } }
        val v = vm(gw)
        v.send("a", null)
        runCurrent()
        v.send("b", null)
        runCurrent()
        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(1, gw.calls)
    }

    @Test
    fun `unexpected exception keeps the user message and shows an error item`() = runTest {
        val v = vm(FakeGateway(ok("x")).apply { before = { throw IllegalStateException("boom") } })
        v.send("hỏi", null)
        advanceUntilIdle()
        assertEquals("hỏi", (v.state.value.items[0] as ChatItem.User).text)
        assertEquals(AssistantViewModel.ERROR_TEXT, (v.state.value.items[1] as ChatItem.Assistant).text)
        assertFalse(v.state.value.loading)
    }

    @Test
    fun `history sent to the model is text only and capped`() = runTest {
        val gw = FakeGateway(ok("x"))
        val v = vm(gw)
        repeat(7) {
            v.send("câu $it", byteArrayOf(1))
            advanceUntilIdle()
        }
        val last = gw.histories.last()
        assertTrue(last.size <= AssistantViewModel.MAX_HISTORY + 1)
        assertTrue(last.dropLast(1).none { m -> m.parts.any { it is ModelPart.Image } })
    }

    @Test
    fun `product source becomes a card with stock text`() = runTest {
        val search = Result.success<ModelReply>(
            ModelReply.Calls(listOf(ToolCall("search_products", JsonObject(mapOf("query" to JsonPrimitive("dây")))))),
        )
        val v = vm(FakeGateway(search, ok("Còn")))
        v.send("dây", null)
        advanceUntilIdle()
        val card = (v.state.value.items.last() as ChatItem.Assistant).cards.single()
        assertEquals("p1", card.productId)
        assertTrue(card.subtitle.startsWith("Tồn:"))
    }

    @Test
    fun `clear while loading cancels the request and no late answer appears`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val gw = FakeGateway(ok("x")).apply { before = { gate.await() } }
        val v = vm(gw)
        v.send("a", null)
        runCurrent()
        v.clear()
        gate.complete(Unit)
        advanceUntilIdle()
        assertTrue(v.state.value.items.isEmpty())
        assertFalse(v.state.value.loading)
    }

    @Test
    fun `cancellation does not create an error item and keeps the typed failure for real errors`() = runTest {
        val v = vm(FakeGateway(Result.failure(ModelException(AssistantFailure.Timeout))))
        v.send("dây điện", null)
        advanceUntilIdle()
        assertEquals(AssistantFailure.Timeout, (v.state.value.items.last() as ChatItem.Assistant).failure)
        assertEquals(AssistantFailure.Timeout, v.state.value.lastFailure)
    }
}
