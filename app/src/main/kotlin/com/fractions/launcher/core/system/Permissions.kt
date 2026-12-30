package com.fractions.launcher.core.system

import android.Manifest
import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Everything the app can ask for. All of it is optional. */
enum class AppPermission(
    /** Set for permissions that Android asks for in a dialog. The others are granted on a settings page. */
    val runtime: List<String> = emptyList(),
) {
    NOTIFICATION_ACCESS,
    USAGE_ACCESS,
    OVERLAY,
    CONTACTS(listOf(Manifest.permission.READ_CONTACTS)),
    ACCESSIBILITY,
    POST_NOTIFICATIONS(if (Build.VERSION.SDK_INT >= 33) listOf(Manifest.permission.POST_NOTIFICATIONS) else emptyList()),
    LOCATION(listOf(Manifest.permission.ACCESS_COARSE_LOCATION)),
}

@Singleton
class Permissions @Inject constructor(@param:ApplicationContext private val context: Context) {
    private val _granted = MutableStateFlow<Set<AppPermission>>(emptySet())
    val granted: StateFlow<Set<AppPermission>> = _granted.asStateFlow()

    init {
        refresh()
    }

    /** Called whenever the launcher comes to the front, because the user may return from a settings page. */
    fun refresh() {
        _granted.value = AppPermission.entries.filterTo(mutableSetOf(), ::isGranted)
    }

    fun isGranted(permission: AppPermission): Boolean = when (permission) {
        AppPermission.NOTIFICATION_ACCESS -> context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)
        AppPermission.USAGE_ACCESS -> usageAccess()
        AppPermission.OVERLAY -> Settings.canDrawOverlays(context)
        AppPermission.ACCESSIBILITY -> accessibilityEnabled()
        AppPermission.POST_NOTIFICATIONS -> NotificationManagerCompat.from(context).areNotificationsEnabled()
        else -> permission.runtime.all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
    }

    /** The settings page for this permission. For dialog permissions it is the fallback after a permanent refusal. */
    fun settingsIntent(permission: AppPermission): Intent {
        val appUri = Uri.fromParts("package", context.packageName, null)
        val intent = when (permission) {
            AppPermission.NOTIFICATION_ACCESS -> if (Build.VERSION.SDK_INT >= 30) {
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
                    Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                    ComponentName(context, FractionsNotificationListener::class.java).flattenToString(),
                )
            } else {
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            }
            AppPermission.USAGE_ACCESS -> Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, appUri)
            AppPermission.OVERLAY -> Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, appUri)
            AppPermission.ACCESSIBILITY -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            AppPermission.POST_NOTIFICATIONS -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            else -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, appUri)
        }
        return intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /** Opens the settings page, falling back to the general list where a phone lacks the detail page. */
    fun openSettings(permission: AppPermission): Boolean {
        val general = when (permission) {
            AppPermission.NOTIFICATION_ACCESS -> Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            AppPermission.USAGE_ACCESS -> Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
            AppPermission.OVERLAY -> Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
            else -> Intent(Settings.ACTION_SETTINGS)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return context.tryStart(settingsIntent(permission)) || context.tryStart(general)
    }

    private fun usageAccess(): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java)
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun accessibilityEnabled(): Boolean {
        val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        val ours = ComponentName(context, FractionsAccessibilityService::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == ours }
    }
}
