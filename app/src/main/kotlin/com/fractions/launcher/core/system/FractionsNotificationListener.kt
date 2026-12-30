package com.fractions.launcher.core.system

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class FractionsNotificationListener : NotificationListenerService() {
    @Inject lateinit var hub: NotificationHub

    override fun onListenerConnected() {
        val current = runCatching { activeNotifications?.toList() }.getOrNull().orEmpty()
        hub.onConnected(this, current)
    }

    override fun onListenerDisconnected() = hub.onDisconnected()

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn?.let(hub::onPosted)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn?.let { hub.onRemoved(it.key) }
    }
}
