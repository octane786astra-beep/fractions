package com.fractions.launcher.feature.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fractions.launcher.core.data.category.AppCategory
import com.fractions.launcher.core.data.settings.Settings
import com.fractions.launcher.core.system.AppPermission
import com.fractions.launcher.core.system.rememberHomeRequest
import com.fractions.launcher.core.ui.nav.LocalRequestPermission

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val model: OnboardingViewModel = hiltViewModel()
    val loaded by model.state.collectAsStateWithLifecycle()
    val requestPermission = LocalRequestPermission.current
    val askHome = rememberHomeRequest(model::homeRoleIntent, model::openHomeSettings, onAnswer = { if (model.isDefaultHome()) model.finish(onDone) })
    LifecycleResumeEffect(model) {
        model.refresh()
        onPauseOrDispose {}
    }
    val state = loaded ?: return
    val actions = object : OnboardingActions {
        override fun next() = model.next()
        override fun back() = model.back()
        override fun close() = model.close(onDone)
        override fun finish() = model.finish(onDone)
        override fun change(edit: (Settings) -> Settings) = model.change(edit)
        override fun setGuess(minutes: Int) = model.setGuess(minutes)
        override fun toggleApp(packageName: String) = model.toggleApp(packageName)
        override fun setGoal(packageName: String, minutes: Int) = model.setGoal(packageName, minutes)
        override fun toggleCategory(category: AppCategory) = model.toggleCategory(category)
        override fun request(permission: AppPermission) = requestPermission(permission)
        override fun askForHome() = askHome()
        override fun overwriteDrawers() = model.overwriteDrawers()
        override fun keepDrawers() {
            model.clearCategories()
            model.next()
        }
    }
    // On the first page of the first run there is nothing to go back to.
    BackHandler { if (state.step != OnboardingStep.WELCOME) actions.back() else if (state.isRepeated) actions.close() }
    OnboardingContent(state, actions)
}
