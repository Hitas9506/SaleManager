package com.example.salemanager.data.ai

import com.example.salemanager.domain.assistant.AssistantPrompt
import com.example.salemanager.domain.assistant.AssistantTools
import com.example.salemanager.domain.assistant.ModelMessage
import com.example.salemanager.domain.assistant.ModelPart
import com.example.salemanager.domain.assistant.ModelReply
import com.example.salemanager.domain.assistant.Role
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Ignore
import org.junit.Test

@Ignore("Requires network, Firebase AI Logic enabled, and App Check")
class FirebaseAiModelGatewayTest {
    @Test
    fun geminiAnswersPlainGreeting() = runBlocking {
        val r = FirebaseAiModelGateway().generate(
            AssistantPrompt.SYSTEM,
            listOf(ModelMessage(Role.USER, listOf(ModelPart.Text("Xin chào")))),
            emptyList(),
        )
        assertTrue((r.getOrThrow() as ModelReply.Text).text.isNotBlank())
    }

    @Test
    fun geminiRequestsSearchForStock() = runBlocking {
        val r = FirebaseAiModelGateway().generate(
            AssistantPrompt.SYSTEM,
            listOf(ModelMessage(Role.USER, listOf(ModelPart.Text("Dây điện 2.5 còn bao nhiêu?")))),
            AssistantTools.specs,
        )
        assertEquals("search_products", (r.getOrThrow() as ModelReply.Calls).calls.first().name)
    }
}
