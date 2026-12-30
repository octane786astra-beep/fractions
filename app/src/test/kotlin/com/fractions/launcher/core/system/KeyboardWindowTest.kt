package com.fractions.launcher.core.system

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardWindowTest {
    private val keyboards = setOf("org.sample.keys")

    @Test
    fun `the keyboard and its popups are no app in front`() {
        assertTrue(isKeyboardWindow("org.sample.keys", "android.inputmethodservice.SoftInputWindow", keyboards))
        assertTrue(isKeyboardWindow("org.sample.keys", "android.widget.FrameLayout", keyboards))
        // Switched on after the service has started.
        assertTrue(isKeyboardWindow("org.sample.other", "android.inputmethodservice.SoftInputWindow", keyboards))
    }

    @Test
    fun `apps and the settings of a keyboard are`() {
        assertFalse(isKeyboardWindow("org.sample.chat", "android.widget.FrameLayout", keyboards))
        assertFalse(isKeyboardWindow("org.sample.chat", "org.sample.chat.Main", keyboards))
        assertFalse(isKeyboardWindow("org.sample.keys", "org.sample.keys.Settings", keyboards))
    }
}
