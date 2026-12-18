package com.example.salemanager.data.ai

import com.example.salemanager.domain.assistant.AssistantFailure
import com.example.salemanager.domain.assistant.ModelException
import org.junit.Assert.assertEquals
import org.junit.Test

class AssistantConfigTest {
    @Test
    fun `assistant uses official free-tier Gemini models`() {
        assertEquals("gemini-3.5-flash-lite", AssistantConfig.MODEL)
        assertEquals(listOf("gemini-3.8-flash", "gemini-4-hydrogen"), AssistantConfig.FALLBACK_MODELS)
    }

    @Test
    fun `FailureMapper preserves Unauthorized`() {
        val mapped = FailureMapper.map(ModelException(AssistantFailure.Unauthorized))
        assertEquals(AssistantFailure.Unauthorized, mapped)
    }
}
