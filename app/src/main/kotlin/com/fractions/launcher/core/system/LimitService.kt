package com.fractions.launcher.core.system

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Keeps [FrontAppPoller] running while goals exist and the accessibility service is off.
 * It stops itself, because Android crashes an app whose foreground service is stopped from outside too early.
 */
@AndroidEntryPoint
class LimitService : Service() {
    @Inject lateinit var poller: FrontAppPoller
    @Inject lateinit var watcher: LimitWatcher
    @Inject lateinit var notifier: LimitNotifier

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var work: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!enterForeground()) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (work == null) {
            work = scope.launch {
                val polling = launch { poller.run(watcher::quietFor) }
                watcher.needsPolling.first { needed -> !needed }
                polling.cancel()
                stopSelf()
            }
        }
        return START_STICKY
    }

    private fun enterForeground(): Boolean = try {
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, LimitNotifier.WATCHING_ID, notifier.watching(), type)
        true
    } catch (e: IllegalStateException) {
        false
    } catch (e: SecurityException) {
        false
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        /** Android refuses this while we are in the background. The next visit to the launcher then tries again. */
        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, LimitService::class.java))
            } catch (e: IllegalStateException) {
                return
            } catch (e: SecurityException) {
                return
            }
        }
    }
}

/** After a restart or an update, goals are watched again without a visit to the launcher. */
@AndroidEntryPoint
class LimitBootReceiver : BroadcastReceiver() {
    @Inject lateinit var watcher: LimitWatcher

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pending = goAsync()
        watcher.onBoot { pending.finish() }
    }
}

/** "Remind me in 10 minutes" on the notification. */
@AndroidEntryPoint
class LimitSnoozeReceiver : BroadcastReceiver() {
    @Inject lateinit var watcher: LimitWatcher

    override fun onReceive(context: Context, intent: Intent) {
        val packageName = intent.getStringExtra(EXTRA_PACKAGE) ?: return
        val pending = goAsync()
        watcher.act(packageName, LimitAction.SNOOZE) { pending.finish() }
    }

    companion object {
        const val EXTRA_PACKAGE = "package"
    }
}
