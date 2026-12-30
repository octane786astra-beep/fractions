package com.fractions.launcher.core.data.apps

import android.graphics.Rect
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.StateFlow

/** One launchable activity of one user profile. */
@Immutable
data class AppKey(val packageName: String, val className: String, val userSerial: Long = 0)

@Immutable
data class AppInfo(
    val key: AppKey,
    val label: String,
    /** ApplicationInfo.category, -1 when the app does not say. */
    val systemCategory: Int = -1,
    val isSystem: Boolean = false,
    val isWorkProfile: Boolean = false,
    val installedAt: Long = 0,
) {
    val packageName: String get() = key.packageName
}

@Immutable
data class AppShortcut(val id: String, val packageName: String, val userSerial: Long, val appLabel: String, val label: String)

/** The installed apps. Implemented in core/system. */
interface AppCatalog {
    /** Alphabetical, without our own app. Null until the first load is complete. */
    val apps: StateFlow<List<AppInfo>?>

    /** False once a user profile was removed. A locked one still exists. */
    fun hasProfile(userSerial: Long): Boolean

    /** Returns false when the app cannot be opened. */
    fun launch(key: AppKey, sourceBounds: Rect? = null): Boolean
    fun openAppInfo(key: AppKey)
    fun requestUninstall(key: AppKey)

    /**
     * Shortcuts are only available while we are the default home app; otherwise the list is empty.
     * [without] names apps to leave out, by package and user profile.
     */
    suspend fun shortcuts(query: String, limit: Int, without: Set<Pair<String, Long>> = emptySet()): List<AppShortcut>
    fun launchShortcut(shortcut: AppShortcut)
}
