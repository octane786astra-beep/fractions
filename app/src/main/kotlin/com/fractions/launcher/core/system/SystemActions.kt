package com.fractions.launcher.core.system

import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.annotation.StringRes
import com.fractions.launcher.R
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.system.exitProcess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Starts an activity, returning false instead of crashing when nothing can handle it. */
fun Context.tryStart(intent: Intent): Boolean = try {
    startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (e: ActivityNotFoundException) {
    false
} catch (e: SecurityException) {
    false
}

@Singleton
class SystemActions @Inject constructor(@param:ApplicationContext private val context: Context) {

    fun toast(@StringRes text: Int, vararg args: Any) {
        Toast.makeText(context, context.getString(text, *args), Toast.LENGTH_SHORT).show()
    }

    fun openUrl(url: String) {
        if (!context.tryStart(Intent(Intent.ACTION_VIEW, Uri.parse(url)))) toast(R.string.no_app_can_open)
    }

    fun goHome() {
        context.tryStart(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))
    }

    fun isDefaultHome(): Boolean {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return context.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName == context.packageName
    }

    /** The system dialog that offers us as home app, or null where only the settings page exists. */
    fun homeRoleIntent(): Intent? {
        if (Build.VERSION.SDK_INT < 29) return null
        val roles = context.getSystemService(RoleManager::class.java)
        if (!roles.isRoleAvailable(RoleManager.ROLE_HOME) || roles.isRoleHeld(RoleManager.ROLE_HOME)) return null
        return roles.createRequestRoleIntent(RoleManager.ROLE_HOME)
    }

    fun openHomeSettings() {
        context.tryStart(Intent(Settings.ACTION_HOME_SETTINGS)) || context.tryStart(Intent(Settings.ACTION_SETTINGS))
    }

    /** There is no public way to open the shade, so every launcher uses this call. It fails quietly where it is blocked. */
    @SuppressLint("WrongConstant", "PrivateApi")
    fun expandNotifications() {
        runCatching {
            Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel").invoke(context.getSystemService("statusbar"))
        }
    }

    suspend fun applySystemWallpaper(bitmap: Bitmap, lockScreenToo: Boolean): Boolean = withContext(Dispatchers.IO) {
        val which = WallpaperManager.FLAG_SYSTEM or (if (lockScreenToo) WallpaperManager.FLAG_LOCK else 0)
        try {
            WallpaperManager.getInstance(context).setBitmap(bitmap, null, true, which)
            true
        } catch (e: IOException) {
            false
        }
    }

    /** Restarts the launcher process. */
    fun restart() {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        exitProcess(0)
    }
}
