package com.fractions.launcher.core.data.usage

import com.fractions.launcher.core.data.db.UsageLimitEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** Usage time and goals. Implemented in core/system, because the times come from Android. */
interface UsageRepository {
    /** Milliseconds used today per package. Null while usage access is not granted. */
    val today: StateFlow<Map<String, Long>?>

    /** Goals by package name. */
    val limits: Flow<Map<String, UsageLimitEntity>>

    fun hasAccess(): Boolean

    /** Reads today's events again, unless that has just been done. For every time the launcher comes to the front. */
    suspend fun refresh()

    /** Today's usage, read fresh. [today] stays as it is, so that nothing on the screens changes. Empty without access. */
    suspend fun readToday(): Map<String, Long>

    /** Milliseconds per day, oldest first, today last. Null for days without any data. */
    suspend fun lastDays(count: Int, packageName: String? = null): List<Long?>

    suspend fun setLimit(packageName: String, minutes: Int)
    suspend fun clearLimit(packageName: String)
    suspend fun snooze(packageName: String, until: Long)
    suspend fun markWarned(packageName: String)
}
