package com.fractions.launcher

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.fragment.app.FragmentActivity
import com.fractions.launcher.core.system.ChatNotifier
import com.fractions.launcher.shell.FractionsApp
import com.fractions.launcher.shell.ShellViewModel
import dagger.hilt.android.AndroidEntryPoint

/** The home screen. */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    private val model: ShellViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (android.os.Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        setContent { FractionsApp(model) }
        // Android can start the home activity again with its first intent and without a saved state. By then the chat was read.
        if (savedInstanceState == null) openChat(intent, onlyUnread = true)
    }

    override fun onResume() {
        super.onResume()
        model.onResume()
    }

    /** Home was pressed while we were in front, or on the way back to us. Or a notification of a chat was tapped. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME) || intent.hasCategory(Intent.CATEGORY_LAUNCHER)) model.onHome() else openChat(intent, onlyUnread = false)
    }

    private fun openChat(intent: Intent, onlyUnread: Boolean) {
        // Every app can start us, also with extras that cannot be read here.
        val threadId = runCatching { intent.getStringExtra(ChatNotifier.EXTRA_THREAD) }.getOrNull() ?: return
        model.openChat(threadId, onlyUnread)
    }
}
