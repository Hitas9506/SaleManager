package com.example.salemanager.core

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

object AppNotificationBus {
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 24)
    val messages = _messages.asSharedFlow()

    fun post(message: String) {
        if (message.isNotBlank()) {
            _messages.tryEmit(message)
        }
    }
}
