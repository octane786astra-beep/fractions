package com.fractions.launcher.core.data.usage

import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageMathTest {

    private val minute = 60_000L
    private val hour = 60L * minute
    private val berlin = ZoneId.of("Europe/Berlin")

    private fun resumed(app: String, time: Long, activity: String = "Main") =
        UsageEvent(app, activity, UsageEventType.RESUMED, time)

    private fun paused(app: String, time: Long, activity: String = "Main") =
        UsageEvent(app, activity, UsageEventType.PAUSED, time)

    private fun device(type: UsageEventType, time: Long) = UsageEvent("android", "", type, time)

    private fun at(text: String, zone: ZoneId): Long =
        LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    // Totals

    @Test
    fun noEventsOrAnEmptyWindowGiveNothing() {
        assertTrue(UsageMath.totals(emptyList(), 0L, 100L).isEmpty())
        assertTrue(UsageMath.totals(listOf(resumed("a", 0L)), 100L, 100L).isEmpty())
        assertTrue(UsageMath.totals(listOf(resumed("a", 0L)), 100L, 50L).isEmpty())
    }

    @Test
    fun sessionsOfOneAppAreAdded() {
        val events = listOf(
            resumed("a", 100L), paused("a", 200L),
            resumed("b", 200L), paused("b", 250L),
            resumed("a", 300L), paused("a", 330L),
        )
        assertEquals(mapOf("a" to 130L, "b" to 50L), UsageMath.totals(events, 0L, 1_000L))
    }

    @Test
    fun unsortedEventsGiveTheSameResult() {
        val events = listOf(paused("a", 200L), resumed("a", 100L))
        assertEquals(mapOf("a" to 100L), UsageMath.totals(events, 0L, 1_000L))
    }

    @Test
    fun sessionAcrossMidnightIsSplitBetweenTheDays() {
        val midnight = at("2026-06-02T00:00", berlin)
        val events = listOf(
            resumed("a", midnight - 10L * minute),
            paused("a", midnight + 5L * minute),
        )
        assertEquals(
            mapOf("a" to 10L * minute),
            UsageMath.totals(events, midnight - 24L * hour, midnight),
        )
        assertEquals(
            mapOf("a" to 5L * minute),
            UsageMath.totals(events, midnight, midnight + 24L * hour),
        )
    }

    @Test
    fun appThatStaysOpenAcrossMidnightCountsFromMidnight() {
        val midnight = at("2026-06-02T00:00", berlin)
        val events = listOf(resumed("b", midnight - 40L * minute), paused("b", midnight - 30L * minute), resumed("a", midnight - 30L * minute))
        assertEquals(mapOf("a" to hour), UsageMath.totals(events, midnight, midnight + hour))
    }

    @Test
    fun screenOffBeforeMidnightLeavesNothingForTheNewDay() {
        val midnight = at("2026-06-02T00:00", berlin)
        val events = listOf(resumed("a", midnight - 30L * minute), device(UsageEventType.SCREEN_OFF, midnight - 10L * minute))
        assertTrue(UsageMath.totals(events, midnight, midnight + hour).isEmpty())
    }

    @Test
    fun pauseWithoutResumeCountsFromTheStartOfTheWindow() {
        val events = listOf(paused("a", 1_300L), resumed("b", 1_300L), paused("b", 1_400L))
        assertEquals(mapOf("a" to 300L, "b" to 100L), UsageMath.totals(events, 1_000L, 2_000L))
    }

    @Test
    fun pauseWithoutResumeIsIgnoredAfterAnotherAppWasResumed() {
        val events = listOf(resumed("b", 1_100L), paused("a", 1_300L), paused("b", 1_400L))
        assertEquals(mapOf("b" to 300L), UsageMath.totals(events, 1_000L, 2_000L))
    }

    @Test
    fun onlyTheFirstPauseOfAnAppCanCountFromTheStart() {
        val events = listOf(paused("a", 1_100L), paused("a", 1_500L, "Other"))
        assertEquals(mapOf("a" to 100L), UsageMath.totals(events, 1_000L, 2_000L))
    }

    @Test
    fun appCarriedIntoTheWindowStopsWhenTheScreenGoesOff() {
        val events = listOf(device(UsageEventType.SCREEN_OFF, 1_100L), paused("a", 1_500L))
        assertEquals(mapOf("a" to 100L), UsageMath.totals(events, 1_000L, 2_000L))
    }

    @Test
    fun timeBeforeTheFirstScreenOnIsNotCounted() {
        val events = listOf(device(UsageEventType.SCREEN_ON, 1_400L), paused("a", 1_500L))
        assertEquals(mapOf("a" to 100L), UsageMath.totals(events, 1_000L, 2_000L))
    }

    @Test
    fun screenOffWithoutPauseEndsTheSession() {
        val events = listOf(
            resumed("a", 100L),
            device(UsageEventType.SCREEN_OFF, 200L),
            device(UsageEventType.SCREEN_ON, 900L),
            resumed("b", 910L),
            paused("b", 920L),
        )
        assertEquals(mapOf("a" to 100L, "b" to 10L), UsageMath.totals(events, 0L, 1_000L))
    }

    @Test
    fun latePauseAfterScreenOffAddsNothing() {
        val events = listOf(
            resumed("a", 100L),
            device(UsageEventType.SCREEN_OFF, 200L),
            paused("a", 260L),
        )
        assertEquals(mapOf("a" to 100L), UsageMath.totals(events, 0L, 1_000L))
    }

    @Test
    fun shutdownEndsTheSession() {
        val events = listOf(resumed("a", 100L), device(UsageEventType.SHUTDOWN, 150L))
        assertEquals(mapOf("a" to 50L), UsageMath.totals(events, 0L, 1_000L))
    }

    @Test
    fun openAppCountsUntilTheEnd() {
        assertEquals(mapOf("a" to 900L), UsageMath.totals(listOf(resumed("a", 100L)), 0L, 1_000L))
    }

    @Test
    fun openAppWithTheEventAfterTheWindowIsClipped() {
        val events = listOf(resumed("a", 100L), paused("a", 5_000L), resumed("b", 5_000L))
        assertEquals(mapOf("a" to 900L), UsageMath.totals(events, 0L, 1_000L))
    }

    @Test
    fun resumeOfAnotherAppClosesTheFirst() {
        val events = listOf(
            resumed("a", 100L),
            resumed("b", 300L),
            paused("a", 350L),
            paused("b", 400L),
        )
        assertEquals(mapOf("a" to 200L, "b" to 100L), UsageMath.totals(events, 0L, 1_000L))
    }

    @Test
    fun activitySwitchLeavesOnlyTheRealPauseOut() {
        val events = listOf(
            resumed("a", 100L, "One"), paused("a", 200L, "One"),
            resumed("a", 203L, "Two"), paused("a", 300L, "Two"),
        )
        assertEquals(mapOf("a" to 197L), UsageMath.totals(events, 0L, 1_000L))
    }

    @Test
    fun overlappingActivitiesAreCountedOnce() {
        val events = listOf(
            resumed("a", 100L, "One"),
            resumed("a", 200L, "Two"),
            paused("a", 210L, "One"),
            paused("a", 300L, "Two"),
        )
        assertEquals(mapOf("a" to 200L), UsageMath.totals(events, 0L, 1_000L))
    }

    @Test
    fun overlappingInstancesOfOneActivityAreCountedOnce() {
        val events = listOf(
            resumed("a", 100L),
            resumed("a", 200L),
            paused("a", 210L),
            paused("a", 300L),
        )
        assertEquals(mapOf("a" to 200L), UsageMath.totals(events, 0L, 1_000L))
    }

    // Days

    @Test
    fun startOfDayUsesTheZone() {
        val time = at("2026-06-02T01:30", berlin)
        assertEquals(at("2026-06-02T00:00", berlin), UsageMath.startOfDay(time, berlin))
        val utc = ZoneId.of("UTC")
        assertEquals(at("2026-06-01T00:00", utc), UsageMath.startOfDay(time, utc))
    }

    @Test
    fun startOfDayWhenMidnightDoesNotExist() {
        val zone = ZoneId.of("America/Sao_Paulo")
        assertEquals(
            at("2018-11-04T01:00", zone),
            UsageMath.startOfDay(at("2018-11-04T12:00", zone), zone),
        )
    }

    @Test
    fun lastDaysAreOldestFirstAndEndNow() {
        val now = at("2026-06-03T15:00", berlin)
        val days = UsageMath.lastDays(now, 3, berlin)
        assertEquals(
            listOf(
                at("2026-06-01T00:00", berlin)..(at("2026-06-02T00:00", berlin) - 1L),
                at("2026-06-02T00:00", berlin)..(at("2026-06-03T00:00", berlin) - 1L),
                at("2026-06-03T00:00", berlin)..now,
            ),
            days,
        )
        assertTrue(UsageMath.lastDays(now, 0, berlin).isEmpty())
    }

    @Test
    fun daysWithAClockChangeHaveTheirRealLength() {
        val spring = UsageMath.lastDays(at("2026-03-30T12:00", berlin), 2, berlin)[0]
        assertEquals(at("2026-03-29T00:00", berlin), spring.first)
        assertEquals(23L * hour, spring.last - spring.first + 1L)

        val autumn = UsageMath.lastDays(at("2026-10-26T12:00", berlin), 2, berlin)[0]
        assertEquals(at("2026-10-25T00:00", berlin), autumn.first)
        assertEquals(25L * hour, autumn.last - autumn.first + 1L)
    }

    @Test
    fun usageAcrossAClockChangeIsRealTime() {
        val events = listOf(
            resumed("a", at("2026-03-29T01:30", berlin)),
            paused("a", at("2026-03-29T03:30", berlin)),
        )
        val day = UsageMath.lastDays(at("2026-03-30T12:00", berlin), 2, berlin)[0]
        assertEquals(mapOf("a" to hour), UsageMath.totals(events, day.first, day.last))
    }

    // Duration

    @Test
    fun durationSwitchesToHoursAfterSixtyMinutes() {
        assertNull(UsageMath.duration(-5L))
        assertNull(UsageMath.duration(0L))
        assertNull(UsageMath.duration(minute - 1L))
        assertNull(UsageMath.duration(minute))
        assertEquals(UsageDuration.Minutes(2), UsageMath.duration(2L * minute))
        assertEquals(UsageDuration.Minutes(27), UsageMath.duration(27L * minute + 59_999L))
        assertEquals(UsageDuration.Minutes(60), UsageMath.duration(60L * minute))
        assertEquals(UsageDuration.HoursMinutes(1, 1), UsageMath.duration(61L * minute))
        assertEquals(UsageDuration.Hours(2), UsageMath.duration(120L * minute))
        assertEquals(UsageDuration.HoursMinutes(2, 5), UsageMath.duration(125L * minute))
    }

    // Limits

    private fun state(
        usedMillis: Long,
        limitMinutes: Int = 30,
        snoozedUntil: Long? = null,
        reminders: Boolean = true,
        warnedToday: Boolean = false,
    ): LimitState = UsageMath.limitState(
        usedMillis = usedMillis,
        limitMinutes = limitMinutes,
        snoozedUntil = snoozedUntil,
        now = 1_000_000L,
        reminders = reminders,
        warnedToday = warnedToday,
    )

    @Test
    fun recheckIsPlannedForTheWarningFirst() {
        assertEquals(LimitState.None(15L * minute), state(10L * minute))
        assertEquals(LimitState.None(1L), state(25L * minute - 1L))
    }

    @Test
    fun recheckIsPlannedForTheLimitWhenNoWarningIsDue() {
        assertEquals(LimitState.None(20L * minute), state(10L * minute, reminders = false))
        assertEquals(LimitState.None(20L * minute), state(10L * minute, warnedToday = true))
        assertEquals(LimitState.None(2L * minute), state(28L * minute, warnedToday = true))
    }

    @Test
    fun warningCountsStartedMinutes() {
        assertEquals(LimitState.Warning(5), state(25L * minute))
        assertEquals(LimitState.Warning(5), state(25L * minute + 1L))
        assertEquals(LimitState.Warning(1), state(30L * minute - 1L))
    }

    @Test
    fun shortLimitsGiveNoWarning() {
        assertEquals(LimitState.None(5L * minute), state(0L, limitMinutes = 5))
        assertEquals(LimitState.None(minute), state(0L, limitMinutes = 1))
    }

    @Test
    fun limitIsReachedUnlessSnoozed() {
        assertEquals(LimitState.Reached, state(30L * minute))
        assertEquals(LimitState.Reached, state(45L * minute, reminders = false))
        assertEquals(LimitState.None(500L), state(45L * minute, snoozedUntil = 1_000_500L))
        assertEquals(LimitState.Reached, state(45L * minute, snoozedUntil = 1_000_000L))
    }

    @Test
    fun zeroMeansNoGoal() {
        assertTrue(state(45L * minute, limitMinutes = 0) is LimitState.None)
    }
}
