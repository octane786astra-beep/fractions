package com.fractions.launcher.core.system

import android.app.ActivityOptions
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Uses the buttons of a chat notification. */
@Singleton
class ChatActions @Inject constructor(@param:ApplicationContext private val context: Context) {

    /** Sends [text] the way the reply field in the notification shade does. False when the chat app no longer accepts it. */
    fun reply(notification: Notification, text: String): Boolean {
        val action = replyAction(notification) ?: return false
        val inputs = action.remoteInputs ?: return false
        val results = Bundle()
        inputs.filter { it.allowFreeFormInput }.forEach { results.putCharSequence(it.resultKey, text) }
        val intent = Intent().addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
        RemoteInput.addResultsToIntent(inputs, intent, results)
        RemoteInput.setResultsSource(intent, RemoteInput.SOURCE_FREE_FORM_INPUT)
        return send(action.actionIntent, intent)
    }

    /** Opens the chat in its own app, as a tap on the notification would. */
    fun open(notification: Notification): Boolean = send(notification.contentIntent, null)

    private fun send(target: PendingIntent?, fillIn: Intent?): Boolean = try {
        target?.send(context, 0, fillIn, null, null, null, activityOptions())
        target != null
    } catch (e: PendingIntent.CanceledException) {
        false
    }

    /** From Android 14 the sender has to state that its own right to open activities may be used. */
    private fun activityOptions(): Bundle? {
        if (Build.VERSION.SDK_INT < 34) return null
        val mode = if (Build.VERSION.SDK_INT >= 36) {
            ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE
        } else {
            @Suppress("DEPRECATION")
            ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
        }
        return ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(mode).toBundle()
    }

    companion object {
        /** The action with a text field, or null. Some apps offer it only to watches. */
        fun replyAction(notification: Notification): NotificationCompat.Action? {
            val shown = (0 until NotificationCompat.getActionCount(notification)).mapNotNull { NotificationCompat.getAction(notification, it) }
            val replies = (shown + NotificationCompat.WearableExtender(notification).actions).filter { action ->
                action.actionIntent != null && action.remoteInputs.orEmpty().any { it.allowFreeFormInput }
            }
            return replies.firstOrNull { it.semanticAction == NotificationCompat.Action.SEMANTIC_ACTION_REPLY } ?: replies.firstOrNull()
        }
    }
}
