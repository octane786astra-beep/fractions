package com.fractions.launcher.core.system

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable

/** What the user is told when an app comes close to its daily goal, or reaches it. */
@Immutable
data class LimitAlert(
    val packageName: String,
    val label: String,
    /** Null when the goal is reached. */
    val minutesLeft: Int? = null,
)

enum class LimitAction { GO_HOME, SNOOZE, CONTINUE, STOP_REMINDERS }

/** The sheet that [LimitOverlay] shows. Drawn by feature/usage, which core cannot import. */
interface LimitSheetContent {
    /** Slides out when [visible] turns false, then calls [onHidden]. */
    @Composable
    fun Content(alert: LimitAlert, visible: Boolean, onAction: (LimitAction) -> Unit, onHidden: () -> Unit)
}
