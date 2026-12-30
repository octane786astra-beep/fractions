package com.fractions.launcher.core.system

import android.app.Notification
import android.content.Context
import android.os.UserHandle
import android.os.UserManager
import com.fractions.launcher.core.data.settings.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/** Which apps have a notification worth a dot. Muted apps are included, because muting belongs to the tile. */
@Singleton
class NotificationDots @Inject constructor(
    @ApplicationContext context: Context,
    hub: NotificationHub,
    settings: SettingsRepository,
) {
    /** Asking Android for them costs a call to another process each time. */
    private val serials = ConcurrentHashMap<UserHandle, Long>()
    private val users = context.getSystemService(UserManager::class.java)

    /** Package name and serial number of the user profile. */
    val apps: Flow<Set<Pair<String, Long>>> = combine(
        hub.active,
        settings.settings.map { it.hidePermanentNotifications }.distinctUntilChanged(),
    ) { active, hidePermanent ->
        active.values
            .filter { it.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0 && !(hidePermanent && it.isOngoing) }
            .mapTo(HashSet<Pair<String, Long>>()) { it.packageName to serials.getOrPut(it.user) { users.getSerialNumberForUser(it.user) } }
    }.distinctUntilChanged().flowOn(Dispatchers.Default)
}
