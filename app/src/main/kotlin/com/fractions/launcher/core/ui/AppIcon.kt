package com.fractions.launcher.core.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import com.fractions.launcher.core.data.apps.AppKey
import com.fractions.launcher.core.data.settings.Settings
import com.fractions.launcher.core.ui.icons.AppGlyphs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

@Immutable
data class AppIconImage(val bitmap: ImageBitmap, /** One-colour artwork that takes the tile's text colour. */ val tintable: Boolean, /** Chosen by the user for this app. */ val isCustom: Boolean = false)

interface AppIconSource {
    /** Changes when icons must be loaded again. */
    val version: StateFlow<Int>
    fun cached(key: AppKey): AppIconImage?
    suspend fun load(key: AppKey): AppIconImage?
}

private object NoIcons : AppIconSource {
    override val version = MutableStateFlow(0)
    override fun cached(key: AppKey): AppIconImage? = null
    override suspend fun load(key: AppKey): AppIconImage? = null
}

val LocalAppIcons = staticCompositionLocalOf<AppIconSource> { NoIcons }

/** The current settings, for looks and haptics. Screens that change settings use the repository. */
val LocalSettings = compositionLocalOf { Settings() }

private val Gray = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/** The icon of an app: a custom icon, our own line glyph, the app's one-colour icon or its normal icon, in this order. */
@Composable
fun AppIcon(key: AppKey, label: String, tint: Color, size: Dp, modifier: Modifier = Modifier) {
    val source = LocalAppIcons.current
    val settings = LocalSettings.current
    val version by source.version.collectAsState()
    val glyph = remember(key, label, settings.iconPack) {
        if (settings.iconPack == Settings.ICONS_PLAIN) AppGlyphs.forApp(key.packageName, label) else null
    }
    // The first frame uses the cache, so scrolling back never shows an empty or wrong icon.
    val image by produceState(source.cached(key), key, version) { value = source.cached(key) ?: source.load(key) }
    val loaded = image
    Box(modifier.size(size)) {
        when {
            glyph != null && loaded?.isCustom != true -> Icon(glyph, null, Modifier.size(size), tint)
            loaded == null -> Unit
            else -> Image(
                bitmap = loaded.bitmap,
                contentDescription = null,
                modifier = Modifier.size(size),
                contentScale = ContentScale.Fit,
                colorFilter = when {
                    loaded.tintable -> ColorFilter.tint(tint)
                    settings.grayscaleIcons -> Gray
                    else -> null
                },
            )
        }
    }
}
