package com.fractions.launcher.core.ui

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Lets something on a page have its own long press. A page or a card watches the finger before its content does, or cannot be told by
 * taking the touch, because a view of another app would then not get it either.
 */
class LongPressOwner {
    /** True while a finger is on such an element. */
    var isTaken = false
}

/** One for all pages, because there is one finger that matters. */
val LocalLongPressOwner = staticCompositionLocalOf { LongPressOwner() }
