package com.fractions.launcher.core.system

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.SystemClock
import com.fractions.launcher.core.data.db.UsageDailyEntity
import com.fractions.launcher.core.data.db.UsageDao
import com.fractions.launcher.core.data.db.UsageLimitEntity
import com.fractions.launcher.core.data.usage.UsageEvent
import com.fractions.launcher.core.data.usage.UsageEventType
import com.fractions.launcher.core.data.usage.UsageMath
import com.fractions.launcher.core.data.usage.UsageRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@Singleton
class UsageStatsRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val dao: UsageDao,
    private val permissions: Permissions,
) : UsageRepository {
    private val stats = context.getSystemService(UsageStatsManager::class.java)
    private val _today = MutableStateFlow<Map<String, Long>?>(null)

    /** Two screens can ask at the same time. The second one then finds a fresh answer. */
    private val reading = Mutex()
    private var readAt = 0L
    private var readOn: LocalDate? = null
    override val today: StateFlow<Map<String, Long>?> = _today.asStateFlow()

    override val limits: Flow<Map<String, UsageLimitEntity>> = dao.limits().map { rows -> rows.associateBy { it.packageName } }

    override fun hasAccess(): Boolean = permissions.isGranted(AppPermission.USAGE_ACCESS)

    override suspend fun refresh() {
        reading.withLock {
            if (!hasAccess()) {
                _today.value = null
                return
            }
            // The screens show whole minutes, and the events of a day are many. A new day always counts.
            val today = LocalDate.now()
            val age = SystemClock.elapsedRealtime() - readAt
            if (_today.value != null && age < FRESH_MILLIS && today == readOn) return
            _today.value = readToday()
            readAt = SystemClock.elapsedRealtime()
            readOn = today
        }
    }

    override suspend fun readToday(): Map<String, Long> {
        if (!hasAccess()) return emptyMap()
        val now = System.currentTimeMillis()
        return totals(UsageMath.startOfDay(now, ZoneId.systemDefault()), now)
    }

    override suspend fun lastDays(count: Int, packageName: String?): List<Long?> = withContext(Dispatchers.IO) {
        if (!hasAccess()) return@withContext List(count) { null }
        val zone = ZoneId.systemDefault()
        val days = UsageMath.lastDays(System.currentTimeMillis(), count, zone)
        val todayEpoch = LocalDate.now(zone).toEpochDay()
        val saved = dao.daily(todayEpoch - count, todayEpoch).groupBy { it.epochDay }
        days.map { range ->
            val epoch = Instant.ofEpochMilli(range.first).atZone(zone).toLocalDate().toEpochDay()
            val rows: Map<String, Long> = if (epoch < todayEpoch && epoch in saved) {
                saved.getValue(epoch).associate { it.packageName to it.millis }
            } else {
                // Android keeps detailed events for about a week. Finished days are saved so that they stay available.
                totals(range.first, range.last).also { totals ->
                    if (epoch < todayEpoch && totals.isNotEmpty()) {
                        dao.upsertDaily(totals.map { UsageDailyEntity(it.key, epoch, it.value) })
                    }
                }
            }
            when {
                rows.isEmpty() -> null
                packageName != null -> rows[packageName] ?: 0
                else -> rows.values.sum()
            }
        }
    }

    override suspend fun setLimit(packageName: String, minutes: Int) =
        dao.upsertLimit(UsageLimitEntity(packageName, minutes))

    override suspend fun clearLimit(packageName: String) = dao.deleteLimit(packageName)

    override suspend fun snooze(packageName: String, until: Long) {
        dao.limit(packageName)?.let { dao.upsertLimit(it.copy(snoozedUntil = until)) }
    }

    override suspend fun markWarned(packageName: String) {
        dao.limit(packageName)?.let { dao.upsertLimit(it.copy(warnedEpochDay = LocalDate.now().toEpochDay())) }
    }

    /** Foreground time per package, without our own launcher. */
    private suspend fun totals(from: Long, to: Long): Map<String, Long> = withContext(Dispatchers.IO) {
        // An app that is in front since before the window has no event inside it. The earlier events tell that it is there.
        val source = runCatching { stats.queryEvents(from - LOOK_BACK_MILLIS, to) }.getOrNull() ?: return@withContext emptyMap()
        val events = ArrayList<UsageEvent>()
        val event = UsageEvents.Event()
        while (source.hasNextEvent()) {
            source.getNextEvent(event)
            val type = when (event.eventType) {
                RESUMED -> UsageEventType.RESUMED
                PAUSED -> UsageEventType.PAUSED
                SCREEN_ON -> UsageEventType.SCREEN_ON
                SCREEN_OFF -> UsageEventType.SCREEN_OFF
                SHUTDOWN -> UsageEventType.SHUTDOWN
                else -> continue
            }
            events += UsageEvent(event.packageName.orEmpty(), event.className.orEmpty(), type, event.timeStamp)
        }
        UsageMath.totals(events, from, to) - context.packageName
    }

    private companion object {
        const val FRESH_MILLIS = 30_000L
        const val LOOK_BACK_MILLIS = 6 * 60 * 60_000L

        // UsageEvents.Event constants. Written out because the named ones need API 28 and 29, while the values are the same on 27.
        const val RESUMED = 1
        const val PAUSED = 2
        const val SCREEN_ON = 15
        const val SCREEN_OFF = 16
        const val SHUTDOWN = 26
    }
}
