package com.fractions.launcher.core.system

import android.app.Activity
import android.content.Intent
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/** Nobody reads and answers a question this fast. */
private const val UNSEEN_MILLIS = 500L

/**
 * Returns a function that asks to become the home app. [question] is [SystemActions.homeRoleIntent]. Where Android has no question,
 * and after two refusals, when it refuses by itself without asking, the page with all home apps opens instead.
 */
@Composable
fun rememberHomeRequest(question: () -> Intent?, openSettings: () -> Unit, onAnswer: () -> Unit = {}): () -> Unit {
    var askedAt by remember { mutableLongStateOf(0L) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val wasShown = SystemClock.elapsedRealtime() - askedAt > UNSEEN_MILLIS
        if (result.resultCode != Activity.RESULT_OK && !wasShown) openSettings()
        onAnswer()
    }
    return {
        val intent = question()
        if (intent == null) {
            openSettings()
        } else {
            askedAt = SystemClock.elapsedRealtime()
            launcher.launch(intent)
        }
    }
}
