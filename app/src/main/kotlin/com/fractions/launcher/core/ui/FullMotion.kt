package com.fractions.launcher.core.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.preferredFrameRate

/** The highest rate of today's phones. A display that cannot do it uses its own highest. */
private const val FULL_RATE = 120f

/**
 * For content that fades, slides or turns by itself. Android draws such changes at 60 frames a second unless the user has just touched
 * the screen. The wish counts only in frames in which the content really changes, so a still screen can go on saving power.
 * Content that is moved by layout or scrolling needs no wish.
 */
fun Modifier.fullMotion(): Modifier = preferredFrameRate(FULL_RATE)
