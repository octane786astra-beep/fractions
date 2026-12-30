package com.fractions.launcher.feature.onboarding

import com.fractions.launcher.core.data.apps.AppInfo
import com.fractions.launcher.core.data.category.AppCategorizer
import com.fractions.launcher.core.data.category.AppCategory
import com.fractions.launcher.core.data.category.CategorizerApp
import kotlin.math.abs
import kotlin.math.roundToInt

/** The number of the current step is saved, so new steps may only be added at the end. */
enum class OnboardingStep { WELCOME, GUESS, REVEAL, APPS, GOALS, BREAK, WALLPAPER, ICONS, CATEGORIES, HOME }

/** The steps that the line at the top counts. The others fill the whole screen. */
internal val countedSteps = OnboardingStep.entries - setOf(OnboardingStep.WELCOME, OnboardingStep.BREAK, OnboardingStep.HOME)

internal const val MAX_DISTRACTING_APPS = 3
internal const val MAX_GUESS_HOURS = 23
internal const val MAX_GOAL_HOURS = 9
internal val minuteSteps: List<Int> = (0..<60 step 5).toList()

fun stepAt(number: Int): OnboardingStep = OnboardingStep.entries.getOrElse(number) { OnboardingStep.WELCOME }

/** Goals are skipped when no app was picked. Null after the last step. */
fun OnboardingStep.next(hasApps: Boolean): OnboardingStep? = neighbour(1, hasApps)

/** Null before the first step. */
fun OnboardingStep.previous(hasApps: Boolean): OnboardingStep? = neighbour(-1, hasApps)

private fun OnboardingStep.neighbour(direction: Int, hasApps: Boolean): OnboardingStep? {
    val step = OnboardingStep.entries.getOrNull(ordinal + direction)
    return if (step == OnboardingStep.GOALS && !hasApps) OnboardingStep.GOALS.neighbour(direction, hasApps = false) else step
}

/** What is known about the real screen time. */
sealed interface ScreenTime {
    data object NoAccess : ScreenTime
    data object Loading : ScreenTime
    data object NoData : ScreenTime
    data class Average(val minutes: Int) : ScreenTime
}

/** [days] end with today, which is not over yet and would make the average too low. */
fun averageScreenTime(days: List<Long?>): ScreenTime {
    val complete = days.dropLast(1).filterNotNull()
    return if (complete.isEmpty()) ScreenTime.NoData else ScreenTime.Average((complete.average() / 60_000).roundToInt())
}

enum class GuessResult { CLOSE, LOWER, HIGHER }

/** Compares the real time with the guess. Ten minutes off still count as right. */
fun guessResult(guess: Int, actual: Int): GuessResult = when {
    abs(guess - actual) <= 10 -> GuessResult.CLOSE
    actual < guess -> GuessResult.LOWER
    else -> GuessResult.HIGHER
}

/** Minutes a day, as full days of 24 hours in a year. */
fun daysPerYear(minutesPerDay: Int): Int = (minutesPerDay * 365 / (24f * 60)).roundToInt()

private val distracting = setOf(AppCategory.SOCIAL, AppCategory.ENTERTAINMENT, AppCategory.GAMES, AppCategory.MESSAGING)
private const val SUGGESTIONS = 6
private const val USED_MILLIS = 60_000L

/**
 * Installed apps of the kinds that take the most time, those used today first. An unused app has to be a game or a well-known one:
 * many harmless apps, such as those of phone companies, call themselves social.
 */
fun suggestedApps(apps: List<AppInfo>, today: Map<String, Long>?): List<AppInfo> {
    fun usedMillis(app: AppInfo) = today?.get(app.packageName) ?: 0L
    return apps.filter { app ->
        val category = AppCategorizer.categorize(CategorizerApp(app.packageName, app.packageName, app.label, app.systemCategory))
        category in distracting && when {
            usedMillis(app) >= USED_MILLIS -> true
            // Also the phone and the address book.
            category == AppCategory.MESSAGING -> false
            else -> category == AppCategory.GAMES || AppCategorizer.isKnown(app.packageName)
        }
    }.sortedByDescending(::usedMillis).take(SUGGESTIONS)
}

/** Leaves out apps that were uninstalled, which the list cannot show and nobody could deselect. [apps] is null while loading. */
fun stillInstalled(chosen: List<String>, apps: List<AppInfo>?): List<String> =
    if (apps == null) chosen else chosen.filter { name -> apps.any { it.packageName == name } }

/** The new choice after a tap, or null when it would be one app too many. */
fun toggledApp(chosen: List<String>, packageName: String): List<String>? = when {
    packageName in chosen -> chosen - packageName
    chosen.size >= MAX_DISTRACTING_APPS -> null
    else -> chosen + packageName
}
