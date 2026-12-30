package com.fractions.launcher.core.data.usage

import java.time.Instant
import java.time.ZoneId

enum class UsageEventType { RESUMED, PAUSED, SCREEN_OFF, SCREEN_ON, SHUTDOWN }

/** For screen and shutdown events, [packageName] and [className] are ignored. */
data class UsageEvent(
    val packageName: String,
    val className: String,
    val type: UsageEventType,
    val time: Long,
)

sealed interface UsageDuration {
    data class Minutes(val minutes: Int) : UsageDuration
    data class Hours(val hours: Int) : UsageDuration
    data class HoursMinutes(val hours: Int, val minutes: Int) : UsageDuration
}

sealed interface LimitState {
    /** Nothing to show. Check again after [recheckInMillis] if the app is still in front. */
    data class None(val recheckInMillis: Long) : LimitState
    data class Warning(val minutesLeft: Int) : LimitState
    data object Reached : LimitState
}

object UsageMath {

    private const val MINUTE_MILLIS = 60_000L
    private const val DAY_MILLIS = 24L * 60L * MINUTE_MILLIS
    private const val WARNING_MINUTES = 5
    private const val WARNING_MILLIS = WARNING_MINUTES * MINUTE_MILLIS

    /**
     * Foreground time per package inside [from, to]. Packages without any time are left out.
     *
     * Events may start before [from]: that makes the first minutes of the window more exact. An app
     * that is still open counts until [to], so [to] must not lie in the future.
     */
    fun totals(events: List<UsageEvent>, from: Long, to: Long): Map<String, Long> {
        if (to <= from) return emptyMap()

        val totals = LinkedHashMap<String, Long>()
        fun add(packageName: String, start: Long, end: Long) {
            val length = minOf(end, to) - maxOf(start, from)
            if (length > 0L) {
                totals[packageName] = (totals[packageName] ?: 0L) + length
            }
        }

        // The app in front, and how often each of its activities is resumed right now.
        var openPackage: String? = null
        var openSince = 0L
        val resumedActivities = HashMap<String, Int>()

        // An app opened before the first event shows up only as a PAUSED. The screen events seen
        // until then narrow down when it can have been in front.
        val seenPackages = HashSet<String>()
        var anyResumed = false
        var carriedStart = from
        var carriedEnd: Long? = null

        for (event in events.sortedBy { it.time }) {
            val open = openPackage
            when (event.type) {
                UsageEventType.RESUMED -> {
                    if (open != event.packageName) {
                        if (open != null) add(open, openSince, event.time)
                        openPackage = event.packageName
                        openSince = event.time
                        resumedActivities.clear()
                    }
                    resumedActivities[event.className] =
                        (resumedActivities[event.className] ?: 0) + 1
                    anyResumed = true
                    seenPackages.add(event.packageName)
                }

                UsageEventType.PAUSED -> {
                    if (open == event.packageName) {
                        val count = resumedActivities[event.className] ?: 0
                        if (count > 1) {
                            resumedActivities[event.className] = count - 1
                        } else {
                            resumedActivities.remove(event.className)
                        }
                        // Another activity of the same app may already have taken over.
                        if (resumedActivities.isEmpty()) {
                            add(event.packageName, openSince, event.time)
                            openPackage = null
                        }
                    } else if (!anyResumed && event.packageName !in seenPackages) {
                        add(event.packageName, carriedStart, carriedEnd ?: event.time)
                    }
                    seenPackages.add(event.packageName)
                }

                UsageEventType.SCREEN_OFF, UsageEventType.SHUTDOWN -> {
                    if (open != null) add(open, openSince, event.time)
                    openPackage = null
                    resumedActivities.clear()
                    if (carriedEnd == null) carriedEnd = event.time
                }

                UsageEventType.SCREEN_ON -> {
                    // The screen was off until now, so nothing was in use before.
                    if (carriedEnd == null) carriedStart = event.time
                }
            }
        }

        val stillOpen = openPackage
        if (stillOpen != null) add(stillOpen, openSince, to)
        return totals
    }

    fun startOfDay(time: Long, zone: ZoneId): Long =
        Instant.ofEpochMilli(time)
            .atZone(zone)
            .toLocalDate()
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()

    /**
     * The last [count] calendar days, oldest first, today included. Past days end one millisecond
     * before the next one starts; today ends at [now]. Each range can be passed to [totals].
     */
    fun lastDays(now: Long, count: Int, zone: ZoneId): List<LongRange> {
        if (count <= 0) return emptyList()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return (count - 1 downTo 0).map { daysAgo ->
            val day = today.minusDays(daysAgo.toLong())
            val start = day.atStartOfDay(zone).toInstant().toEpochMilli()
            val end = if (daysAgo == 0) {
                now
            } else {
                day.plusDays(1L).atStartOfDay(zone).toInstant().toEpochMilli() - 1L
            }
            start..end
        }
    }

    /** Whole minutes, rounded down. Null up to one minute, which the interface does not show. */
    fun duration(millis: Long): UsageDuration? {
        val totalMinutes = (millis / MINUTE_MILLIS).toInt()
        if (totalMinutes <= 1) return null
        if (totalMinutes <= 60) return UsageDuration.Minutes(totalMinutes)
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return if (minutes == 0) {
            UsageDuration.Hours(hours)
        } else {
            UsageDuration.HoursMinutes(hours, minutes)
        }
    }

    /** A [limitMinutes] of zero or less means that no goal is set. */
    fun limitState(
        usedMillis: Long,
        limitMinutes: Int,
        snoozedUntil: Long?,
        now: Long,
        reminders: Boolean,
        warnedToday: Boolean,
    ): LimitState {
        if (limitMinutes <= 0) return LimitState.None(DAY_MILLIS)

        val remaining = limitMinutes * MINUTE_MILLIS - usedMillis.coerceAtLeast(0L)
        if (remaining <= 0L) {
            return if (snoozedUntil != null && now < snoozedUntil) {
                LimitState.None(snoozedUntil - now)
            } else {
                LimitState.Reached
            }
        }

        val warningPending = reminders && !warnedToday && limitMinutes > WARNING_MINUTES
        if (!warningPending) return LimitState.None(remaining)
        if (remaining > WARNING_MILLIS) return LimitState.None(remaining - WARNING_MILLIS)
        val minutesLeft = (remaining + MINUTE_MILLIS - 1L) / MINUTE_MILLIS
        return LimitState.Warning(minutesLeft.toInt())
    }
}
