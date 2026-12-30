package com.fractions.launcher.feature.onboarding

import android.content.Intent
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fractions.launcher.R
import com.fractions.launcher.core.data.apps.AppCatalog
import com.fractions.launcher.core.data.apps.AppInfo
import com.fractions.launcher.core.data.category.AppCategory
import com.fractions.launcher.core.data.onboarding.OnboardingChoices
import com.fractions.launcher.core.data.settings.Settings
import com.fractions.launcher.core.data.settings.SettingsRepository
import com.fractions.launcher.core.data.tiles.TilesRepository
import com.fractions.launcher.core.data.usage.UsageRepository
import com.fractions.launcher.core.system.AppPermission
import com.fractions.launcher.core.system.Permissions
import com.fractions.launcher.core.system.SystemActions
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class OnboardingUiState(
    val settings: Settings = Settings(),
    /** One entry per package. Null while loading. */
    val apps: List<AppInfo>? = null,
    val suggested: List<AppInfo> = emptyList(),
    val screenTime: ScreenTime = ScreenTime.NoAccess,
    /** Minutes by package name. */
    val goals: Map<String, Int> = emptyMap(),
    val granted: Set<AppPermission> = emptySet(),
    val categories: Set<AppCategory> = emptySet(),
    val isDefaultHome: Boolean = false,
) {
    val step: OnboardingStep get() = stepAt(settings.onboardingStep)

    /** Opened again from settings, so there is a home screen to return to. */
    val isRepeated: Boolean get() = settings.onboardingDone
    val distractingApps: List<AppInfo> get() = settings.distractingApps.mapNotNull { name -> apps?.firstOrNull { it.packageName == name } }
}

