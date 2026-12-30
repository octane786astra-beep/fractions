package com.fractions.launcher.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.fractions.launcher.R
import com.fractions.launcher.core.data.usage.UsageDuration
import com.fractions.launcher.core.data.usage.UsageMath

/** "27min", "2h 0", "2h 5", or null when there is nothing to show. */
@Composable
fun usageText(millis: Long): String? = when (val d = UsageMath.duration(millis)) {
    null -> null
    is UsageDuration.Minutes -> stringResource(R.string.usage_minutes, d.minutes)
    is UsageDuration.Hours -> stringResource(R.string.usage_hours, d.hours)
    is UsageDuration.HoursMinutes -> stringResource(R.string.usage_hours_minutes, d.hours, d.minutes)
}
