package com.fractions.launcher.core.system

import android.service.notification.StatusBarNotification
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Passes notifications from the listener service to the features. Contents are never logged. */
@Singleton
class NotificationHub @Inject constructor() {
    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    /** Everything that is in the shade now, by notification key. */
    private val _active = MutableStateFlow<Map<String, StatusBarNotification>>(emptyMap())
    val active: StateFlow<Map<String, StatusBarNotification>> = _active.asStateFlow()

    /** New and updated notifications, including those already present when we connect. */
    private val _posted = MutableSharedFlow<StatusBarNotification>(extraBufferCapacity = 256, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val posted: SharedFlow<StatusBarNotification> = _posted.asSharedFlow()

    @Volatile private var service: FractionsNotificationListener? = null

    internal fun onConnected(listener: FractionsNotificationListener, current: List<StatusBarNotification>) {
        service = listener
        _active.value = current.associateBy { it.key }
        _connected.value = true
        current.sortedBy { it.postTime }.forEach { _posted.tryEmit(it) }
    }

    internal fun onDisconnected() {
        service = null
        _connected.value = false
        _active.value = emptyMap()
    }

    internal fun onPosted(notification: StatusBarNotification) {
        _active.update { it + (notification.key to notification) }
        _posted.tryEmit(notification)
    }

    internal fun onRemoved(key: String) = _active.update { it - key }

    fun cancel(key: String) {
        runCatching { service?.cancelNotification(key) }
    }

    fun cancelAll(packageName: String) {
        _active.value.values.filter { it.packageName == packageName && it.isClearable }.forEach { cancel(it.key) }
    }
}
