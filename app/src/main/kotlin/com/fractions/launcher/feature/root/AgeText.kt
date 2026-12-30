package com.fractions.launcher.feature.root

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import com.fractions.launcher.R

/** How old a saved answer is. [savedAt] is in milliseconds, [now] in seconds. */
@Composable
internal fun ageText(savedAt: Long, now: Long): String {
    val minutes = ((now - savedAt / 1000) / 60).coerceAtLeast(0).toInt()
    return when {
        minutes < 60 -> pluralStringResource(R.plurals.root_age_minutes, minutes, minutes)
        minutes < 24 * 60 -> pluralStringResource(R.plurals.root_age_hours, minutes / 60, minutes / 60)
        else -> pluralStringResource(R.plurals.root_age_days, minutes / (24 * 60), minutes / (24 * 60))
    }
}
