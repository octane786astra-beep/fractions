package com.fractions.launcher.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.fractions.launcher.core.system.AppPermission
import com.fractions.launcher.core.system.LimitAlert
import com.fractions.launcher.core.theme.ThemeMode
import com.fractions.launcher.core.ui.FractionsSheet
import com.fractions.launcher.core.ui.nav.HomePage
import com.fractions.launcher.feature.usage.GoalPermissions
import com.fractions.launcher.feature.usage.GoalPicker
import com.fractions.launcher.feature.usage.LimitSheet
import com.fractions.launcher.feature.usage.UsageGoalsContent
import com.fractions.launcher.feature.usage.UsageUiState
import com.fractions.launcher.feature.usage.goalRows

private const val MINUTE = 60_000L

private fun packageOf(name: String) = SampleApps.named(name).single().packageName

private val Rows = goalRows(
    SampleApps.all,
    today = mapOf(packageOf("Flick") to 83 * MINUTE, packageOf("Chatter") to 41 * MINUTE, packageOf("Movie Night") to 12 * MINUTE),
    goals = mapOf(packageOf("Flick") to 90, packageOf("Movie Night") to 45),
)

private val AllGranted = UsageUiState(Rows, AppPermission.entries.toSet())

@Composable
private fun Goals(state: UsageUiState) = UsageGoalsContent(state, {}, {}, {}, {})

@Preview(device = PHONE)
@Composable
fun UsageGoalsDark() = PhonePreview(ThemeMode.DARK, blur = 1f) { Goals(AllGranted) }

/** Light: usage access is off. Sun: no goals. Focus: only usage access is on. */
@Preview(device = FOUR_PHONES)
@Composable
fun UsageGoalsAll() = FourThemes(blur = 1f) { mode ->
    Goals(
        when (mode) {
            ThemeMode.DARK -> AllGranted
            ThemeMode.LIGHT -> UsageUiState(goalRows(SampleApps.all, today = null, goals = emptyMap()))
            ThemeMode.SUN -> AllGranted.copy(rows = Rows.map { it.copy(goalMinutes = null) }, reminders = false)
            ThemeMode.FOCUS -> AllGranted.copy(granted = setOf(AppPermission.USAGE_ACCESS))
        },
    )
}

@Preview(device = PHONE)
@Composable
fun GoalPickerDark() = PhonePreview(ThemeMode.DARK) {
    PagePreview(HomePage.TILES) {}
    FractionsSheet(true, {}) { GoalPicker("Flick", goalMinutes = 90, usedMillis = 83 * MINUTE, {}, {}, {}) }
}

/** Light and Focus: usage access has to be granted first. Sun: a new goal. */
@Preview(device = FOUR_PHONES)
@Composable
fun GoalPickerAll() = FourThemes { mode ->
    PagePreview(HomePage.TILES) {}
    FractionsSheet(true, {}) {
        when (mode) {
            ThemeMode.DARK -> GoalPicker("Flick", goalMinutes = 90, usedMillis = 83 * MINUTE, {}, {}, {})
            ThemeMode.LIGHT -> GoalPermissions(emptySet(), {}, {})
            ThemeMode.SUN -> GoalPicker("Flick", goalMinutes = null, usedMillis = 0, {}, {}, {})
            ThemeMode.FOCUS -> GoalPermissions(setOf(AppPermission.USAGE_ACCESS, AppPermission.OVERLAY), {}, {})
        }
    }
}

@Preview(device = PHONE)
@Composable
fun LimitReachedDark() = PhonePreview(ThemeMode.DARK) { LimitSheet(LimitAlert(packageOf("Flick"), "Flick"), visible = true, {}, {}) }

/** Light and Focus show the warning five minutes before the limit. */
@Preview(device = FOUR_PHONES)
@Composable
fun LimitSheetAll() = FourThemes { mode ->
    val minutesLeft = if (mode == ThemeMode.LIGHT || mode == ThemeMode.FOCUS) 5 else null
    LimitSheet(LimitAlert(packageOf("Flick"), "Flick", minutesLeft), visible = true, {}, {})
}
