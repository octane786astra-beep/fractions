package com.fractions.launcher.core.system

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationCompat.MessagingStyle
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.graphics.drawable.IconCompat
import com.fractions.launcher.MainActivity
import com.fractions.launcher.R
import com.fractions.launcher.core.data.conversations.ChatApps
import com.fractions.launcher.core.data.conversations.IncomingMessage
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** What Fractions' notification says about one thread. */
class ChatAlert(
    val threadId: String,
    /** The name that the conversation has in Fractions. */
    val title: String,
    val isGroup: Boolean,
    val packageName: String,
    /** File name for [ChatPictures]. */
    val picture: String?,
    /** Oldest first. */
    val messages: List<IncomingMessage>,
    val canReply: Boolean,
)

/** Fractions' own notifications of new messages, which take the place of those of the chat apps. Contents are never logged. */
@Singleton
class ChatNotifier @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val pictures: ChatPictures,
) {
    private val manager = NotificationManagerCompat.from(context)

    /** Reads the picture from disk, so not for the main thread. Only an alert that [isNew] makes a sound. */
    @SuppressLint("MissingPermission")
    fun show(chat: ChatAlert, isNew: Boolean, replyFailed: Boolean = false) {
        val newest = chat.messages.lastOrNull() ?: return
        if (!manager.areNotificationsEnabled()) return
        createChannel()
        val picture = chat.picture?.let(::round)
        val builder = NotificationCompat.Builder(context, MESSAGES)
            .setSmallIcon(R.drawable.ic_stat_fractions)
            .setStyle(styleOf(chat, picture))
            .setSubText(if (replyFailed) context.getString(R.string.conversations_notification_not_sent) else appName(chat.packageName))
            .setWhen(newest.time)
            .setShowWhen(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setOnlyAlertOnce(!isNew)
            .setContentIntent(open(chat.threadId))
            .setAutoCancel(true)
        if (chat.isGroup && picture != null) builder.setLargeIcon(picture)
        if (chat.canReply) builder.addAction(replyAction(chat.threadId))
        manager.notify(chat.threadId, ID, builder.build())
    }

    /** The messages in the notification of a thread. Asks Android, because the notification outlives our process. */
    fun shown(threadId: String): List<IncomingMessage> {
        val active = manager.activeNotifications.firstOrNull { it.tag == threadId && it.id == ID } ?: return emptyList()
        val style = MessagingStyle.extractMessagingStyleFromNotification(active.notification) ?: return emptyList()
        return style.messages.mapNotNull { message ->
            val text = message.text?.toString() ?: return@mapNotNull null
            // Only the user has no name here, see styleOf.
            val sender = message.person?.name?.toString()
            IncomingMessage(sender, text, message.timestamp, fromMe = sender == null)
        }
    }

    fun cancel(threadId: String) = manager.cancel(threadId, ID)

    private fun styleOf(chat: ChatAlert, picture: Bitmap?): MessagingStyle {
        val style = MessagingStyle(Person.Builder().setName(context.getString(R.string.conversations_you)).build())
            .setGroupConversation(chat.isGroup)
        if (chat.isGroup) style.setConversationTitle(chat.title)
        // In a chat with one person, that person has the name and the photo of the conversation.
        val single = Person.Builder().setName(chat.title).setIcon(picture?.let(IconCompat::createWithBitmap)).build()
        chat.messages.forEach { message ->
            val sender = message.sender
            val person = when {
                message.fromMe -> null
                chat.isGroup && !sender.isNullOrBlank() -> Person.Builder().setName(sender).build()
                else -> single
            }
            style.addMessage(message.text, message.time, person)
        }
        return style
    }

    private fun createChannel() = manager.createNotificationChannel(
        NotificationChannelCompat.Builder(MESSAGES, NotificationManagerCompat.IMPORTANCE_HIGH)
            .setName(context.getString(R.string.conversations_channel)).build(),
    )

    /** An activity intent, because Android 12 and later block activities that a notification starts through a receiver. */
    private fun open(threadId: String): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .setData(address(threadId))
            .putExtra(EXTRA_THREAD, threadId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun replyAction(threadId: String): NotificationCompat.Action {
        val label = context.getString(R.string.conversations_notification_reply)
        val intent = Intent(context, ChatReplyReceiver::class.java).setData(address(threadId)).putExtra(EXTRA_THREAD, threadId)
        // Android writes the typed text into this intent, so it has to be mutable.
        val mutable = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
        val target = PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or mutable)
        return NotificationCompat.Action.Builder(0, label, target)
            .addRemoteInput(RemoteInput.Builder(KEY_REPLY).setLabel(label).build())
            .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY)
            .setShowsUserInterface(false)
            .build()
    }

    /** Extras do not tell pending intents apart, an address does. Android logs it, and a thread id can hold a name, so it is a hash. */
    private fun address(threadId: String): Uri = Uri.fromParts("fractions-chat", UUID.nameUUIDFromBytes(threadId.encodeToByteArray()).toString(), null)

    private fun appName(packageName: String): String = try {
        val packages = context.packageManager
        packages.getApplicationLabel(packages.getApplicationInfo(packageName, 0)).toString()
    } catch (e: PackageManager.NameNotFoundException) {
        // Installed in the work profile only.
        ChatApps.nameOf(packageName)
    }

    /** Android shows the picture as it is, and pictures are stored as squares. */
    private fun round(name: String): Bitmap? {
        val square = BitmapFactory.decodeFile(pictures.file(name).path) ?: return null
        val result = Bitmap.createBitmap(square.width, square.height, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = BitmapShader(square, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        Canvas(result).drawOval(0f, 0f, square.width.toFloat(), square.height.toFloat(), paint)
        return result
    }

    companion object {
        const val EXTRA_THREAD = "com.fractions.launcher.THREAD"
        const val KEY_REPLY = "reply"
        private const val ID = 43
        private const val MESSAGES = "messages"
    }
}
