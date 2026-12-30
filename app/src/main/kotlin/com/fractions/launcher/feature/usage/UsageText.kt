package com.fractions.launcher.feature.usage

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.fractions.launcher.R
import com.fractions.launcher.core.ui.usageText

/** "45min", "2h" or "1h 5min". */
fun goalText(resources: Resources, minutes: Int): String {
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours == 0 -> resources.getString(R.string.usage_goal_minutes, rest)
        rest == 0 -> resources.getString(R.string.usage_goal_hours, hours)
        else -> resources.getString(R.string.usage_goal_hours_minutes, hours, rest)
    }
}

@Composable
internal fun goalText(minutes: Int): String = goalText(LocalContext.current.resources, minutes)

/** "27min today". Null when the time is unknown. */
@Composable
internal fun todayText(usedMillis: Long?): String? = when {
    usedMillis == null -> null
    usedMillis == 0L -> stringResource(R.string.usage_not_used_today)
    else -> usageText(usedMillis)?.let { stringResource(R.string.usage_today, it) } ?: stringResource(R.string.usage_today_under_minute)
}
