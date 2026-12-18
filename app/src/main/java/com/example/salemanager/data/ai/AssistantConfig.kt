package com.example.salemanager.data.ai

object AssistantConfig {
    const val MODEL = "gemini-3.5-flash-lite"
    const val FALLBACK_MODEL = "gemini-3.8-flash"
    val FALLBACK_MODELS = listOf(FALLBACK_MODEL, "gemini-4-hydrogen")
    const val REQUEST_TIMEOUT_MS = 25_000L
}
