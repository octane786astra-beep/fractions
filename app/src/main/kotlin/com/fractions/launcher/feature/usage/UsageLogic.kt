package com.fractions.launcher.feature.usage

import androidx.compose.runtime.Immutable
import com.fractions.launcher.core.data.apps.AppInfo
import com.fractions.launcher.core.data.apps.AppKey

/** An app with its time and its goal. */
@Immutable
data class GoalRow(
    val key: AppKey,
    val label: String,
    /** Null while usage access is off. */
    val usedMillis: Long?,
    val goalMinutes: Int?,
)

const val MAX_GOAL_HOURS = 9
private const val MINUTE_STEP = 5

/** Steps of five minutes. [withOneMinute] adds the short goal that debug builds need for the demo. */
fun minuteChoices(withOneMinute: Boolean): List<Int> =
    (0..<60 step MINUTE_STEP).toList().let { steps -> if (withOneMinute) listOf(0, 1) + steps.drop(1) else steps }

/** Goals count per package, so an app with several entries, or one in a work profile, appears once. Most used first. */
fun goalRows(apps: List<AppInfo>, today: Map<String, Long>?, goals: Map<String, Int>): List<GoalRow> =
    apps.distinctBy { it.packageName }
        .map { app -> GoalRow(app.key, app.label, today?.let { it[app.packageName] ?: 0L }, goals[app.packageName]) }
        .sortedWith(compareByDescending<GoalRow> { it.usedMillis ?: 0L }.thenBy { it.label.lowercase() })

fun List<GoalRow>.filtered(query: String, alphabetical: Boolean): List<GoalRow> {
    val found = filter { it.label.contains(query.trim(), ignoreCase = true) }
    return if (alphabetical) found.sortedBy { it.label.lowercase() } else found
}
