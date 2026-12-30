package com.fractions.launcher.feature.root

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import com.fractions.launcher.core.ui.LocalLongPressOwner

/**
 * True when the finger rests until the long-press time is over. It looks at events before and after the children do, because the
 * content of a card, such as another app's widget, handles touches itself. With [alsoUsed] a touch counts although the content takes it:
 * widgets take every touch, also one that only rests on a button.
 */
internal suspend fun AwaitPointerEventScope.awaitLongPress(down: PointerInputChange, alsoUsed: Boolean = false): Boolean = try {
    withTimeout(viewConfiguration.longPressTimeoutMillis) {
        while (true) {
            val change = awaitPointerEvent(PointerEventPass.Final).changes.firstOrNull { it.id == down.id } ?: break
            val usedByContent = !alsoUsed && change.previousPressed && change.isConsumed
            val moved = (change.position - down.position).getDistance() > viewConfiguration.touchSlop
            if (!change.pressed || usedByContent || moved) break
        }
    }
    false
} catch (e: PointerEventTimeoutCancellationException) {
    true
}

/** The card does not open its menu for a long press here. */
@Composable
internal fun Modifier.ownLongPress(): Modifier {
    val owner = LocalLongPressOwner.current
    return pointerInput(owner) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            owner.isTaken = true
            try {
                do {
                    val event = awaitPointerEvent(PointerEventPass.Final)
                } while (event.changes.any { it.pressed })
            } finally {
                owner.isTaken = false
            }
        }
    }
}

/**
 * Opens a menu after a long press anywhere on the element, also on its buttons. The page behind it does not notice the press.
 * [foreign]: the element holds a view of another app. Such a view gets its touches last, and none that was taken before, so here the
 * press is not taken but marked as somebody's own.
 */
@Composable
internal fun Modifier.onLongPress(foreign: Boolean = false, action: () -> Unit): Modifier {
    val current by rememberUpdatedState(action)
    val marked = if (foreign) ownLongPress() else this
    return marked.pointerInput(foreign) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            // By now the children had their turn, so they still see the press while the page does not.
            if (!foreign) awaitPointerEvent(PointerEventPass.Main).changes.forEach { if (it.id == down.id) it.consume() }
            if (!awaitLongPress(down, alsoUsed = foreign)) return@awaitEachGesture
            current()
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                event.changes.forEach { it.consume() }
            } while (event.changes.any { it.pressed })
        }
    }
}
