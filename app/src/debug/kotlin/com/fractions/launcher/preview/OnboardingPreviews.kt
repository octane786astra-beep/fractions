package com.fractions.launcher.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.fractions.launcher.core.data.category.AppCategory
import com.fractions.launcher.core.data.settings.Settings
import com.fractions.launcher.core.system.AppPermission
import com.fractions.launcher.core.theme.ThemeMode
import com.fractions.launcher.feature.onboarding.OnboardingActions
import com.fractions.launcher.feature.onboarding.OnboardingContent
import com.fractions.launcher.feature.onboarding.OnboardingQuestion
import com.fractions.launcher.feature.onboarding.OnboardingStep
import com.fractions.launcher.feature.onboarding.OnboardingUiState
import com.fractions.launcher.feature.onboarding.ScreenTime

private object NoOnboardingActions : OnboardingActions

private val Distracting = SampleApps.named("Flick", "Movie Night")

private val State = OnboardingUiState(
    settings = Settings(distractingApps = Distracting.map { it.packageName }),
    apps = SampleApps.all,
    suggested = SampleApps.named("Flick", "Movie Night", "Chatter", "Puzzle Quest"),
    screenTime = ScreenTime.Average(245),
    goals = mapOf(Distracting.first().packageName to 45),
    granted = setOf(AppPermission.USAGE_ACCESS),
    categories = setOf(AppCategory.CREATIVITY, AppCategory.LIFESTYLE, AppCategory.MESSAGING),
)

@Composable
private fun Show(step: OnboardingStep, state: OnboardingUiState = State, ask: OnboardingQuestion? = null) =
    OnboardingContent(state.copy(settings = state.settings.copy(onboardingStep = step.ordinal)), NoOnboardingActions, ask = ask)

@Preview(device = PHONE)
@Composable
fun OnboardingWelcomeDark() = PhonePreview(ThemeMode.DARK) { Show(OnboardingStep.WELCOME) }

// Onboarding is dark in every theme, so the four phones show four different steps.

/** Guess, distracting apps, goals, "Almost there". */
@Preview(device = FOUR_PHONES)
@Composable
fun OnboardingFirstHalf() = FourThemes { mode ->
    when (mode) {
        ThemeMode.DARK -> Show(OnboardingStep.GUESS)
        ThemeMode.LIGHT -> Show(OnboardingStep.APPS)
        ThemeMode.SUN -> Show(OnboardingStep.GOALS)
        ThemeMode.FOCUS -> Show(OnboardingStep.BREAK)
    }
}

/** The real screen time: usage access not granted, no data, higher than the guess, right guess. */
@Preview(device = FOUR_PHONES)
@Composable
fun OnboardingReveal() = FourThemes { mode ->
    val time = when (mode) {
        ThemeMode.DARK -> ScreenTime.NoAccess
        ThemeMode.LIGHT -> ScreenTime.NoData
        ThemeMode.SUN -> ScreenTime.Average(245)
        ThemeMode.FOCUS -> ScreenTime.Average(184)
    }
    Show(OnboardingStep.REVEAL, State.copy(screenTime = time))
}

/** Wallpaper, icons, categories, home app. */
@Preview(device = FOUR_PHONES)
@Composable
fun OnboardingSecondHalf() = FourThemes { mode ->
    when (mode) {
        ThemeMode.DARK -> Show(OnboardingStep.WALLPAPER)
        ThemeMode.LIGHT -> Show(OnboardingStep.ICONS)
        ThemeMode.SUN -> Show(OnboardingStep.CATEGORIES)
        ThemeMode.FOCUS -> Show(OnboardingStep.HOME)
    }
}

/** The two questions, no apps loaded yet, and Fractions already being the home app in a repeated run. */
@Preview(device = FOUR_PHONES)
@Composable
fun OnboardingQuestions() = FourThemes { mode ->
    val repeated = State.copy(settings = State.settings.copy(onboardingDone = true, layoutCreated = true))
    when (mode) {
        ThemeMode.DARK -> Show(OnboardingStep.CATEGORIES, repeated, OnboardingQuestion.OVERWRITE_DRAWERS)
        ThemeMode.LIGHT -> Show(OnboardingStep.HOME, ask = OnboardingQuestion.SKIP_HOME)
        ThemeMode.SUN -> Show(OnboardingStep.APPS, OnboardingUiState())
        ThemeMode.FOCUS -> Show(OnboardingStep.HOME, repeated.copy(isDefaultHome = true))
    }
}
