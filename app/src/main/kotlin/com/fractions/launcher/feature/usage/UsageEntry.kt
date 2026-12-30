package com.fractions.launcher.feature.usage

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fractions.launcher.core.ui.FractionsSheet
import com.fractions.launcher.core.ui.nav.Destination
import com.fractions.launcher.core.ui.nav.LocalNavigate
import com.fractions.launcher.core.ui.nav.LocalRequestPermission

@Composable
fun UsageGoalSheet(target: Destination.UsageGoal?, onDismiss: () -> Unit) {
    val model: UsageViewModel = hiltViewModel()
    val state by model.state.collectAsStateWithLifecycle()
    LaunchedEffect(target) { if (target != null) model.refresh() }
    // The last app stays while the sheet slides out.
    var last by remember { mutableStateOf(target) }
    if (target != null) last = target
    FractionsSheet(target != null, onDismiss) { last?.let { GoalSteps(it, state, model, onDismiss) } }
}

@Composable
private fun ColumnScope.GoalSteps(app: Destination.UsageGoal, state: UsageUiState, model: UsageViewModel, onDismiss: () -> Unit) {
    var askFirst by remember(app) { mutableStateOf(!state.hasAccess || !state.canAlert) }
    if (askFirst) {
        GoalPermissions(state.granted, LocalRequestPermission.current, onDone = { askFirst = false })
        return
    }
    // Read once, so that nothing changes while the sheet slides out after saving.
    val row = remember(app, state.rows != null) { state.rows?.firstOrNull { it.key.packageName == app.packageName } }
    GoalPicker(
        label = app.label,
        goalMinutes = row?.goalMinutes,
        usedMillis = row?.usedMillis,
        onSave = { minutes ->
            model.setGoal(app.packageName, minutes)
            onDismiss()
        },
        onDelete = {
            model.clearGoal(app.packageName)
            onDismiss()
        },
        onCancel = onDismiss,
    )
}

@Composable
fun UsageGoalsScreen(onClose: () -> Unit) {
    val model: UsageViewModel = hiltViewModel()
    val state by model.state.collectAsStateWithLifecycle()
    val navigate = LocalNavigate.current
    LaunchedEffect(model) { model.refresh() }
    UsageGoalsContent(
        state = state,
        onApp = { navigate(Destination.UsageGoal(it.key.packageName, it.label, it.key)) },
        onReminders = model::setReminders,
        onRequest = LocalRequestPermission.current,
        onClose = onClose,
    )
}
