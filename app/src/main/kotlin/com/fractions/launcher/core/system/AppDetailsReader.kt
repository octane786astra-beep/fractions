package com.fractions.launcher.core.system

import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.net.ConnectivityManager
import android.os.Build
import android.os.UserManager
import androidx.compose.runtime.Immutable
import com.fractions.launcher.core.data.apps.AppKey
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
data class AppDetails(
    val version: String? = null,
    /** Name of the store that installed the app, when Android knows it. */
    val installer: String? = null,
    val isSystem: Boolean = false,
    /** Null when usage access is missing or Android does not tell. */
    val storageBytes: Long? = null,
    /** Mobile data and Wi-Fi of the last [DATA_DAYS] days. Null like [storageBytes]. */
    val dataBytes: Long? = null,
) {
    companion object {
        const val DATA_DAYS = 30
    }
}

/** What the App dashboard shows about an installed app. */
@Singleton
class AppDetailsReader @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val permissions: Permissions,
) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val users = context.getSystemService(UserManager::class.java)
    private val storage = context.getSystemService(StorageStatsManager::class.java)
    private val network = context.getSystemService(NetworkStatsManager::class.java)
    private val packages = context.packageManager

    suspend fun read(key: AppKey): AppDetails = withContext(Dispatchers.IO) {
        val user = users.getUserForSerialNumber(key.userSerial) ?: return@withContext AppDetails()
        val info = runCatching { launcherApps.getApplicationInfo(key.packageName, 0, user) }.getOrNull() ?: return@withContext AppDetails()
        val usageAccess = permissions.isGranted(AppPermission.USAGE_ACCESS)
        AppDetails(
            version = runCatching { packages.getPackageInfo(key.packageName, 0).versionName }.getOrNull(),
            installer = installer(key.packageName),
            isSystem = info.flags and ApplicationInfo.FLAG_SYSTEM != 0,
            storageBytes = if (usageAccess) {
                runCatching { storage.queryStatsForPackage(info.storageUuid, key.packageName, user).run { appBytes + dataBytes } }.getOrNull()
            } else {
                null
            },
            dataBytes = if (usageAccess) dataUsed(info.uid) else null,
        )
    }

    private fun installer(packageName: String): String? {
        val source = runCatching {
            if (Build.VERSION.SDK_INT >= 30) {
                packages.getInstallSourceInfo(packageName).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                packages.getInstallerPackageName(packageName)
            }
        }.getOrNull() ?: return null
        return runCatching { packages.getApplicationInfo(source, 0).loadLabel(packages).toString() }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun dataUsed(uid: Int): Long? {
        val end = System.currentTimeMillis()
        val start = end - TimeUnit.DAYS.toMillis(AppDetails.DATA_DAYS.toLong())
        val parts = listOf(ConnectivityManager.TYPE_WIFI, ConnectivityManager.TYPE_MOBILE).mapNotNull { type ->
            // Before Android 10 the mobile part needs a subscriber id that apps cannot read.
            runCatching { network.queryDetailsForUid(type, null, start, end, uid).use { sum(it) } }.getOrNull()
        }
        return if (parts.isEmpty()) null else parts.sum()
    }

    private fun sum(stats: NetworkStats): Long {
        val bucket = NetworkStats.Bucket()
        var bytes = 0L
        while (stats.hasNextBucket()) {
            stats.getNextBucket(bucket)
            bytes += bucket.rxBytes + bucket.txBytes
        }
        return bytes
    }
}
