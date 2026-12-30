package com.fractions.launcher.feature.usage

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fractions.launcher.R
import com.fractions.launcher.core.data.apps.AppCatalog
import com.fractions.launcher.core.data.settings.SettingsRepository
import com.fractions.launcher.core.data.usage.UsageRepository
import com.fractions.launcher.core.system.AppPermission
import com.fractions.launcher.core.system.Permissions
import com.fractions.launcher.core.system.SystemActions
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class UsageUiState(
    /** Every app, most used first. Null while loading. */
    val rows: List<GoalRow>? = null,
    val granted: Set<AppPermission> = emptySet(),
    val reminders: Boolean = true,
) {
    val hasAccess: Boolean get() = AppPermission.USAGE_ACCESS in granted
    val canAlert: Boolean get() = granted.canAlert
}

@HiltViewModel
class UsageViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val usage: UsageRepository,
    private val settings: SettingsRepository,
    private val system: SystemActions,
    private val permissions: Permissions,
    catalog: AppCatalog,
) : ViewModel() {
    val state: StateFlow<UsageUiState> = combine(
        catalog.apps, usage.today, usage.limits, permissions.granted, settings.settings.map { it.usageReminders },
    ) { apps, today, limits, granted, reminders ->
        UsageUiState(apps?.let { goalRows(it, today, limits.mapValues { goal -> goal.value.minutes }) }, granted, reminders)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MILLIS), UsageUiState(granted = permissions.granted.value))

    fun refresh() {
        viewModelScope.launch { usage.refresh() }
    }

    fun setGoal(packageName: String, minutes: Int) {
        viewModelScope.launch {
            usage.setLimit(packageName, minutes)
            system.toast(R.string.usage_saved, goalText(context.resources, minutes))
        }
    }

    fun clearGoal(packageName: String) {
        viewModelScope.launch {
            usage.clearLimit(packageName)
            system.toast(R.string.usage_cleared)
        }
    }

    fun setReminders(on: Boolean) {
        viewModelScope.launch { settings.update { it.copy(usageReminders = on) } }
    }

    private companion object {
        const val STOP_MILLIS = 5_000L
    }
}

/** At the limit, Fractions needs one of these two to say something. */
internal val Set<AppPermission>.canAlert: Boolean get() = AppPermission.OVERLAY in this || AppPermission.POST_NOTIFICATIONS in this
