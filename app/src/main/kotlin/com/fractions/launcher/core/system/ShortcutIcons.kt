package com.fractions.launcher.core.system

import android.content.Context
import android.content.pm.LauncherApps
import android.os.UserManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.fractions.launcher.core.data.apps.AppShortcut
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Loads the picture of an app shortcut, for example the photo of a chat. */
@Singleton
class ShortcutIcons @Inject constructor(@param:ApplicationContext private val context: Context) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val users = context.getSystemService(UserManager::class.java)
    private val metrics = context.resources.displayMetrics
    private val sizePx = (ICON_DP * metrics.density).roundToInt()

    /** Null when the shortcut has no icon or we are not the default home app. */
    suspend fun load(shortcut: AppShortcut): ImageBitmap? = withContext(Dispatchers.IO) {
        val user = users.getUserForSerialNumber(shortcut.userSerial) ?: return@withContext null
        val query = LauncherApps.ShortcutQuery()
            .setPackage(shortcut.packageName)
            .setShortcutIds(listOf(shortcut.id))
            .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST)
        runCatching {
            val info = launcherApps.getShortcuts(query, user)?.firstOrNull() ?: return@runCatching null
            launcherApps.getShortcutIconDrawable(info, metrics.densityDpi)?.toBitmap(sizePx, sizePx)?.asImageBitmap()
        }.getOrNull()
    }

    private companion object {
        const val ICON_DP = 24
    }
}
