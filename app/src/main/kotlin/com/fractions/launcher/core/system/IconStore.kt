package com.fractions.launcher.core.system

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.UserManager
import android.util.LruCache
import androidx.compose.ui.graphics.asImageBitmap
import com.fractions.launcher.core.data.AppScope
import com.fractions.launcher.core.data.apps.AppKey
import com.fractions.launcher.core.data.db.TilesDao
import com.fractions.launcher.core.data.settings.Settings
import com.fractions.launcher.core.data.settings.SettingsRepository
import com.fractions.launcher.core.ui.AppIconImage
import com.fractions.launcher.core.ui.AppIconSource
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/** Loads and caches app icons away from the main thread. */
@Singleton
class IconStore @Inject constructor(
    @ApplicationContext context: Context,
    tiles: TilesDao,
    catalog: LauncherAppCatalog,
    private val settings: SettingsRepository,
    private val packs: IconPacks,
    @AppScope scope: CoroutineScope,
) : AppIconSource {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val users = context.getSystemService(UserManager::class.java)
    private val density = context.resources.displayMetrics.densityDpi
    private val sizePx = (ICON_DP * context.resources.displayMetrics.density).roundToInt()

    private val cache = object : LruCache<AppKey, AppIconImage>(CACHE_KB) {
        override fun sizeOf(key: AppKey, value: AppIconImage) = value.bitmap.width * value.bitmap.height * 4 / 1024
    }

    /** Two at a time: enough for a fast scroll without starving the rest of the app. */
    private val gate = Semaphore(2)

    private val _version = MutableStateFlow(0)
    override val version: StateFlow<Int> = _version.asStateFlow()

    private val customDir = File(context.filesDir, CUSTOM_DIR)

    /** File names of the icons the user chose, by package and user profile. */
    @Volatile private var custom: Map<Pair<String, Long>, String> = emptyMap()

    init {
        scope.launch {
            tiles.appPrefs().map { rows -> rows.mapNotNull { row -> row.customIcon?.let { (row.packageName to row.userSerial) to it } }.toMap() }
                .distinctUntilChanged()
                .collect { next ->
                    val changed = (custom.keys + next.keys).filter { custom[it] != next[it] }.toSet()
                    custom = next
                    if (changed.isNotEmpty()) evict { (it.packageName to it.userSerial) in changed }
                }
        }
        scope.launch {
            catalog.changed.collect { name ->
                packs.forget(name)
                val packChanged = name == settings.current().iconPack
                evict { packChanged || it.packageName == name }
            }
        }
        scope.launch { settings.settings.map { it.iconPack }.distinctUntilChanged().drop(1).collect { evict { true } } }
    }

    private fun evict(which: (AppKey) -> Boolean) {
        cache.snapshot().keys.filter(which).forEach(cache::remove)
        _version.update { it + 1 }
    }

    override fun cached(key: AppKey): AppIconImage? = cache.get(key)

    override suspend fun load(key: AppKey): AppIconImage? = cache.get(key) ?: withContext(Dispatchers.IO) {
        gate.withPermit {
            cache.get(key) ?: read(key, settings.current().iconPack)?.also { cache.put(key, it) }
        }
    }

    private fun read(key: AppKey, pack: String): AppIconImage? {
        custom[key.packageName to key.userSerial]?.let { name ->
            // A deleted file falls through to the normal icon.
            BitmapFactory.decodeFile(File(customDir, name).path)?.let { return AppIconImage(it.asImageBitmap(), tintable = false, isCustom = true) }
        }
        if (pack != Settings.ICONS_PLAIN && pack != Settings.ICONS_SYSTEM) {
            // Apps that the pack does not know keep their normal icon.
            packs.drawable(pack, key, density)?.let { return AppIconImage(draw(it).asImageBitmap(), tintable = false) }
        }
        val user = users.getUserForSerialNumber(key.userSerial) ?: return null
        val info = runCatching {
            launcherApps.getActivityList(key.packageName, user).firstOrNull { it.componentName == ComponentName(key.packageName, key.className) }
        }.getOrNull() ?: return null
        val drawable = runCatching { info.getIcon(density) }.getOrNull() ?: return null
        if (pack == Settings.ICONS_PLAIN && Build.VERSION.SDK_INT >= 33 && drawable is AdaptiveIconDrawable) {
            drawable.monochrome?.let { return AppIconImage(drawLayer(it).asImageBitmap(), tintable = true) }
        }
        val badged = if (key.userSerial != users.getSerialNumberForUser(android.os.Process.myUserHandle())) info.getBadgedIcon(density) else drawable
        return AppIconImage(draw(badged).asImageBitmap(), tintable = false)
    }

    private fun draw(drawable: Drawable): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(Canvas(bitmap))
        return bitmap
    }

    /** Layers are 108 dp with the middle 72 dp visible, and logos usually fill about 48 dp of that. */
    private fun drawLayer(layer: Drawable): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val full = (sizePx * 108f / 60f).roundToInt()
        val offset = (sizePx - full) / 2
        layer.mutate()
        layer.setTint(Color.WHITE)
        layer.setBounds(offset, offset, offset + full, offset + full)
        layer.draw(Canvas(bitmap))
        return bitmap
    }

    companion object {
        /** Folder in filesDir for the icons the user chose. */
        const val CUSTOM_DIR = "icons"
        private const val ICON_DP = 48
        private const val CACHE_KB = 24 * 1024
    }
}
