package com.fractions.fakechat

import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat

/** Builds and posts the notifications, the way a real chat app does. */
object ChatNotifier {
  const val EXTRA_CHAT_ID = "com.fractions.fakechat.CHAT_ID"
  const val KEY_REPLY = "reply_text"
  private const val ACTION_REPLY = "com.fractions.fakechat.REPLY"

  private const val CHANNEL_ID = "messages"
  private const val GROUP_KEY = "com.fractions.fakechat.MESSAGES"
  private const val CHAT_NOTIFICATION_ID = 1
  private const val SUMMARY_TAG = "summary"
  private const val SUMMARY_NOTIFICATION_ID = 2
  private const val USER_KEY = "me"
  private const val AVATAR_SIZE = 216

  /** Creates the channel and publishes one shortcut per chat. Safe to call again. */
  fun prepare(context: Context) {
    createChannel(context)
    for (chat in Chats.all) {
      ShortcutManagerCompat.pushDynamicShortcut(context, shortcut(context, chat))
    }
  }

  fun canPost(context: Context): Boolean =
    NotificationManagerCompat.from(context).areNotificationsEnabled()

  /** Posts [chat] with its whole history, replacing its earlier notification. */
  @SuppressLint("MissingPermission")
  fun post(context: Context, chat: FakeChat, silent: Boolean = false) {
    val messages = ChatStore.history(chat)
    if (messages.isEmpty() || !canPost(context)) return
    createChannel(context)
    val manager = NotificationManagerCompat.from(context)
    manager.notify(chat.id, CHAT_NOTIFICATION_ID, chatNotification(context, chat, messages, silent))
    val hasSummary = manager.activeNotifications.any { it.tag == SUMMARY_TAG }
    if (!hasSummary) {
      manager.notify(SUMMARY_TAG, SUMMARY_NOTIFICATION_ID, summaryNotification(context))
    }
  }

  fun cancelAll(context: Context) {
    NotificationManagerCompat.from(context).cancelAll()
  }

  /** The messages in the notification of [chat] that is on screen now, if there is one. */
  fun activeMessages(context: Context, chat: FakeChat): List<FakeMessage> {
    val active = NotificationManagerCompat.from(context).activeNotifications
      .firstOrNull { it.tag == chat.id }
      ?: return emptyList()
    val style = NotificationCompat.MessagingStyle
      .extractMessagingStyleFromNotification(active.notification)
      ?: return emptyList()
    return style.messages.map { message ->
      val sender = message.person?.key
      FakeMessage(
        senderKey = if (sender == USER_KEY) null else sender,
        text = message.text?.toString().orEmpty(),
        time = message.timestamp,
      )
    }
  }

  private fun createChannel(context: Context) {
    val channel = NotificationChannelCompat
      .Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_HIGH)
      .setName(context.getString(R.string.channel_messages))
      .build()
    NotificationManagerCompat.from(context).createNotificationChannel(channel)
  }

  private fun chatNotification(
    context: Context,
    chat: FakeChat,
    messages: List<FakeMessage>,
    silent: Boolean,
  ): Notification {
    val user = Person.Builder()
      .setName(context.getString(R.string.person_me))
      .setKey(USER_KEY)
      .build()
    val people: Map<String, Person> = chat.members.associate { it.key to person(context, it) }
    val style = NotificationCompat.MessagingStyle(user)
    if (chat.isGroup) {
      style.setConversationTitle(context.getString(chat.titleRes))
    }
    style.setGroupConversation(chat.isGroup)
    for (message in messages) {
      // A message without a person is the user's own.
      val sender: Person? = message.senderKey?.let { people[it] }
      style.addMessage(NotificationCompat.MessagingStyle.Message(message.text, message.time, sender))
    }
    return NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_notification)
      .setColor(chat.color)
      .setLargeIcon(avatar(context.getString(chat.titleRes), chat.color))
      .setStyle(style)
      .setShortcutId(chat.id)
      .setCategory(NotificationCompat.CATEGORY_MESSAGE)
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setWhen(messages.last().time)
      .setShowWhen(true)
      .setAutoCancel(true)
      .setSilent(silent)
      .setGroup(GROUP_KEY)
      .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
      .setContentIntent(openIntent(context, chat))
      .addAction(replyAction(context, chat))
      .build()
  }

  private fun summaryNotification(context: Context): Notification =
    NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_notification)
      .setContentTitle(context.getString(R.string.summary_title))
      .setCategory(NotificationCompat.CATEGORY_MESSAGE)
      .setAutoCancel(true)
      .setGroup(GROUP_KEY)
      .setGroupSummary(true)
      .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
      .build()

  private fun replyAction(context: Context, chat: FakeChat): NotificationCompat.Action {
    val label = context.getString(R.string.action_reply)
    val intent = Intent(context, ReplyReceiver::class.java)
      .setAction(ACTION_REPLY)
      .putExtra(EXTRA_CHAT_ID, chat.id)
    // The system, or a launcher, writes the typed text into this intent, so it has to be mutable.
    val mutable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
    val pendingIntent = PendingIntent.getBroadcast(
      context,
      requestCode(chat),
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or mutable,
    )
    return NotificationCompat.Action.Builder(R.drawable.ic_notification, label, pendingIntent)
      .addRemoteInput(RemoteInput.Builder(KEY_REPLY).setLabel(label).build())
      .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY)
      .setShowsUserInterface(false)
      .setAllowGeneratedReplies(true)
      .build()
  }

  private fun openIntent(context: Context, chat: FakeChat): PendingIntent =
    PendingIntent.getActivity(
      context,
      requestCode(chat),
      activityIntent(context, chat),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

  private fun activityIntent(context: Context, chat: FakeChat): Intent =
    Intent(context, MainActivity::class.java)
      .setAction(Intent.ACTION_VIEW)
      .putExtra(EXTRA_CHAT_ID, chat.id)

  private fun requestCode(chat: FakeChat): Int = Chats.all.indexOf(chat)

  private fun shortcut(context: Context, chat: FakeChat): ShortcutInfoCompat {
    val title = context.getString(chat.titleRes)
    val builder = ShortcutInfoCompat.Builder(context, chat.id)
      .setShortLabel(title)
      .setLongLived(true)
      .setCategories(setOf(ShortcutInfo.SHORTCUT_CATEGORY_CONVERSATION))
      .setIcon(IconCompat.createWithAdaptiveBitmap(avatar(title, chat.color)))
      .setIntent(activityIntent(context, chat))
    if (!chat.isGroup) {
      builder.setPerson(person(context, chat.members.first()))
    }
    return builder.build()
  }

  private fun person(context: Context, person: FakePerson): Person {
    val name = context.getString(person.nameRes)
    return Person.Builder()
      .setName(name)
      .setKey(person.key)
      .setIcon(IconCompat.createWithAdaptiveBitmap(avatar(name, person.color)))
      .build()
  }

  /** A plain square with the first letter of [name]. The system cuts it to its own shape. */
  private fun avatar(name: String, color: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(AVATAR_SIZE, AVATAR_SIZE, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(color)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = Color.WHITE
    paint.textAlign = Paint.Align.CENTER
    paint.textSize = AVATAR_SIZE * 0.4f
    paint.typeface = Typeface.DEFAULT_BOLD
    val center = AVATAR_SIZE / 2f
    val baseline = center - (paint.descent() + paint.ascent()) / 2f
    canvas.drawText(name.take(1), center, baseline, paint)
    return bitmap
  }
}