/** Everything onboarding can do. The defaults do nothing, which is what previews need. */
interface OnboardingActions {
    fun next() {}
    fun back() {}
    fun close() {}
    fun finish() {}
    fun change(edit: (Settings) -> Settings) {}
    fun setGuess(minutes: Int) {}
    fun toggleApp(packageName: String) {}
    fun setGoal(packageName: String, minutes: Int) {}
    fun toggleCategory(category: AppCategory) {}
    fun overwriteDrawers() {}
    fun keepDrawers() {}
    fun request(permission: AppPermission) {}
    fun askForHome() {}
}

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val repository: SettingsRepository,
    private val usage: UsageRepository,
    private val tiles: TilesRepository,
    private val choices: OnboardingChoices,
    private val permissions: Permissions,
    private val system: SystemActions,
    private val catalog: AppCatalog,
) : ViewModel() {
    private val categories = MutableStateFlow<Set<AppCategory>>(emptySet())
    private val isDefaultHome = MutableStateFlow(false)
    private var isFinishing = false

    /** The guess on the wheels, until it is stored. */
    private var newGuess: Int? = null
    private var guessWrite: Job? = null
    /** By package name. */
    private val goalWrites = HashMap<String, Job>()

    private class AppData(val apps: List<AppInfo>?, val suggested: List<AppInfo>, val goals: Map<String, Int>, val screenTime: ScreenTime)

    private val screenTime: Flow<ScreenTime> = permissions.granted
        .map { AppPermission.USAGE_ACCESS in it }.distinctUntilChanged()
        .map { hasAccess -> if (hasAccess) averageScreenTime(usage.lastDays(DAYS + 1)) else ScreenTime.NoAccess }
        .onStart { emit(ScreenTime.Loading) }

    private val appData: Flow<AppData> = combine(catalog.apps, usage.today, usage.limits, screenTime) { apps, today, limits, time ->
        val unique = apps?.distinctBy { it.packageName }
        AppData(unique, suggestedApps(unique.orEmpty(), today), limits.mapValues { it.value.minutes }, time)
    }

    /** Null until the saved step has been read. */
    val state: StateFlow<OnboardingUiState?> = combine(
        repository.settings, appData, permissions.granted, categories, isDefaultHome,
    ) { settings, data, granted, chosen, isHome ->
        OnboardingUiState(settings, data.apps, data.suggested, data.screenTime, data.goals, granted, chosen, isHome)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MILLIS), null)

    init {
        viewModelScope.launch { categories.value = choices.categories().orEmpty() }
    }

    /** Call this whenever the screen comes back to the front, because permissions are given on pages of Android. */
    fun refresh() {
        permissions.refresh()
        isDefaultHome.value = system.isDefaultHome()
        viewModelScope.launch { usage.refresh() }
    }

    fun next() = move { step, hasApps -> step.next(hasApps) }
    fun back() = move { step, hasApps -> step.previous(hasApps) }

    private fun move(target: (OnboardingStep, Boolean) -> OnboardingStep?) {
        // The next step shows the guess, so it cannot wait for the wheels.
        val guess = newGuess
        change { settings ->
            val step = target(stepAt(settings.onboardingStep), stillInstalled(settings.distractingApps, catalog.apps.value).isNotEmpty())
            settings.copy(onboardingStep = step?.ordinal ?: settings.onboardingStep, guessedMinutes = guess ?: settings.guessedMinutes)
        }
    }

    fun change(edit: (Settings) -> Settings) {
        viewModelScope.launch { repository.update(edit) }
    }

    /** The wheels report every value they pass. Only the one they stop at is stored. */
    fun setGuess(minutes: Int) {
        newGuess = minutes
        guessWrite?.cancel()
        guessWrite = viewModelScope.launch {
            delay(WHEEL_MILLIS)
            repository.update { it.copy(guessedMinutes = minutes) }
            newGuess = null
        }
    }

    fun toggleApp(packageName: String) {
        viewModelScope.launch {
            val chosen = toggledApp(stillInstalled(repository.current().distractingApps, catalog.apps.value), packageName)
            if (chosen == null) system.toast(R.string.onboarding_apps_more) else repository.update { it.copy(distractingApps = chosen) }
        }
    }

    /** Waits for the wheels like [setGuess]. */
    fun setGoal(packageName: String, minutes: Int) {
        goalWrites[packageName]?.cancel()
        goalWrites[packageName] = viewModelScope.launch {
            delay(WHEEL_MILLIS)
            if (minutes > 0) usage.setLimit(packageName, minutes) else usage.clearLimit(packageName)
        }
    }

    fun toggleCategory(category: AppCategory) = setCategories(categories.value.let { if (category in it) it - category else it + category })
    fun clearCategories() = setCategories(emptySet())

    private fun setCategories(chosen: Set<AppCategory>) {
        categories.value = chosen
        viewModelScope.launch { choices.setCategories(chosen.ifEmpty { null }) }
    }

    /** Replaces the drawers right after the question. A choice left for [finish] could replace a layout made much later, without a warning. */
    fun overwriteDrawers() {
        val chosen = categories.value
        viewModelScope.launch {
            tiles.autoCategorize(chosen)
            choices.setCategories(null)
            next()
        }
    }

    fun homeRoleIntent(): Intent? = system.homeRoleIntent()
    fun openHomeSettings() = system.openHomeSettings()
    fun isDefaultHome(): Boolean = system.isDefaultHome()

    /** A choice is left here only when there were no drawers to replace. Without one, a new user gets all categories. */
    fun finish(onDone: () -> Unit) {
        if (isFinishing) return
        isFinishing = true
        viewModelScope.launch {
            val chosen = choices.categories()
            if (chosen != null) {
                tiles.autoCategorize(chosen)
            } else if (!repository.current().layoutCreated) {
                tiles.autoCategorize()
            }
            leave(onDone)
        }
    }

    /** Leaves a repeated run. The drawers change only if the user already agreed to overwrite them. */
    fun close(onDone: () -> Unit) {
        viewModelScope.launch { leave(onDone) }
    }

    private suspend fun leave(onDone: () -> Unit) {
        choices.setCategories(null)
        repository.update { it.copy(onboardingDone = true) }
        onDone()
        // Going to the first step at once would show it while the screen is closing.
        delay(CLOSING_MILLIS)
        repository.update { it.copy(onboardingStep = 0) }
        categories.value = emptySet()
        isFinishing = false
    }

    private companion object {
        const val DAYS = 7
        const val CLOSING_MILLIS = 500L
        const val STOP_MILLIS = 5_000L
        const val WHEEL_MILLIS = 250L
    }
}
