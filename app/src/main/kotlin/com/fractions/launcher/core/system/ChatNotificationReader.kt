package com.fractions.launcher.core.system

import android.app.Notification
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.UserManager
import android.service.notification.StatusBarNotification
import androidx.annotation.StringRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationCompat.MessagingStyle
import androidx.core.app.Person
import com.fractions.launcher.R
import com.fractions.launcher.core.data.conversations.ConversationLogic
import com.fractions.launcher.core.data.conversations.IncomingMessage
import com.fractions.launcher.core.data.conversations.IncomingNotification
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

class ChatNotification(val content: IncomingNotification, val userSerial: Long, val appLabel: String)

val StatusBarNotification.isGroupSummary: Boolean get() = notification.flags and Notification.FLAG_GROUP_SUMMARY != 0

/** Turns the notification of a chat app into messages. Contents are never logged. */
@Singleton
class ChatNotificationReader @Inject constructor(@param:ApplicationContext private val context: Context) {
    private val users = context.getSystemService(UserManager::class.java)

    /** Null when the notification holds no messages, such as a call or a running backup. */
    fun read(sbn: StatusBarNotification): ChatNotification? =
        // The extras are written by another app and may hold objects that cannot be read here.
        runCatching { parse(sbn) }.getOrNull()

    /** The photo of the person or the group, if the notification carries one. */
    fun picture(sbn: StatusBarNotification, isGroup: Boolean): Drawable? = runCatching {
        val person = if (isGroup) {
            null
        } else {
            MessagingStyle.extractMessagingStyleFromNotification(sbn.notification)?.let { style ->
                style.messages.lastOrNull { !isOwn(it, style.user) }?.person?.icon?.loadDrawable(context)
            }
        }
        person ?: sbn.notification.getLargeIcon()?.loadDrawable(context)
    }.getOrNull()

    private fun parse(sbn: StatusBarNotification): ChatNotification? {
        if (sbn.isOngoing) return null
        val notification = sbn.notification
        val extras = notification.extras
        val appLabel = labelOf(sbn.packageName)
        val style = MessagingStyle.extractMessagingStyleFromNotification(notification)
        val isGroup = style?.isGroupConversation ?: extras.getBoolean(NotificationCompat.EXTRA_IS_GROUP_CONVERSATION)
        val title = extras.getCharSequence(NotificationCompat.EXTRA_TITLE)?.toString()
        val messages = if (style != null) messagesOf(style, sbn.postTime) else singleMessage(sbn, title, appLabel)
        if (messages.isEmpty()) return null
        // After an own reply, the title of a chat with one person can be the user's own name.
        val otherPerson = if (style != null && !isGroup) messages.lastOrNull { !it.fromMe }?.sender else null
        val serial = users.getSerialNumberForUser(sbn.user)
        val content = IncomingNotification(
            packageName = sbn.packageName,
            userId = serial.toInt(),
            shortcutId = NotificationCompat.getShortcutId(notification),
            tag = sbn.tag,
            notificationId = sbn.id,
            conversationTitle = (style?.conversationTitle ?: extras.getCharSequence(NotificationCompat.EXTRA_CONVERSATION_TITLE))?.toString(),
            title = otherPerson ?: title,
            isGroupConversation = isGroup,
            isGroupSummary = sbn.isGroupSummary,
            messages = messages,
        )
        return ChatNotification(content, serial, appLabel)
    }

    private fun messagesOf(style: MessagingStyle, postTime: Long): List<IncomingMessage> = style.messages.mapNotNull { message ->
        val text = message.text?.toString()?.trim().orEmpty().ifEmpty { mediaName(message.dataMimeType) } ?: return@mapNotNull null
        val own = isOwn(message, style.user)
        IncomingMessage(
            sender = if (own) null else message.person?.name?.toString(),
            text = text,
            time = message.timestamp.takeIf { it > 0 } ?: postTime,
            fromMe = own,
        )
    }

    /** Older notifications name the sender in the title. Only real messages count, not "Checking for new messages". */
    private fun singleMessage(sbn: StatusBarNotification, title: String?, appLabel: String): List<IncomingMessage> {
        val notification = sbn.notification
        val isMessage = notification.category == NotificationCompat.CATEGORY_MESSAGE || ChatActions.replyAction(notification) != null
        val text = notification.extras.getCharSequence(NotificationCompat.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (!isMessage || text.isEmpty() || title.isNullOrBlank() || title.trim() == appLabel) return emptyList()
        return listOf(IncomingMessage(title.trim(), text, notification.`when`.takeIf { it > 0 } ?: sbn.postTime, fromMe = false))
    }

    /** A message without a person is the user's own. Some apps name the user instead. */
    private fun isOwn(message: MessagingStyle.Message, user: Person): Boolean {
        val sender = message.person ?: return true
        return ConversationLogic.isOwn(sender.key, sender.name?.toString(), user.key, user.name?.toString())
    }

    private fun mediaName(mimeType: String?): String? {
        @StringRes val name = when {
            mimeType == null -> return null
            mimeType == "image/gif" -> R.string.conversations_media_gif
            mimeType.startsWith("image/") -> R.string.conversations_media_photo
            mimeType.startsWith("video/") -> R.string.conversations_media_video
            mimeType.startsWith("audio/") -> R.string.conversations_media_audio
            else -> R.string.conversations_media_document
        }
        return context.getString(name)
    }

    private fun labelOf(packageName: String): String = try {
        val packages = context.packageManager
        packages.getApplicationLabel(packages.getApplicationInfo(packageName, 0)).toString()
    } catch (e: PackageManager.NameNotFoundException) {
        packageName
    }
}
