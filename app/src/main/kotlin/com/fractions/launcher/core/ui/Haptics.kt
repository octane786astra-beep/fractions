package com.fractions.launcher.core.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import com.fractions.launcher.core.data.settings.HapticsMode

class Haptics(private val view: View, private val mode: HapticsMode) {
    fun tick() = perform(HapticFeedbackConstants.CLOCK_TICK)
    fun longPress() = perform(HapticFeedbackConstants.LONG_PRESS)
    fun confirm() = perform(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY)

    private fun perform(type: Int) {
        @Suppress("DEPRECATION")
        when (mode) {
            HapticsMode.DISABLED -> Unit
            HapticsMode.FOLLOW_SYSTEM -> view.performHapticFeedback(type)
            HapticsMode.ENABLED -> view.performHapticFeedback(type, HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING)
        }
    }
}

@Composable
fun rememberHaptics(): Haptics {
    val view = LocalView.current
    val mode = LocalSettings.current.haptics
    return remember(view, mode) { Haptics(view, mode) }
}
