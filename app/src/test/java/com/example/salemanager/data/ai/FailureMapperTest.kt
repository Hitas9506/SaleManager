package com.example.salemanager.data.ai

import com.example.salemanager.domain.assistant.AssistantFailure
import com.example.salemanager.domain.assistant.ModelException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class FailureMapperTest {
    @Test
    fun `maps java network and timeout exceptions and defaults to unknown`() {
        assertEquals(AssistantFailure.Offline, FailureMapper.map(UnknownHostException()))
        assertEquals(AssistantFailure.Offline, FailureMapper.map(ConnectException("refused")))
        assertEquals(AssistantFailure.Timeout, FailureMapper.map(SocketTimeoutException("timed out")))
        assertEquals(AssistantFailure.RateLimited, FailureMapper.map(ModelException(AssistantFailure.RateLimited)))
        assertTrue(FailureMapper.map(IllegalStateException("boom")) is AssistantFailure.Unknown)
    }

    @Test
    fun `maps timeout cancellation and wrapped cause`() {
        val wrapped = IllegalStateException("wrapper", UnknownHostException("no dns"))
        assertEquals(AssistantFailure.Offline, FailureMapper.map(wrapped))

        val timeoutEx = runBlocking {
            runCatching {
                withTimeout(1L) { delay(1_000L) }
            }.exceptionOrNull()!!
        }
        assertEquals(AssistantFailure.Timeout, FailureMapper.map(timeoutEx))
    }
}
