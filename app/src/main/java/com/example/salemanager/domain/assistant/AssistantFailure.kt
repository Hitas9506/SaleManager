package com.example.salemanager.domain.assistant

sealed interface AssistantFailure {
    data object Offline : AssistantFailure
    data object Timeout : AssistantFailure
    data object RateLimited : AssistantFailure
    data class Server(val code: Int? = null) : AssistantFailure
    data object Unauthorized : AssistantFailure
    data object InvalidResponse : AssistantFailure
    data class Unknown(val message: String?) : AssistantFailure
}

val AssistantFailure.isTransient: Boolean
    get() = this is AssistantFailure.Timeout ||
        this is AssistantFailure.RateLimited ||
        this is AssistantFailure.Server

class ModelException(
    val failure: AssistantFailure,
    cause: Throwable? = null,
) : Exception(cause)

object RetryPolicy {
    const val MAX_RETRIES = 2
    val BACKOFF_MS = listOf(500L, 1500L)
}
