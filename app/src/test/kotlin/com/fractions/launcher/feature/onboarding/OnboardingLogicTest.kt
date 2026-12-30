package com.fractions.launcher.feature.onboarding

import com.fractions.launcher.core.data.apps.AppInfo
import com.fractions.launcher.core.data.apps.AppKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OnboardingLogicTest {
    @Test
    fun `goals are skipped in both directions without apps`() {
        assertEquals(OnboardingStep.GOALS, OnboardingStep.APPS.next(hasApps = true))
        assertEquals(OnboardingStep.BREAK, OnboardingStep.APPS.next(hasApps = false))
        assertEquals(OnboardingStep.APPS, OnboardingStep.BREAK.previous(hasApps = false))
    }

    @Test
    fun `there is nothing before the first and after the last step`() {
        assertNull(OnboardingStep.WELCOME.previous(hasApps = true))
        assertNull(OnboardingStep.HOME.next(hasApps = true))
    }

    @Test
    fun `an unknown saved step starts again`() {
        assertEquals(OnboardingStep.WELCOME, stepAt(99))
        assertEquals(OnboardingStep.WELCOME, stepAt(-1))
        assertEquals(OnboardingStep.ICONS, stepAt(OnboardingStep.ICONS.ordinal))
    }

    @Test
    fun `the average leaves out today and days without data`() {
        val hour = 3_600_000L
        assertEquals(ScreenTime.Average(180), averageScreenTime(listOf(null, 2 * hour, 4 * hour, hour)))
        assertEquals(ScreenTime.NoData, averageScreenTime(listOf(null, null, hour)))
        assertEquals(ScreenTime.NoData, averageScreenTime(emptyList()))
    }

    @Test
    fun `ten minutes off is still right`() {
        assertEquals(GuessResult.CLOSE, guessResult(guess = 180, actual = 190))
        assertEquals(GuessResult.HIGHER, guessResult(guess = 180, actual = 191))
        assertEquals(GuessResult.LOWER, guessResult(guess = 180, actual = 169))
    }

    @Test
    fun `four hours a day are about 61 days a year`() {
        assertEquals(61, daysPerYear(240))
        assertEquals(0, daysPerYear(0))
    }

    @Test
    fun `a fourth app is refused`() {
        assertEquals(listOf("a", "b", "c"), toggledApp(listOf("a", "b"), "c"))
        assertNull(toggledApp(listOf("a", "b", "c"), "d"))
        assertEquals(listOf("a", "c"), toggledApp(listOf("a", "b", "c"), "b"))
    }

    @Test
    fun `uninstalled apps take no place among the three`() {
        val apps = listOf("c", "d").map { AppInfo(AppKey(it, "Main"), it) }
        assertEquals(listOf("c"), stillInstalled(listOf("a", "b", "c"), apps))
        assertEquals(listOf("c", "d"), toggledApp(stillInstalled(listOf("a", "b", "c"), apps), "d"))
        assertEquals(emptyList<String>(), stillInstalled(listOf("a", "b"), apps))
    }

    @Test
    fun `nothing is dropped before the apps have loaded`() =
        assertEquals(listOf("a", "b", "c"), stillInstalled(listOf("a", "b", "c"), null))

    @Test
    fun `suggestions are entertaining apps, the most used first`() {
        fun app(name: String, category: Int) = AppInfo(AppKey("org.sample.$name", "Main"), name, category)
        // 0, 4 and 7 are Android's numbers for games, social apps and productivity.
        val apps = listOf(app("Aaaa", 0), app("Bbbb", 7), app("Cccc", 4))
        assertEquals(listOf("Cccc", "Aaaa"), suggestedApps(apps, mapOf("org.sample.Cccc" to 600_000L)).map { it.label })
    }

    @Test
    fun `an unused app that only calls itself social is not suggested`() {
        fun app(packageName: String, category: Int = 4) = AppInfo(AppKey(packageName, "Main"), packageName, category)
        val apps = listOf(app("org.sample.phonecompany"), app("com.samsung.android.app.contacts"), app("com.instagram.android"))
        assertEquals(listOf("com.instagram.android"), suggestedApps(apps, null).map { it.label })
    }
}
