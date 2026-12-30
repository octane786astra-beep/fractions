package com.fractions.launcher.core.data.conversations

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.fractions.launcher.core.data.AppScope
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val Context.replyDrafts: DataStore<Preferences> by preferencesDataStore(
    name = "reply_drafts",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/** Unsent replies, by conversation. */
@Singleton
class ReplyDrafts @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @AppScope scope: CoroutineScope,
) {
    /** One writer, so that a later keystroke is never overwritten by an earlier one. */
    private val changes = Channel<Pair<String, String>>(Channel.UNLIMITED)

    init {
        scope.launch {
            for ((id, text) in changes) {
                try {
                    context.replyDrafts.edit { drafts ->
                        if (text.isEmpty()) drafts.remove(stringPreferencesKey(id)) else drafts[stringPreferencesKey(id)] = text
                    }
                } catch (e: IOException) {
                    // Without room on the phone the draft lives only on the screen. The next change tries again.
                }
            }
        }
    }

    suspend fun load(conversationId: String): String =
        context.replyDrafts.data.first()[stringPreferencesKey(conversationId)].orEmpty()

    fun save(conversationId: String, text: String) {
        changes.trySend(conversationId to text)
    }
}
