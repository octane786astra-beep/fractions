package com.fractions.launcher.feature.usage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.fractions.launcher.BuildConfig
import com.fractions.launcher.R
import com.fractions.launcher.core.system.AppPermission
import com.fractions.launcher.core.theme.Dimens
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.FractionsButton
import com.fractions.launcher.core.ui.FractionsSwitch
import com.fractions.launcher.core.ui.TimeWheels
import com.fractions.launcher.core.ui.WheelLabels
import com.fractions.launcher.core.ui.icons.FractionsIcons

private const val DEFAULT_GOAL_MINUTES = 60

/** Wheels for the daily limit of one app. [goalMinutes] is null when it has none yet. */
@Composable
fun ColumnScope.GoalPicker(
    label: String,
    goalMinutes: Int?,
    usedMillis: Long?,
    onSave: (Int) -> Unit,
    onDelete: () -> Unit,
    onCancel: () -> Unit,
) {
    val colors = FractionsTheme.colors
    var minutes by remember(goalMinutes) { mutableIntStateOf(goalMinutes ?: DEFAULT_GOAL_MINUTES) }
    SheetText(
        stringResource(if (goalMinutes == null) R.string.usage_set_title else R.string.usage_edit_title),
        stringResource(R.string.usage_set_text, label),
    )
    todayText(usedMillis)?.let {
        Text(it, Modifier.padding(top = Space.x4).align(Alignment.CenterHorizontally), style = FractionsType.bodyMedium, color = colors.title)
    }
    // The wheels take a value only when they appear. The goal may be loaded a moment later.
    key(goalMinutes) {
        TimeWheels(
            minutes = minutes,
            onChange = { minutes = it },
            labels = wheelLabels(),
            maxHours = MAX_GOAL_HOURS,
            minuteChoices = remember { minuteChoices(withOneMinute = BuildConfig.TEST_BUILD) },
            modifier = Modifier.padding(vertical = Space.x20),
        )
    }
    FractionsButton(stringResource(R.string.usage_okay), { onSave(minutes) }, Modifier.fillMaxWidth(), enabled = minutes > 0)
    Row(Modifier.fillMaxWidth().padding(top = Space.x10), Arrangement.spacedBy(Space.x8)) {
        if (goalMinutes != null) FractionsButton(stringResource(R.string.delete), onDelete, Modifier.weight(1f), filled = false)
        FractionsButton(stringResource(R.string.cancel), onCancel, Modifier.weight(1f), filled = false)
    }
}

/** Shown before a goal is set while Fractions cannot count the time, or cannot alert. Only usage access is required to go on. */
@Composable
fun ColumnScope.GoalPermissions(granted: Set<AppPermission>, onRequest: (AppPermission) -> Unit, onDone: () -> Unit) {
    SheetText(stringResource(R.string.usage_enable_title), stringResource(R.string.usage_enable_text))
    Spacer(Modifier.height(Space.x20))
    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
        goalPermissions.forEach { PermissionRow(it, it.permission in granted) { onRequest(it.permission) } }
    }
    if (!granted.canAlert) {
        Text(
            stringResource(R.string.usage_no_alert), Modifier.padding(top = Space.x12).align(Alignment.CenterHorizontally),
            style = FractionsType.bodySmall, color = FractionsTheme.colors.title, textAlign = TextAlign.Center,
        )
    }
    FractionsButton(
        stringResource(R.string.done), onDone, Modifier.fillMaxWidth().padding(top = Space.x20),
        enabled = AppPermission.USAGE_ACCESS in granted,
    )
}

@Composable
private fun ColumnScope.SheetText(title: String, text: String) {
    val colors = FractionsTheme.colors
    Text(
        title, Modifier.align(Alignment.CenterHorizontally).semantics { heading() },
        style = FractionsType.sheetTitle, color = colors.title, textAlign = TextAlign.Center,
    )
    Text(
        text, Modifier.padding(top = Space.x16).align(Alignment.CenterHorizontally),
        style = FractionsType.bodySmall, color = colors.description, textAlign = TextAlign.Center,
    )
}

@Composable
private fun wheelLabels() = WheelLabels(
    hours = stringResource(R.string.usage_wheel_hours),
    minutes = stringResource(R.string.usage_wheel_minutes),
    hourUnit = stringResource(R.string.usage_unit_hours),
    minuteUnit = stringResource(R.string.usage_unit_minutes),
)

internal class GoalPermission(val permission: AppPermission, val icon: ImageVector, val title: Int, val text: Int)

internal val goalPermissions = listOf(
    GoalPermission(AppPermission.USAGE_ACCESS, FractionsIcons.Hourglass, R.string.usage_access_title, R.string.usage_access_text),
    GoalPermission(AppPermission.OVERLAY, FractionsIcons.Layers, R.string.usage_overlay_title, R.string.usage_overlay_text),
    GoalPermission(AppPermission.POST_NOTIFICATIONS, FractionsIcons.Alert, R.string.usage_notifications_title, R.string.usage_notifications_text),
    GoalPermission(AppPermission.ACCESSIBILITY, FractionsIcons.Eye, R.string.usage_accessibility_title, R.string.usage_accessibility_text),
)

/** The whole row is the switch. Android grants the permission on a page of its own. */
@Composable
internal fun PermissionRow(item: GoalPermission, granted: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = FractionsTheme.colors
    Row(
        modifier.fillMaxWidth().clip(Shapes.medium)
            .toggleable(value = granted, role = Role.Switch, onValueChange = { onClick() })
            .heightIn(min = Space.x64).padding(vertical = Space.x8),
        Arrangement.spacedBy(Space.x16), Alignment.CenterVertically,
    ) {
        Icon(item.icon, null, Modifier.size(Dimens.iconSmall), colors.icon)
        Column(Modifier.weight(1f), Arrangement.spacedBy(Space.x4)) {
            Text(stringResource(item.title), style = FractionsType.settingsEntry, color = colors.title)
            Text(stringResource(item.text), style = FractionsType.bodySmall, color = colors.description)
        }
        FractionsSwitch(granted, Modifier.clearAndSetSemantics {})
    }
}
