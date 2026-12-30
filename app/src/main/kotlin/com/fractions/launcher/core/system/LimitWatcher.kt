package com.fractions.launcher.core.system

import android.app.Activity
import android.app.Application
import android.content.Context
import android.media.AudioManager
import android.os.Bundle
import android.os.SystemClock
import com.fractions.launcher.R
import com.fractions.launcher.core.data.AppScope
import com.fractions.launcher.core.data.AppStartable
import com.fractions.launcher.core.data.apps.AppCatalog
import com.fractions.launcher.core.data.db.UsageLimitEntity
import com.fractions.launcher.core.data.settings.SettingsRepository
import com.fractions.launcher.core.data.usage.LimitState
import com.fractions.launcher.core.data.usage.UsageMath
import com.fractions.launcher.core.data.usage.UsageRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Follows the app in front and speaks up when it comes close to its daily goal or reaches it. */
@Singleton
class LimitWatcher @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val hub: AccessibilityHub,
    private val poller: FrontAppPoller,
    private val usage: UsageRepository,
    private val settings: SettingsRepository,
    private val permissions: Permissions,
    private val catalog: AppCatalog,
    private val overlay: LimitOverlay,
    private val notifier: LimitNotifier,
    private val system: SystemActions,
    @param:AppScope private val scope: CoroutineScope,
) : AppStartable {
    private data class Seen(val ownScreen: Boolean, val packageName: String?)
    private data class Watched(val limit: UsageLimitEntity, val reminders: Boolean)

    private val audio = context.getSystemService(AudioManager::class.java)

    /** True while an activity of ours is in front. */
    private val ownScreen = MutableStateFlow(false)

    /** The app that the sheet or the notification is about. */
    @Volatile private var alerted: String? = null

    /**
     * True when installed apps have goals, we may speak up, and the accessibility service does not report the front app. The goal of an
     * uninstalled app is kept, in case the app comes back.
     */
    val needsPolling: Flow<Boolean> = combine(
        hub.connected, permissions.granted, usage.limits, catalog.apps.filterNotNull(),
    ) { connected, granted, limits, apps ->
        !connected && apps.any { it.packageName in limits } && AppPermission.USAGE_ACCESS in granted &&
            (AppPermission.OVERLAY in granted || AppPermission.POST_NOTIFICATIONS in granted)
    }.distinctUntilChanged()

    private val front: Flow<String?> = combine(ownScreen, hub.connected, hub.foreground, poller.front) { own, connected, reported, polled ->
        Seen(own, if (connected) reported else polled)
    }.runningFold(null as String?) { last, seen ->
        when {
            seen.ownScreen -> null
            // No activity of ours is open, so this is our own sheet over the app that was in front.
            seen.packageName == context.packageName -> last
            else -> seen.packageName
        }
    }.distinctUntilChanged()

    private val watched: Flow<Watched?> = combine(
        front, usage.limits, settings.settings.map { it.usageReminders }.distinctUntilChanged(),
    ) { packageName, limits, reminders ->
        packageName?.let { limits[it] }?.let { Watched(it, reminders) }
    }.distinctUntilChanged()

    override fun start() {
        (context as? Application)?.registerActivityLifecycleCallbacks(OwnScreens())
        scope.launch {
            // Every change of a goal arrives here again, for example a snooze. An alert about the same app then stays up.
            watched.collectLatest { now ->
                if (alerted != now?.limit?.packageName) dismiss()
                if (now != null) follow(now)
            }
        }
        scope.launch {
            combine(needsPolling, ownScreen) { needed, own -> needed to own }.collectLatest { (needed, _) ->
                // The accessibility service needs a moment to connect after our process starts.
                if (needed) {
                    delay(CONNECT_MILLIS)
                    if (!poller.isRunning) LimitService.start(context)
                }
            }
        }
    }

    /** [done] is called when nothing more will be started. */
    fun onBoot(done: () -> Unit) {
        scope.launch {
            try {
                // With accessibility switched on, [start] waits for it first.
                if (AppPermission.ACCESSIBILITY !in permissions.granted.value && needsPolling.first()) LimitService.start(context)
            } finally {
                done()
            }
        }
    }

    fun act(packageName: String, action: LimitAction, done: () -> Unit = {}) {
        scope.launch {
            try {
                dismiss()
                when (action) {
                    LimitAction.GO_HOME -> system.goHome()
                    LimitAction.SNOOZE -> usage.snooze(packageName, System.currentTimeMillis() + SNOOZE_MILLIS)
                    LimitAction.CONTINUE -> Unit
                    LimitAction.STOP_REMINDERS -> {
                        settings.update { it.copy(usageReminders = false) }
                        withContext(Dispatchers.Main) { system.toast(R.string.usage_reminders_off) }
                    }
                }
            } finally {
                done()
            }
        }
    }

    /** The goals and the time until which none of them can be close. Reading the usage of a whole day is too much for every look. */
    private data class Quiet(
        val limits: Map<String, UsageLimitEntity>, val installed: Set<String>, val reminders: Boolean, val readAt: Long, val until: Long,
    )

    @Volatile private var quiet: Quiet? = null

    /**
     * For how long no goal can need us, whatever app is in front: usage never grows faster than the clock. 0 while an alert is up, which
     * has to disappear quickly, and while a goal is close or reached.
     */
    suspend fun quietFor(): Long {
        if (alerted != null) return 0
        val limits = usage.limits.first()
        val reminders = settings.current().usageReminders
        // A goal stays when its app is removed, and counts again when that comes back.
        val installed = catalog.apps.filterNotNull().first().mapTo(HashSet()) { it.packageName }
        val now = System.currentTimeMillis()
        val last = quiet?.takeIf { it.limits == limits && it.installed == installed && it.reminders == reminders && it.readAt <= now }
        if (last != null && (now < last.until || now - last.readAt < QUIET_READ_MILLIS)) return (last.until - now).coerceAtLeast(0)
        val used = usage.readToday()
        val wait = limits.values.filter { it.packageName in installed }.minOfOrNull {
            when (val state = stateOf(it, used[it.packageName] ?: 0, reminders)) {
                is LimitState.None -> state.recheckInMillis
                is LimitState.Warning, LimitState.Reached -> 0
            }
        } ?: MAX_WAIT_MILLIS
        // At midnight the goals start again, and a snooze ends with its own time.
        quiet = Quiet(limits, installed, reminders, now, now + wait)
        return wait
    }

    private fun stateOf(limit: UsageLimitEntity, usedMillis: Long, reminders: Boolean) = UsageMath.limitState(
        usedMillis = usedMillis,
        limitMinutes = limit.minutes,
        snoozedUntil = limit.snoozedUntil,
        now = System.currentTimeMillis(),
        reminders = reminders,
        warnedToday = limit.warnedEpochDay == LocalDate.now().toEpochDay(),
    )

    /** While looks are rare, the user may have left the app since the last one. */
    private suspend fun isStillInFront(packageName: String): Boolean {
        if (hub.connected.value || !poller.isRunning) return true
        poller.look()
        return poller.front.value == packageName
    }

    /** Waiting stands still while the phone sleeps, so a long wait compares clocks, and rests while the screen is off. A new day ends it. */
    private suspend fun waitWhileOn(millis: Long) {
        val day = LocalDate.now()
        val until = SystemClock.elapsedRealtime() + millis
        do {
            delay((until - SystemClock.elapsedRealtime()).coerceIn(MIN_WAIT_MILLIS, MAX_WAIT_MILLIS))
            poller.awaitScreenOn()
        } while (SystemClock.elapsedRealtime() < until && LocalDate.now() == day)
    }

    private suspend fun follow(watched: Watched) {
        val limit = watched.limit
        var isReached = false
        while (usage.hasAccess()) {
            poller.awaitScreenOn()
            if (isInCall()) {
                delay(CALL_RECHECK_MILLIS)
                continue
            }
            val state = stateOf(limit, usage.readToday()[limit.packageName] ?: 0, watched.reminders)
            if (state !is LimitState.None && !isReached && !isStillInFront(limit.packageName)) {
                // Another look has just told [front], which ends this.
                delay(MAX_WAIT_MILLIS)
                continue
            }
            when (state) {
                is LimitState.None -> {
                    // A new day has begun under the sheet.
                    if (isReached) dismiss()
                    isReached = false
                    waitWhileOn(state.recheckInMillis)
                }
                is LimitState.Warning -> {
                    alert(limit.packageName, state.minutesLeft)
                    usage.markWarned(limit.packageName)
                    return
                }
                LimitState.Reached -> {
                    // Showing the sheet again would replay its animation.
                    if (!isReached) alert(limit.packageName, null)
                    isReached = true
                    // Only a new day can change this now.
                    waitWhileOn(DAY_MILLIS)
                }
            }
        }
    }

    private suspend fun alert(packageName: String, minutesLeft: Int?) {
        val label = catalog.apps.filterNotNull().first().firstOrNull { it.packageName == packageName }?.label ?: packageName
        val alert = LimitAlert(packageName, label, minutesLeft)
        alerted = packageName
        val shown = withContext(Dispatchers.Main) { overlay.show(alert) { action -> act(packageName, action) } }
        if (!shown) notifier.show(alert)
    }

    private suspend fun dismiss() {
        alerted = null
        withContext(Dispatchers.Main) { overlay.hide() }
        notifier.cancel()
    }

    /** Also true for calls in chat apps. */
    private fun isInCall(): Boolean = when (audio.mode) {
        AudioManager.MODE_RINGTONE, AudioManager.MODE_IN_CALL, AudioManager.MODE_IN_COMMUNICATION -> true
        else -> false
    }

    private inner class OwnScreens : Application.ActivityLifecycleCallbacks {
        override fun onActivityResumed(activity: Activity) {
            poller.onOwnScreen(true)
            ownScreen.value = true
        }

        override fun onActivityPaused(activity: Activity) {
            poller.onOwnScreen(false)
            ownScreen.value = false
        }

        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
        override fun onActivityStarted(activity: Activity) = Unit
        override fun onActivityStopped(activity: Activity) = Unit
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        override fun onActivityDestroyed(activity: Activity) = Unit
    }

    private companion object {
        const val SNOOZE_MILLIS = 10 * 60_000L
        const val CONNECT_MILLIS = 3_000L
        const val CALL_RECHECK_MILLIS = 15_000L
        const val MIN_WAIT_MILLIS = 1_000L
        const val MAX_WAIT_MILLIS = 60_000L
        const val DAY_MILLIS = 24 * 60 * 60_000L
        /** The least time between two reads of the whole day for [quietFor]. */
        const val QUIET_READ_MILLIS = 5 * 60_000L
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class LimitModule {
    @Binds @IntoSet abstract fun watcher(impl: LimitWatcher): AppStartable
}
