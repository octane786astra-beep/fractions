package com.fractions.launcher.core.system

import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.fractions.launcher.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Notifications about usage goals: the stand-in for the limit sheet, and the quiet one of [LimitService]. */
@Singleton
class LimitNotifier @Inject constructor(@param:ApplicationContext private val context: Context) {
    private val manager = NotificationManagerCompat.from(context)

    @SuppressLint("MissingPermission")
    fun show(alert: LimitAlert) {
        if (!manager.areNotificationsEnabled()) return
        createChannels()
        val left = alert.minutesLeft
        val text = if (left == null) {
            context.getString(R.string.usage_notification_reached, alert.label)
        } else {
            context.getString(R.string.usage_warning_text, left, alert.label)
        }
        val home = goHome()
        val builder = NotificationCompat.Builder(context, ALERTS)
            .setSmallIcon(R.drawable.ic_stat_fractions)
            .setContentTitle(context.getString(R.string.usage_notification_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(home)
            .setAutoCancel(true)
        if (left == null) builder.addAction(0, context.getString(R.string.usage_snooze), snooze(alert.packageName))
        builder.addAction(0, context.getString(R.string.usage_return_home), home)
        manager.notify(ALERT_ID, builder.build())
    }

    fun cancel() = manager.cancel(ALERT_ID)

    /** Android requires a notification while a foreground service runs. */
    fun watching(): Notification {
        createChannels()
        return NotificationCompat.Builder(context, WATCHING)
            .setSmallIcon(R.drawable.ic_stat_fractions)
            .setContentTitle(context.getString(R.string.usage_watching_title))
            .setContentText(context.getString(R.string.usage_watching_text))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setSilent(true)
            .setOngoing(true)
            .setShowWhen(false)
            .build()
    }

    private fun createChannels() = manager.createNotificationChannelsCompat(
        listOf(
            NotificationChannelCompat.Builder(ALERTS, NotificationManagerCompat.IMPORTANCE_HIGH)
                .setName(context.getString(R.string.usage_channel_alerts)).build(),
            NotificationChannelCompat.Builder(WATCHING, NotificationManagerCompat.IMPORTANCE_LOW)
                .setName(context.getString(R.string.usage_channel_watching)).setShowBadge(false).build(),
        ),
    )

    /** An activity intent, because Android 12 and later block activities that a notification starts through a receiver. */
    private fun goHome(): PendingIntent {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(context, 0, intent, FLAGS)
    }

    private fun snooze(packageName: String): PendingIntent {
        val intent = Intent(context, LimitSnoozeReceiver::class.java).putExtra(LimitSnoozeReceiver.EXTRA_PACKAGE, packageName)
        return PendingIntent.getBroadcast(context, 0, intent, FLAGS)
    }

    companion object {
        const val WATCHING_ID = 41
        private const val ALERT_ID = 42
        private const val ALERTS = "usage_goals"
        private const val WATCHING = "usage_watching"
        private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    }
}
