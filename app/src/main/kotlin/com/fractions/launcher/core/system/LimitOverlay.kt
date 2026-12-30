package com.fractions.launcher.core.system

import android.content.Context
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Build
import android.provider.Settings
import android.view.Display
import android.view.KeyEvent
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import android.widget.FrameLayout
import androidx.annotation.MainThread
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.fractions.launcher.core.data.settings.Settings as FractionsSettings
import com.fractions.launcher.core.data.settings.SettingsRepository
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.ThemeMode
import com.fractions.launcher.core.ui.LocalSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Shows the limit sheet in a window over other apps. */
@Singleton
class LimitOverlay @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val content: LimitSheetContent,
) {
    private var window: OverlayWindow? = null

    /** Returns false when Android does not let us draw over other apps. */
    @MainThread
    fun show(alert: LimitAlert, onAction: (LimitAction) -> Unit): Boolean {
        window?.remove()
        window = null
        if (!Settings.canDrawOverlays(context)) return false
        // Going back would only return to the app that is over its limit. During the warning it means "Continue".
        val onBack = { onAction(if (alert.minutesLeft == null) LimitAction.GO_HOME else LimitAction.CONTINUE) }
        val next = OverlayWindow(windowContext(), onBack)
        val shown = next.show {
            val current = settings.state.value ?: FractionsSettings()
            FractionsTheme(themeOf(current)) {
                CompositionLocalProvider(LocalSettings provides current) {
                    content.Content(alert, next.visible, onAction, onHidden = { onHidden(next) })
                }
            }
        }
        if (shown) window = next
        return shown
    }

    /** Slides the sheet out. The window goes away when the sheet has left the screen. */
    @MainThread
    fun hide() {
        window?.visible = false
    }

    private fun onHidden(hidden: OverlayWindow) {
        hidden.remove()
        if (window === hidden) window = null
    }

    private fun windowContext(): Context {
        val display = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
        val onDisplay = context.createDisplayContext(display)
        return if (Build.VERSION.SDK_INT >= 30) onDisplay.createWindowContext(LayoutParams.TYPE_APPLICATION_OVERLAY, null) else onDisplay
    }

    @Composable
    private fun themeOf(settings: FractionsSettings): ThemeMode = when {
        !settings.followSystemTheme || settings.theme == ThemeMode.SUN || settings.theme == ThemeMode.FOCUS -> settings.theme
        isSystemInDarkTheme() -> ThemeMode.DARK
        else -> ThemeMode.LIGHT
    }
}

/** A full-screen window that plays the part of an activity for the Compose content inside it. */
private class OverlayWindow(private val context: Context, private val onBack: () -> Unit) : SavedStateRegistryOwner, ViewModelStoreOwner {
    private val manager = context.getSystemService(WindowManager::class.java)
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedState = SavedStateRegistryController.create(this)
    private var isAdded = false

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry
    override val viewModelStore = ViewModelStore()

    var visible by mutableStateOf(true)

    private val root = object : FrameLayout(context) {
        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (event.keyCode != KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(event)
            if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) onBack()
            return true
        }
    }

    fun show(content: @Composable () -> Unit): Boolean {
        savedState.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED
        root.setViewTreeLifecycleOwner(this)
        root.setViewTreeViewModelStoreOwner(this)
        root.setViewTreeSavedStateRegistryOwner(this)
        root.addView(ComposeView(context).apply { setContent(content) })
        isAdded = try {
            manager.addView(root, layout())
            true
        } catch (e: WindowManager.BadTokenException) {
            false
        } catch (e: SecurityException) {
            false
        }
        if (!isAdded) close()
        return isAdded
    }

    fun remove() {
        if (!isAdded) return
        isAdded = false
        manager.removeView(root)
        close()
    }

    private fun close() {
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        viewModelStore.clear()
    }

    private fun layout() = LayoutParams(
        LayoutParams.MATCH_PARENT,
        LayoutParams.MATCH_PARENT,
        LayoutParams.TYPE_APPLICATION_OVERLAY,
        LayoutParams.FLAG_LAYOUT_IN_SCREEN or LayoutParams.FLAG_LAYOUT_INSET_DECOR or LayoutParams.FLAG_HARDWARE_ACCELERATED,
        PixelFormat.TRANSLUCENT,
    ).apply {
        softInputMode = LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
        if (Build.VERSION.SDK_INT >= 28) layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        if (Build.VERSION.SDK_INT >= 30) fitInsetsTypes = 0
    }
}
