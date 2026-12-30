package com.fractions.launcher.feature.usage

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fractions.launcher.R
import com.fractions.launcher.core.system.AppPermission
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.AppIcon
import com.fractions.launcher.core.ui.EmptyMessage
import com.fractions.launcher.core.ui.FractionsIconButton
import com.fractions.launcher.core.ui.FractionsSwitch
import com.fractions.launcher.core.ui.FractionsTextField
import com.fractions.launcher.core.ui.PermissionCard
import com.fractions.launcher.core.ui.icons.FractionsIcons
import com.fractions.launcher.core.ui.keyboardOrNavigationHeight
import com.fractions.launcher.core.ui.statusBarHeight

private object GoalsSize {
    val AppIcon = 32.dp
    val GoalIcon = 18.dp
}

private const val GOAL_ALPHA = 0.7f

/** The goals that exist, then every app to set another one. */
@Composable
fun UsageGoalsContent(
    state: UsageUiState,
    onApp: (GoalRow) -> Unit,
    onReminders: (Boolean) -> Unit,
    onRequest: (AppPermission) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var alphabetical by rememberSaveable { mutableStateOf(false) }
    val rows = state.rows
    val goals = remember(rows) { rows.orEmpty().filter { it.goalMinutes != null } }
    val found = remember(rows, query, alphabetical) { rows.orEmpty().filtered(query, alphabetical) }
    Column(modifier.fillMaxSize().padding(top = statusBarHeight())) {
        Row(Modifier.fillMaxWidth().padding(Space.x8), verticalAlignment = Alignment.CenterVertically) {
            FractionsIconButton(FractionsIcons.Back, stringResource(R.string.back), onClose)
            Text(stringResource(R.string.usage_title), Modifier.semantics { heading() }, style = FractionsType.pageTitle, color = FractionsTheme.colors.title)
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = Space.x24, end = Space.x24, bottom = keyboardOrNavigationHeight() + Space.x16),
        ) {
            if (!state.hasAccess) {
                item(key = "access") {
                    PermissionCard(
                        stringResource(R.string.usage_access_missing), stringResource(R.string.usage_access_missing_text),
                        stringResource(R.string.grant_access), { onRequest(AppPermission.USAGE_ACCESS) }, icon = FractionsIcons.Hourglass,
                    )
                }
            }
            item(key = "reminders") {
                SwitchRow(stringResource(R.string.usage_reminders), stringResource(R.string.usage_reminders_text), state.reminders, onReminders)
            }
            if (rows != null) {
                goalItems(goals, onApp)
                if (goals.isNotEmpty() && state.hasAccess) betterAlerts(state.granted, onRequest)
                item(key = "all") { SectionTitle(stringResource(R.string.usage_all_apps)) }
                item(key = "search") { FractionsTextField(query, { query = it }, stringResource(R.string.usage_search)) }
                item(key = "order") { SwitchRow(stringResource(R.string.usage_alphabetical), null, alphabetical) { alphabetical = it } }
                if (found.isEmpty()) item(key = "none") { EmptyMessage(stringResource(R.string.usage_no_apps)) }
                items(found, key = { "app ${it.key}" }, contentType = { "app" }) { row -> AppRow(row, { onApp(row) }) }
            }
        }
    }
}

private fun LazyListScope.goalItems(goals: List<GoalRow>, onApp: (GoalRow) -> Unit) {
    item(key = "goals") { SectionTitle(stringResource(R.string.usage_your_goals)) }
    if (goals.isEmpty()) {
        item(key = "no goals") {
            EmptyMessage(stringResource(R.string.usage_no_goals), text = stringResource(R.string.usage_no_goals_text), icon = FractionsIcons.Hourglass)
        }
    }
    items(goals, key = { "goal ${it.key}" }, contentType = { "app" }) { row -> AppRow(row, { onApp(row) }) }
}

/** Permissions that are not needed, but without which the alerts come later or as plain notifications. */
private fun LazyListScope.betterAlerts(granted: Set<AppPermission>, onRequest: (AppPermission) -> Unit) {
    val missing = goalPermissions.filter { it.permission !in granted }
        // Notifications matter only as long as the sheet cannot be shown.
        .filterNot { it.permission == AppPermission.POST_NOTIFICATIONS && AppPermission.OVERLAY in granted }
    if (missing.isEmpty()) return
    item(key = "better") { SectionTitle(stringResource(R.string.usage_better_alerts)) }
    items(missing, key = { "permission ${it.permission}" }) { item -> PermissionRow(item, granted = false) { onRequest(item.permission) } }
}

@Composable
private fun SectionTitle(text: String) = Text(
    text, Modifier.padding(top = Space.x24, bottom = Space.x12).semantics { heading() },
    style = FractionsType.cardTitle, color = FractionsTheme.colors.title,
)

@Composable
private fun SwitchRow(title: String, text: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    val colors = FractionsTheme.colors
    Row(
        Modifier.fillMaxWidth().clip(Shapes.medium)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = Space.x48).padding(vertical = Space.x10),
        Arrangement.spacedBy(Space.x16), Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(Space.x4)) {
            Text(title, style = FractionsType.settingsEntry, color = colors.title)
            if (text != null) Text(text, style = FractionsType.bodySmall, color = colors.description)
        }
        FractionsSwitch(checked, Modifier.clearAndSetSemantics {})
    }
}

@Composable
private fun AppRow(row: GoalRow, onClick: () -> Unit) {
    val colors = FractionsTheme.colors
    Row(
        Modifier.fillMaxWidth().clip(Shapes.medium).clickable(role = Role.Button, onClick = onClick).padding(vertical = Space.x12),
        Arrangement.spacedBy(Space.x16), Alignment.CenterVertically,
    ) {
        AppIcon(row.key, row.label, colors.title, GoalsSize.AppIcon)
        Column(Modifier.weight(1f), Arrangement.spacedBy(Space.x2)) {
            Text(row.label, style = FractionsType.settingsEntry, color = colors.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            todayText(row.usedMillis)?.let { Text(it, style = FractionsType.bodySmall, color = colors.description, maxLines = 1) }
        }
        if (row.goalMinutes != null) GoalBadge(row.goalMinutes)
    }
}

@Composable
private fun GoalBadge(minutes: Int) {
    val color = FractionsTheme.colors.title.copy(alpha = GOAL_ALPHA)
    val time = goalText(minutes)
    val description = stringResource(R.string.usage_daily_limit, time)
    Column(
        Modifier.clearAndSetSemantics { contentDescription = description },
        Arrangement.spacedBy(Space.x2), Alignment.CenterHorizontally,
    ) {
        Icon(FractionsIcons.Hourglass, null, Modifier.size(GoalsSize.GoalIcon), color)
        Text(time, style = FractionsType.small, color = color, maxLines = 1)
    }
}
