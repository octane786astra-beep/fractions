package com.fractions.launcher.feature.root.hosted

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.core.content.IntentCompat
import androidx.lifecycle.lifecycleScope
import com.fractions.launcher.R
import com.fractions.launcher.core.system.HostableWidget
import com.fractions.launcher.core.system.SystemActions
import com.fractions.launcher.core.system.WidgetHost
import com.fractions.launcher.feature.root.CardGrid
import com.fractions.launcher.feature.root.CardSpan
import com.fractions.launcher.feature.root.RootCards
import com.fractions.launcher.feature.root.RootLimits
import com.fractions.launcher.feature.root.WidgetLine
import com.fractions.launcher.feature.root.firstSpan
import com.fractions.launcher.feature.root.pageCell
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

/**
 * Adds another app's widget: asks for the user's consent where Android wants it, opens the widget's own setup screen, then stores
 * the card. It has no content of its own. It is an activity because Android sends the answer of a setup screen only to
 * onActivityResult, and because the answer must also arrive when the launcher was killed in the meantime.
 */
@AndroidEntryPoint
class WidgetSetupActivity : ComponentActivity() {
    @Inject lateinit var host: WidgetHost
    @Inject lateinit var cards: RootCards
    @Inject lateinit var system: SystemActions

    private var widgetId = NO_ID
    private var stored = false
    private lateinit var widget: HostableWidget

    private val cell: Float get() = pageCell(resources.configuration.screenWidthDp.toFloat())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val provider = IntentCompat.getParcelableExtra(intent, EXTRA_PROVIDER, ComponentName::class.java)
        if (provider == null) {
            finish()
            return
        }
        widget = HostableWidget(provider, intent.getLongExtra(EXTRA_USER, 0), intent.getStringExtra(EXTRA_LABEL).orEmpty())
        widgetId = savedInstanceState?.getInt(STATE_ID, NO_ID) ?: NO_ID
        if (widgetId == NO_ID) lifecycleScope.launch { begin() }
    }

    private suspend fun begin() {
        cards.deleteUnusedWidgetIds()
        val size = host.shapeOf(widget)?.firstSpan(cell, RootLimits.GAP_DP, WidgetLine.space.value)?.let {
            val height = CardGrid.length(it.rows, cell, WidgetLine.space.value)
            host.sizeOptions(CardGrid.length(it.columns, cell, RootLimits.GAP_DP).toInt(), height.toInt(), it.columns, it.rows)
        }
        widgetId = host.allocateId()
        if (host.bind(widgetId, widget, size)) {
            configure()
        } else {
            try {
                @Suppress("DEPRECATION")
                startActivityForResult(host.bindIntent(widgetId, widget, size), REQUEST_BIND)
            } catch (e: android.content.ActivityNotFoundException) {
                fail()
            }
        }
    }

    private fun configure() {
        if (!host.configure(this, widgetId, REQUEST_CONFIGURE)) store()
    }

    private fun store() {
        stored = true
        lifecycleScope.launch {
            val span = host.shapeOf(widgetId)?.firstSpan(cell, RootLimits.GAP_DP, WidgetLine.space.value) ?: CardSpan(CardGrid.COLUMNS, 2)
            cards.addHosted(widgetId, widget.provider.flattenToString(), widget.label, span)
            setResult(Activity.RESULT_OK)
            finish()
        }
    }

    private fun fail() {
        system.toast(R.string.root_hosted_failed)
        finish()
    }

    @Deprecated("Android has no newer way to receive the answer of a widget's setup screen.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        when {
            requestCode != REQUEST_BIND && requestCode != REQUEST_CONFIGURE -> Unit
            resultCode != Activity.RESULT_OK -> {
                // Many setup screens need their own "Save". Without a word the widget would just be missing.
                if (requestCode == REQUEST_CONFIGURE) system.toast(R.string.root_hosted_not_set_up)
                finish()
            }
            requestCode == REQUEST_BIND -> configure()
            else -> store()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_ID, widgetId)
    }

    /** Also reached when the user cancels, or presses Home during the setup. */
    override fun onDestroy() {
        if (isFinishing && !stored && widgetId != NO_ID) host.delete(widgetId)
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_PROVIDER = "provider"
        private const val EXTRA_USER = "user"
        private const val EXTRA_LABEL = "label"
        private const val STATE_ID = "widgetId"
        private const val NO_ID = 0
        private const val REQUEST_BIND = 1
        private const val REQUEST_CONFIGURE = 2

        fun intent(context: Context, widget: HostableWidget): Intent =
            Intent(context, WidgetSetupActivity::class.java)
                .putExtra(EXTRA_PROVIDER, widget.provider)
                .putExtra(EXTRA_USER, widget.userSerial)
                .putExtra(EXTRA_LABEL, widget.label)
    }
}
