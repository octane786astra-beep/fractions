package com.fractions.launcher.preview

import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fractions.launcher.R
import com.fractions.launcher.core.data.settings.Settings
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.ThemeMode
import com.fractions.launcher.core.ui.LocalAppIcons
import com.fractions.launcher.core.ui.LocalOverlays
import com.fractions.launcher.core.ui.LocalSettings
import com.fractions.launcher.core.ui.OverlayHost
import com.fractions.launcher.core.ui.OverlayState
import com.fractions.launcher.core.ui.backdrop.Backdrop
import com.fractions.launcher.core.ui.backdrop.BackdropArea
import com.fractions.launcher.core.ui.backdrop.BackdropBackground
import com.fractions.launcher.core.ui.backdrop.BackdropFactory
import com.fractions.launcher.core.ui.backdrop.LocalBackdrop
import com.fractions.launcher.core.ui.nav.HomePage
import com.fractions.launcher.core.ui.nav.ShellState
import com.fractions.launcher.shell.HomeScaffold
import com.fractions.launcher.shell.QuickActionsState

/** The phone used in previews: 384 x 832 dp, 1080 x 2340 px. Use as `@Preview(device = PHONE)`. */
const val PHONE = "spec:width=384dp,height=832dp,dpi=450"

/** Four phones side by side at one pixel per dp. Use as `@Preview(device = FOUR_PHONES)` with [FourThemes]. */
const val FOUR_PHONES = "spec:width=1536dp,height=832dp,dpi=160"

/** One screen with everything the shell normally provides. [blur] 1 shows the blurred wallpaper, as in Settings. */
@Composable
fun PhonePreview(
    mode: ThemeMode,
    modifier: Modifier = Modifier,
    settings: Settings = Settings(theme = mode),
    blur: Float = 0f,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val backdrop = remember(mode, settings.wallpaper, settings.blurredBackgrounds) {
        if (mode == ThemeMode.DARK || mode == ThemeMode.LIGHT) {
            val resource = if (mode == ThemeMode.DARK) R.drawable.wallpaper_forms_dark else R.drawable.wallpaper_forms_light
            val bitmap = BitmapFactory.decodeResource(context.resources, resource, BitmapFactory.Options().apply { inScaled = false })
            BackdropFactory.create(bitmap, 1080, 2340, settings.blurredBackgrounds)
        } else {
            Backdrop()
        }
    }
    FractionsTheme(mode) {
        val overlays = remember { OverlayState() }
        CompositionLocalProvider(
            LocalSettings provides settings,
            LocalBackdrop provides backdrop,
            LocalAppIcons provides SampleIcons,
            LocalOverlays provides overlays,
        ) {
            BackdropArea(modifier) {
                BackdropBackground({ blur })
                content()
                OverlayHost()
            }
        }
    }
}

/** The same screen in all four themes: Dark, Light, Sun, Focus. */
@Composable
fun FourThemes(blur: Float = 0f, width: Dp = 384.dp, height: Dp = 832.dp, content: @Composable (ThemeMode) -> Unit) {
    Row {
        ThemeMode.entries.forEach { mode ->
            Box(Modifier.size(width, height).clipToBounds()) { PhonePreview(mode, blur = blur) { content(mode) } }
        }
    }
}

/** A page of the home screen inside the real shell, with the input bar. */
@Composable
fun PagePreview(page: HomePage, change: ShellState.() -> Unit = {}, content: @Composable (ShellState) -> Unit) {
    val shell = remember { ShellState().apply { this.page = page }.apply(change) }
    HomeScaffold(shell, remember { QuickActionsState() }) { content(shell) }
}
