package com.fractions.launcher.core.system

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Knows which app is in front and can lock the screen. It never reads window content. */
@Singleton
class AccessibilityHub @Inject constructor() {
    private val _foreground = MutableStateFlow<String?>(null)
    /** Package in front, or null while the service is off. */
    val foreground: StateFlow<String?> = _foreground.asStateFlow()

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    @Volatile private var service: FractionsAccessibilityService? = null

    val canLock: Boolean get() = Build.VERSION.SDK_INT >= 28

    fun lockScreen(): Boolean =
        canLock && service?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN) == true

    internal fun attach(value: FractionsAccessibilityService?) {
        service = value
        _connected.value = value != null
        if (value == null) _foreground.value = null
    }

    internal fun onWindow(packageName: String) {
        _foreground.value = packageName
    }
}

@AndroidEntryPoint
class FractionsAccessibilityService : AccessibilityService() {
    @Inject lateinit var hub: AccessibilityHub

    /** Packages of the keyboards that are switched on. */
    private var keyboards: Set<String> = emptySet()

    override fun onServiceConnected() {
        keyboards = getSystemService(InputMethodManager::class.java).enabledInputMethodList.mapTo(HashSet()) { it.packageName }
        hub.attach(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val name = event.packageName?.toString() ?: return
        // The keyboard and the shade report their own package without a new app coming to the front. The app below stays silent afterwards.
        if (name == "com.android.systemui" || isKeyboardWindow(name, event.className?.toString().orEmpty(), keyboards)) return
        hub.onWindow(name)
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        hub.attach(null)
        return super.onUnbind(intent)
    }
}

/**
 * True for the keyboard itself and for its popups, which are plain views of Android. An activity reports a class of its own, so the
 * settings of a keyboard, or an app that also offers voice typing, still count as apps.
 */
internal fun isKeyboardWindow(packageName: String, className: String, keyboards: Set<String>): Boolean =
    className.startsWith("android.inputmethodservice.") || (packageName in keyboards && className.startsWith("android"))
