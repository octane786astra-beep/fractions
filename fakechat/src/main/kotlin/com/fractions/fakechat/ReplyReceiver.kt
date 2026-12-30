package com.fractions.fakechat

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput

/** Takes the text typed into a notification, stores it and shows it as the user's own message. */
class ReplyReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val chat = Chats.chat(intent.getStringExtra(ChatNotifier.EXTRA_CHAT_ID)) ?: return
    val text = RemoteInput.getResultsFromIntent(intent)
      ?.getCharSequence(ChatNotifier.KEY_REPLY)
      ?.toString()
      ?.trim()
      .orEmpty()
    if (text.isNotEmpty()) {
      ChatStore.restoreHistory(chat, ChatNotifier.activeMessages(context, chat))
      ChatStore.addReply(context, chat, text)
    }
    // Posting again also ends the "sending" state the system shows on the notification.
    ChatNotifier.post(context, chat, silent = true)
  }
}
