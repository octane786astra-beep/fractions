package com.fractions.fakechat

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Message histories live in memory, replies also in SharedPreferences.
 * Used on the main thread only: by the activity and by [ReplyReceiver].
 */
object ChatStore {
  private const val PREFERENCES = "fakechat"
  private const val KEY_REPLIES = "replies"
  private const val MAX_REPLIES = 100
  private const val MAX_HISTORY = 100

  private val histories = mutableMapOf<String, MutableList<FakeMessage>>()
  private var messageCount = 0
  private var lastTime = 0L

  /** Called after the list of replies changed. */
  var onRepliesChanged: (() -> Unit)? = null

  /** The chat that was written to last, or null when nothing was sent yet. */
  var lastChatId: String? = null
    private set

  fun history(chat: FakeChat): List<FakeMessage> = histories[chat.id].orEmpty().toList()

  /** Puts back a history that was lost with the process. Does nothing when there is one already. */
  fun restoreHistory(chat: FakeChat, messages: List<FakeMessage>) {
    if (histories[chat.id].isNullOrEmpty() && messages.isNotEmpty()) {
      histories[chat.id] = messages.toMutableList()
      lastTime = maxOf(lastTime, messages.maxOf { it.time })
    }
  }

  /** Adds the next sample message to [chat]. In a group the members take turns. */
  fun addIncoming(context: Context, chat: FakeChat) {
    val arrayRes = if (chat.isGroup) R.array.group_messages else R.array.direct_messages
    val samples = context.resources.getStringArray(arrayRes)
    val sender = chat.members[messageCount % chat.members.size]
    add(chat, FakeMessage(sender.key, samples[messageCount % samples.size], nextTime()))
    messageCount++
  }

  fun addReply(context: Context, chat: FakeChat, text: String) {
    val time = nextTime()
    add(chat, FakeMessage(null, text, time))
    val replies = (listOf(FakeReply(chat.id, text, time)) + replies(context)).take(MAX_REPLIES)
    val json = JSONArray()
    for (reply in replies) {
      json.put(
        JSONObject()
          .put("chat", reply.chatId)
          .put("text", reply.text)
          .put("time", reply.time),
      )
    }
    preferences(context).edit().putString(KEY_REPLIES, json.toString()).apply()
    onRepliesChanged?.invoke()
  }

  /** The stored replies, newest first. */
  fun replies(context: Context): List<FakeReply> {
    val stored = preferences(context).getString(KEY_REPLIES, null) ?: return emptyList()
    return try {
      val json = JSONArray(stored)
      val replies = mutableListOf<FakeReply>()
      for (index in 0 until json.length()) {
        val item = json.getJSONObject(index)
        replies.add(FakeReply(item.getString("chat"), item.getString("text"), item.getLong("time")))
      }
      replies
    } catch (e: JSONException) {
      emptyList()
    }
  }

  fun clear(context: Context) {
    histories.clear()
    lastChatId = null
    preferences(context).edit().remove(KEY_REPLIES).apply()
    onRepliesChanged?.invoke()
  }

  private fun add(chat: FakeChat, message: FakeMessage) {
    val history = histories.getOrPut(chat.id) { mutableListOf() }
    history.add(message)
    if (history.size > MAX_HISTORY) history.removeAt(0)
    lastChatId = chat.id
  }

  /** The current time, moved on if needed so that no two messages share a time. */
  private fun nextTime(): Long {
    lastTime = maxOf(System.currentTimeMillis(), lastTime + 1)
    return lastTime
  }

  private fun preferences(context: Context): SharedPreferences =
    context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
}
