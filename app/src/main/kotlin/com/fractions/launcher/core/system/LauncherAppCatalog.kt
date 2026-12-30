package com.fractions.launcher.core.system

import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Rect
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import androidx.core.content.ContextCompat
import com.fractions.launcher.core.data.AppScope
import com.fractions.launcher.core.data.apps.AppCatalog
import com.fractions.launcher.core.data.apps.AppInfo
import com.fractions.launcher.core.data.apps.AppKey
import com.fractions.launcher.core.data.apps.AppShortcut
import dagger.hilt.android.qualifiers.ApplicationContext
import java.text.Collator
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Singleton
class LauncherAppCatalog @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:AppScope private val scope: CoroutineScope,
) : AppCatalog {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val users = context.getSystemService(UserManager::class.java)

    private val _apps = MutableStateFlow<List<AppInfo>?>(null)
    override val apps: StateFlow<List<AppInfo>?> = _apps.asStateFlow()

    /** Packages whose icon or label may have changed. */
    private val _changed = MutableSharedFlow<String>(extraBufferCapacity = 64, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val changed: SharedFlow<String> = _changed.asSharedFlow()

    private val reloads = MutableSharedFlow<Unit>(replay = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageAdded(packageName: String, user: UserHandle) = touched(packageName)
        override fun onPackageRemoved(packageName: String, user: UserHandle) = touched(packageName)
        override fun onPackageChanged(packageName: String, user: UserHandle) = touched(packageName)
        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = packageNames.forEach(::touched)
        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = packageNames.forEach(::touched)
        override fun onPackagesSuspended(packageNames: Array<out String>, user: UserHandle) = Unit
    }

    /** Removing a work profile does not reliably report its packages one by one. */
    private val profileChanges = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            reloads.tryEmit(Unit)
        }
    }

    init {
        val thread = HandlerThread("app-catalog").apply { start() }
        launcherApps.registerCallback(callback, Handler(thread.looper))
        val profileActions = IntentFilter().apply {
            addAction(Intent.ACTION_MANAGED_PROFILE_ADDED)
            addAction(Intent.ACTION_MANAGED_PROFILE_REMOVED)
            addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
            addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
        }
        ContextCompat.registerReceiver(context, profileChanges, profileActions, ContextCompat.RECEIVER_NOT_EXPORTED)
        scope.launch(Dispatchers.IO) { reloads.collect { _apps.value = load() } }
        reloads.tryEmit(Unit)
    }

    private fun touched(packageName: String) {
        _changed.tryEmit(packageName)
        reloads.tryEmit(Unit)
    }

    private fun load(): List<AppInfo> {
        val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
        return users.userProfiles.flatMap { user ->
            val serial = users.getSerialNumberForUser(user)
            // A locked or removed work profile throws; it simply contributes nothing.
            runCatching { launcherApps.getActivityList(null, user) }.getOrDefault(emptyList()).map { info ->
                AppInfo(
                    key = AppKey(info.componentName.packageName, info.componentName.className, serial),
                    label = info.label?.toString()?.trim().orEmpty().ifEmpty { info.componentName.packageName },
                    systemCategory = info.applicationInfo.category,
                    isSystem = info.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0,
                    isWorkProfile = user != Process.myUserHandle(),
                    installedAt = info.firstInstallTime,
                )
            }
        }
            .filter { it.packageName != context.packageName }
            .sortedWith { a, b -> collator.compare(a.label, b.label) }
    }

    // Not getUserForSerialNumber: it still knows a profile that is just being removed.
    override fun hasProfile(userSerial: Long): Boolean = users.userProfiles.any { users.getSerialNumberForUser(it) == userSerial }

    /** Null for a removed profile. The personal copy of the app must not stand in for the one in there. */
    private fun user(serial: Long): UserHandle? = users.getUserForSerialNumber(serial)

    override fun launch(key: AppKey, sourceBounds: Rect?): Boolean {
        val user = user(key.userSerial) ?: return false
        return guarded { launcherApps.startMainActivity(ComponentName(key.packageName, key.className), user, sourceBounds, null) }
    }

    override fun openAppInfo(key: AppKey) {
        val user = user(key.userSerial) ?: return
        guarded { launcherApps.startAppDetailsActivity(ComponentName(key.packageName, key.className), user, null, null) }
    }

    override fun requestUninstall(key: AppKey) {
        val user = user(key.userSerial) ?: return
        guarded {
            context.startActivity(
                Intent(Intent.ACTION_DELETE, Uri.fromParts("package", key.packageName, null))
                    .putExtra(Intent.EXTRA_USER, user)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    override suspend fun shortcuts(query: String, limit: Int, without: Set<Pair<String, Long>>): List<AppShortcut> = withContext(Dispatchers.IO) {
        if (query.isBlank() || !launcherApps.hasShortcutHostPermission()) return@withContext emptyList()
        val flags = LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
        val names = _apps.value.orEmpty().associateBy { it.packageName to it.key.userSerial } - without
        runCatching {
            users.userProfiles.asSequence().flatMap { user ->
                val serial = users.getSerialNumberForUser(user)
                launcherApps.getShortcuts(LauncherApps.ShortcutQuery().setQueryFlags(flags), user).orEmpty().asSequence()
                    .filter(ShortcutInfo::isEnabled)
                    .mapNotNull { s ->
                        val app = names[s.`package` to serial] ?: return@mapNotNull null
                        AppShortcut(s.id, s.`package`, serial, app.label, (s.shortLabel ?: s.longLabel ?: return@mapNotNull null).toString())
                    }
            }.filter { "${it.appLabel}: ${it.label}".contains(query, ignoreCase = true) }.take(limit).toList()
        }.getOrDefault(emptyList())
    }

    override fun launchShortcut(shortcut: AppShortcut) {
        val user = user(shortcut.userSerial) ?: return
        guarded { launcherApps.startShortcut(shortcut.packageName, shortcut.id, null, null, user) }
    }

    private inline fun guarded(block: () -> Unit): Boolean = try {
        block()
        true
    } catch (e: ActivityNotFoundException) {
        false
    } catch (e: SecurityException) {
        false
    } catch (e: IllegalStateException) {
        false
    } catch (e: NullPointerException) {
        // Some vendors throw this for apps removed a moment ago.
        false
    }
}
