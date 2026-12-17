package com.example.salemanager.core

import com.example.salemanager.domain.model.StoreEvent
import com.example.salemanager.domain.model.StoreEventType
import org.junit.Assert.assertEquals
import org.junit.Test

class StoreEventMonitorTest {

    @Test
    fun `filterNewRemoteEvents keeps only newer events from other devices sorted ascending`() {
        val myDevice = "device-A"
        val events = listOf(
            StoreEvent(id = "e1", type = StoreEventType.SALE, deviceId = myDevice, createdAt = 300L),
            StoreEvent(id = "e2", type = StoreEventType.SALE, deviceId = "device-B", createdAt = 100L),
            StoreEvent(id = "e3", type = StoreEventType.CREDIT_SALE, deviceId = "device-B", createdAt = 350L),
            StoreEvent(id = "e4", type = StoreEventType.PURCHASE, deviceId = "device-C", createdAt = 250L),
        )

        val filtered = StoreEventMonitor.filterNewRemoteEvents(
            events = events,
            myDeviceId = myDevice,
            lastSeenAt = 200L,
        )

        assertEquals(listOf("e4", "e3"), filtered.map { it.id })
    }
}
