package com.fractions.launcher.core.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import com.fractions.launcher.R
import com.fractions.launcher.core.data.AppScope
import com.fractions.launcher.core.data.conversations.ConversationsRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Takes the text that was typed into the reply field of [ChatNotifier]'s notification. */
@AndroidEntryPoint
class ChatReplyReceiver : BroadcastReceiver() {
    @Inject lateinit var repository: ConversationsRepository
    @Inject lateinit var system: SystemActions
    @Inject @field:AppScope lateinit var scope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        val threadId = intent.getStringExtra(ChatNotifier.EXTRA_THREAD) ?: return
        val text = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(ChatNotifier.KEY_REPLY)?.toString()?.trim()
        if (text.isNullOrEmpty()) return
        val pending = goAsync()
        scope.launch {
            try {
                val sent = repository.replyFromNotification(threadId, text)
                if (!sent) withContext(Dispatchers.Main) { system.toast(R.string.conversations_reply_failed) }
            } finally {
                pending.finish()
            }
        }
    }
}
