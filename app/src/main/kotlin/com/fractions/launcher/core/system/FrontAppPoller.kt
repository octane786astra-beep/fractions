package com.fractions.launcher.core.system

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Finds the app in front from Android's usage events. Slower than the accessibility service, but usage access is enough. */
@Singleton
class FrontAppPoller @Inject constructor(@param:ApplicationContext private val context: Context) {
    private val stats = context.getSystemService(UsageStatsManager::class.java)
    private val power = context.getSystemService(PowerManager::class.java)

    private val _front = MutableStateFlow<String?>(null)
    /** Null while [run] is not active, or before the first app was seen. */
    val front: StateFlow<String?> = _front.asStateFlow()

    @Volatile var isRunning = false
        private set

    private val ownScreen = MutableStateFlow(false)

    /** When the last look ended, or 0 before the first one. */
    @Volatile private var lastLook = 0L

    /**
     * Polls until it is cancelled, and rests while the screen is off or one of our own screens is in front. [quietFor] says for how
     * many milliseconds nobody needs to know the front app.
     */
    suspend fun run(quietFor: suspend () -> Long) {
        isRunning = true
        try {
            combine(screenOn(), ownScreen) { on, own -> on && !own }.distinctUntilChanged().collectLatest { needed ->
                while (needed) {
                    look()
                    delay(quietFor().coerceIn(INTERVAL_MILLIS, LONGEST_MILLIS))
                }
            }
        } finally {
            isRunning = false
            lastLook = 0
            _front.value = null
        }
    }

    /** Our own screens know at once that they are in front. Without this, the previous app would stay listed until the next look. */
    fun onOwnScreen(resumed: Boolean) {
        ownScreen.value = resumed
        if (resumed && isRunning) _front.value = context.packageName
    }

    suspend fun look() {
        val now = System.currentTimeMillis()
        val from = if (lastLook in 1..now) lastLook - OVERLAP_MILLIS else now - FIRST_LOOK_BACK_MILLIS
        lastResumed(from, now)?.let { _front.value = it }
        lastLook = now
    }

    /** Returns at once while the screen is on. */
    suspend fun awaitScreenOn() {
        if (!power.isInteractive) screenOn().first { it }
    }

    private suspend fun lastResumed(from: Long, to: Long): String? = withContext(Dispatchers.IO) {
        val events = runCatching { stats.queryEvents(from, to) }.getOrNull() ?: return@withContext null
        val event = UsageEvents.Event()
        var last: String? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == RESUMED) last = event.packageName
        }
        last
    }

    private fun screenOn(): Flow<Boolean> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(intent.action == Intent.ACTION_SCREEN_ON)
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        trySend(power.isInteractive)
        awaitClose { context.unregisterReceiver(receiver) }
    }.distinctUntilChanged()

    private companion object {
        /** UsageEvents.Event.ACTIVITY_RESUMED, a name that needs API 29. The value is the same before that. */
        const val RESUMED = 1
        const val INTERVAL_MILLIS = 3_000L
        /** An app with a goal can be installed again meanwhile. */
        const val LONGEST_MILLIS = 5 * 60_000L
        /** Events can be written slightly late, so each look starts a little before the previous one ended. */
        const val OVERLAP_MILLIS = 1_000L
        const val FIRST_LOOK_BACK_MILLIS = 2 * 60 * 60_000L
    }
}
