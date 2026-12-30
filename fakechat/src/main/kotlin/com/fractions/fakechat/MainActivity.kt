package com.fractions.fakechat

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.format.DateUtils
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

class MainActivity : Activity() {
  private val handler = Handler(Looper.getMainLooper())
  private lateinit var allowButton: Button
  private lateinit var repliesList: LinearLayout

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    ChatNotifier.prepare(this)
    setContentView(createContent())
    useDarkBarIcons()
    if (savedInstanceState == null && !ChatNotifier.canPost(this)) {
      requestNotificationPermission()
    }
  }

  override fun onStart() {
    super.onStart()
    ChatStore.onRepliesChanged = { showReplies() }
    showReplies()
  }

  override fun onResume() {
    super.onResume()
    allowButton.visibility = if (ChatNotifier.canPost(this)) View.GONE else View.VISIBLE
  }

  override fun onStop() {
    ChatStore.onRepliesChanged = null
    super.onStop()
  }

  override fun onDestroy() {
    handler.removeCallbacksAndMessages(null)
    super.onDestroy()
  }

  private fun createContent(): View {
    val column = LinearLayout(this)
    column.orientation = LinearLayout.VERTICAL
    val margin = dp(16)
    column.setPadding(margin, margin, margin, margin)

    column.addView(text(getString(R.string.app_name), 24f, true))
    column.addView(text(getString(R.string.intro), 14f, false))

    allowButton = button(getString(R.string.allow_notifications)) { openNotificationSettings() }
    column.addView(allowButton)

    for (chat in Chats.direct) {
      val label = getString(R.string.message_from, getString(chat.titleRes))
      column.addView(button(label) { send(chat) })
    }
    column.addView(button(getString(R.string.group_message)) { send(Chats.group) })
    column.addView(button(getString(R.string.burst)) { sendBurst() })
    column.addView(button(getString(R.string.resend_last)) { resendLast() })
    column.addView(button(getString(R.string.clear_all)) { clearAll() })

    column.addView(text(getString(R.string.replies_title), 18f, true))
    repliesList = LinearLayout(this)
    repliesList.orientation = LinearLayout.VERTICAL
    column.addView(repliesList)

    val scroll = ScrollView(this)
    scroll.isFillViewport = true
    scroll.clipToPadding = false
    scroll.addView(
      column,
      ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
    )
    keepClearOfSystemBars(scroll)
    return scroll
  }

  /** From Android 15 the window reaches under the system bars. Before that the insets are zero here. */
  private fun keepClearOfSystemBars(view: View) {
    ViewCompat.setOnApplyWindowInsetsListener(view) { target, insets ->
      val bars = insets.getInsets(
        WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout(),
      )
      target.setPadding(bars.left, bars.top, bars.right, bars.bottom)
      insets
    }
  }

  /** Only after setContentView: before that the window has no view to ask, and Android crashes. */
  private fun useDarkBarIcons() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
    val controller = WindowCompat.getInsetsController(window, window.decorView)
    controller.isAppearanceLightStatusBars = true
    controller.isAppearanceLightNavigationBars = true
  }

  private fun send(chat: FakeChat) {
    val appContext = applicationContext
    ChatStore.restoreHistory(chat, ChatNotifier.activeMessages(appContext, chat))
    ChatStore.addIncoming(appContext, chat)
    ChatNotifier.post(appContext, chat)
  }

  /** Five messages in the chat used last. Android drops faster updates, so they are spread out a little. */
  private fun sendBurst() {
    val chat = Chats.chat(ChatStore.lastChatId) ?: Chats.direct.first()
    for (index in 0 until BURST_SIZE) {
      handler.postDelayed({ send(chat) }, index * BURST_INTERVAL_MS)
    }
  }

  /** Posts the same messages with the same times again, as real chat apps often do. */
  private fun resendLast() {
    val chat = Chats.chat(ChatStore.lastChatId)
    if (chat == null) {
      Toast.makeText(this, R.string.nothing_to_resend, Toast.LENGTH_SHORT).show()
    } else {
      ChatNotifier.post(applicationContext, chat)
    }
  }

  private fun clearAll() {
    handler.removeCallbacksAndMessages(null)
    ChatNotifier.cancelAll(this)
    ChatStore.clear(this)
  }

  private fun showReplies() {
    repliesList.removeAllViews()
    val replies = ChatStore.replies(this)
    if (replies.isEmpty()) {
      repliesList.addView(text(getString(R.string.replies_empty), 14f, false))
      return
    }
    for (reply in replies) {
      val chat = Chats.chat(reply.chatId) ?: continue
      val time = DateUtils.formatDateTime(
        this,
        reply.time,
        DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_ALL,
      )
      val line = getString(R.string.reply_line, getString(chat.titleRes), time, reply.text)
      repliesList.addView(text(line, 14f, false))
    }
  }

  private fun requestNotificationPermission() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), PERMISSION_REQUEST)
    }
  }

  /** Works on every version, also after the permission was denied for good. */
  private fun openNotificationSettings() {
    startActivity(
      Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
    )
  }

  private fun text(content: String, sizeSp: Float, bold: Boolean): TextView {
    val view = TextView(this)
    view.text = content
    view.textSize = sizeSp
    if (bold) view.setTypeface(view.typeface, Typeface.BOLD)
    view.setPadding(0, dp(8), 0, dp(8))
    return view
  }

  private fun button(label: String, onClick: () -> Unit): Button {
    val view = Button(this)
    view.text = label
    view.isAllCaps = false
    view.setOnClickListener { onClick() }
    return view
  }

  private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

  private companion object {
    const val PERMISSION_REQUEST = 1
    const val BURST_SIZE = 5
    const val BURST_INTERVAL_MS = 400L
  }
}
