package com.fractions.launcher.core.system

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.fractions.launcher.R
import com.fractions.launcher.core.data.AppScope
import com.fractions.launcher.core.data.settings.Settings
import com.fractions.launcher.core.data.settings.SettingsRepository
import com.fractions.launcher.core.theme.ThemeMode
import com.fractions.launcher.core.ui.backdrop.Backdrop
import com.fractions.launcher.core.ui.backdrop.BackdropFactory
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext

/** Our own wallpapers. Each has a light and a dark version. */
enum class BuiltInWallpaper(val id: String, @param:StringRes val title: Int, @param:DrawableRes val light: Int, @param:DrawableRes val dark: Int) {
    FORMS("forms", R.string.wallpaper_forms, R.drawable.wallpaper_forms_light, R.drawable.wallpaper_forms_dark),
    DUNES("dunes", R.string.wallpaper_dunes, R.drawable.wallpaper_dunes_light, R.drawable.wallpaper_dunes_dark),
    FOLDS("folds", R.string.wallpaper_folds, R.drawable.wallpaper_folds_light, R.drawable.wallpaper_folds_dark),
    ORBIT("orbit", R.string.wallpaper_orbit, R.drawable.wallpaper_orbit_light, R.drawable.wallpaper_orbit_dark),
    ;

    companion object {
        fun of(id: String) = entries.firstOrNull { it.id == id } ?: FORMS
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class WallpaperStore @Inject constructor(
    @param:ApplicationContext private val context: Context,
    settings: SettingsRepository,
    @AppScope scope: CoroutineScope,
) {
    private val screen = MutableStateFlow<Pair<Int, Int>?>(null)

    private data class Request(val id: String, val light: String?, val dark: String?, val blur: Boolean)

    /** Backdrops for Dark and Light, prepared together so that switching the theme is instant. */
    val backdrops: StateFlow<Map<ThemeMode, Backdrop>> = combine(
        settings.settings.map { Request(it.wallpaper, it.customWallpaperLight, it.customWallpaperDark, it.blurredBackgrounds) }.distinctUntilChanged(),
        screen.filterNotNull().distinctUntilChanged(),
    ) { request, (width, height) ->
        withContext(Dispatchers.IO) {
            listOf(ThemeMode.DARK, ThemeMode.LIGHT).associateWith { mode ->
                BackdropFactory.create(load(request.id, request.light, request.dark, mode, width, height), width, height, request.blur)
            }
        }
    }.stateIn(scope, SharingStarted.Eagerly, emptyMap())

    fun onScreenSize(width: Int, height: Int) {
        if (width > 0 && height > 0) screen.value = width to height
    }

    /** Full-size bitmap of the chosen wallpaper, for "Apply to system". */
    suspend fun bitmap(settings: Settings, mode: ThemeMode): Bitmap = withContext(Dispatchers.IO) {
        load(settings.wallpaper, settings.customWallpaperLight, settings.customWallpaperDark, mode, 0, 0)
    }

    /** Copies an image the user picked into private storage. Returns the file name, or null when it cannot be read. */
    suspend fun import(uri: Uri, mode: ThemeMode): String? = withContext(Dispatchers.IO) {
        try {
            val bitmap = decode(uri)
            val dir = File(context.filesDir, DIR).apply { mkdirs() }
            val file = File(dir, "custom_${mode.name.lowercase()}_${System.currentTimeMillis()}.webp")
            @Suppress("DEPRECATION")
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.WEBP, 90, it) }
            dir.listFiles()?.filter { it != file && it.name.startsWith("custom_${mode.name.lowercase()}_") }?.forEach { it.delete() }
            file.name
        } catch (e: IOException) {
            null
        } catch (e: SecurityException) {
            null
        }
    }

    fun customFile(name: String): File = File(File(context.filesDir, DIR), name)

    private fun decode(uri: Uri): Bitmap = if (Build.VERSION.SDK_INT >= 28) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val (width, height) = fitInside(info.size.width, info.size.height, MAX_SIDE)
            decoder.setTargetSize(width, height)
        }
    } else {
        decodeUpright(context.contentResolver, uri, MAX_SIDE)
    }

    private fun load(id: String, light: String?, dark: String?, mode: ThemeMode, width: Int, height: Int): Bitmap {
        if (id == Settings.CUSTOM_WALLPAPER) {
            // With only one own image chosen, it serves both themes.
            val name = if (mode == ThemeMode.LIGHT) light ?: dark else dark ?: light
            name?.let { BitmapFactory.decodeFile(customFile(it).path) }?.let { return it }
        }
        val wallpaper = BuiltInWallpaper.of(id)
        val resource = if (mode == ThemeMode.LIGHT) wallpaper.light else wallpaper.dark
        return BitmapFactory.decodeResource(context.resources, resource, BitmapFactory.Options().apply { inScaled = false })
    }

    private companion object {
        const val DIR = "wallpapers"
        const val MAX_SIDE = 2400
    }
}
