package com.example.salemanager.core

import android.content.Context
import com.example.salemanager.domain.model.StoreEvent
import com.example.salemanager.domain.repo.StoreEventRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StoreEventMonitor @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val storeSession: StoreSession,
    private val eventRepo: StoreEventRepository,
    private val deviceIdProvider: DeviceIdProvider,
) {
    private val prefs = appContext.getSharedPreferences("store_event_monitor_prefs", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var started = false

    @OptIn(ExperimentalCoroutinesApi::class)
    fun start() {
        if (started) return
        started = true
        StoreNotificationHelper.ensureChannel(appContext)

        scope.launch {
            storeSession.currentUser
                .distinctUntilChangedBy { it?.storeId }
                .flatMapLatest { user ->
                    if (user == null || user.storeId.isBlank()) {
                        StoreSyncService.stop(appContext)
                        emptyFlow()
                    } else {
                        val key = "last_seen_${user.storeId}"
                        if (!prefs.contains(key)) {
                            prefs.edit().putLong(key, System.currentTimeMillis()).apply()
                        }
                        eventRepo.observeRecent(20).catch { emit(emptyList()) }
                    }
                }
                .collect { events ->
                    val storeId = storeSession.currentUser.value?.storeId ?: return@collect
                    val key = "last_seen_$storeId"
                    val lastSeen = prefs.getLong(key, System.currentTimeMillis())
                    val newEvents = filterNewRemoteEvents(
                        events = events,
                        myDeviceId = deviceIdProvider.deviceId,
                        lastSeenAt = lastSeen,
                    )
                    if (newEvents.isNotEmpty()) {
                        val maxTs = newEvents.maxOf { it.createdAt }
                        prefs.edit().putLong(key, maxTs).apply()
                        for (ev in newEvents) {
                            StoreNotificationHelper.showEventNotification(appContext, ev)
                            AppNotificationBus.post("${ev.title} · ${ev.body}")
                        }
                    }
                }
        }
    }

    companion object {
        fun filterNewRemoteEvents(
            events: List<StoreEvent>,
            myDeviceId: String,
            lastSeenAt: Long,
        ): List<StoreEvent> =
            events
                .filter { it.deviceId != myDeviceId && it.createdAt > lastSeenAt }
                .sortedBy { it.createdAt }
    }
}
