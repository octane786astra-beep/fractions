package com.fractions.launcher.feature.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fractions.launcher.R
import com.fractions.launcher.core.data.settings.Settings
import com.fractions.launcher.core.system.BuiltInWallpaper
import com.fractions.launcher.core.system.rememberThumbnail
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.theme.ThemeMode
import com.fractions.launcher.core.ui.SegmentedControl
import com.fractions.launcher.core.ui.icons.FractionsIcons
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

private object WallpaperSize {
    val Switch = 29.dp
    val CardWidth = 150.dp
    val CardHeight = 300.dp
    val Gap = 30.dp
    val Side = 30.dp
    val Selected = 2.dp
    val Name = 11.sp
}

/** Choosing a wallpaper. Used inside the General section and on a screen of its own. */
@Composable
internal fun WallpaperPanel(state: SettingsUiState, actions: SettingsActions) {
    val settings = state.settings
    var custom by rememberSaveable { mutableStateOf(settings.wallpaper == Settings.CUSTOM_WALLPAPER) }
    Column(Modifier.fillMaxWidth()) {
        SegmentedControl(
            options = listOf(stringResource(R.string.settings_wallpapers_included), stringResource(R.string.settings_wallpapers_custom)),
            selected = if (custom) 1 else 0,
            onSelect = { custom = it == 1 },
            modifier = Modifier.padding(horizontal = WallpaperSize.Side, vertical = Space.x12),
            height = WallpaperSize.Switch,
            inset = Space.x2,
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = WallpaperSize.Side, vertical = Space.x12),
            Arrangement.spacedBy(WallpaperSize.Gap),
        ) {
            if (custom) {
                OwnImage(ThemeMode.LIGHT, state.customLight, settings, actions)
                OwnImage(ThemeMode.DARK, state.customDark, settings, actions)
            } else {
                BuiltInWallpaper.entries.forEach { wallpaper ->
                    val name = stringResource(wallpaper.title)
                    WallpaperCard(name, name, isSelected = settings.wallpaper == wallpaper.id, onClick = { actions.change { it.copy(wallpaper = wallpaper.id) } }) {
                        SplitImage(rememberThumbnail(wallpaper.light), rememberThumbnail(wallpaper.dark))
                    }
                }
            }
        }
        Entry(FractionsIcons.ThemeLight, stringResource(R.string.settings_wallpaper_apply_light)) { actions.show(SettingsDialog.ApplyWallpaper(ThemeMode.LIGHT)) }
        Entry(FractionsIcons.ThemeDark, stringResource(R.string.settings_wallpaper_apply_dark)) { actions.show(SettingsDialog.ApplyWallpaper(ThemeMode.DARK)) }
    }
}

/** The user's own picture for one theme. A tap uses a picture that was chosen before; when it is in use already, another can be picked. */
@Composable
private fun OwnImage(mode: ThemeMode, file: File?, settings: Settings, actions: SettingsActions) {
    val isLight = mode == ThemeMode.LIGHT
    val inUse = file != null && settings.wallpaper == Settings.CUSTOM_WALLPAPER
    val pick = stringResource(if (isLight) R.string.settings_wallpaper_select_light else R.string.settings_wallpaper_select_dark)
    val name = stringResource(if (isLight) R.string.settings_wallpaper_light else R.string.settings_wallpaper_dark)
    WallpaperCard(
        name = name,
        description = if (inUse) "$name, ${stringResource(R.string.settings_wallpaper_change)}" else pick,
        isSelected = inUse,
        onClick = {
            if (file != null && !inUse) actions.change { it.copy(wallpaper = Settings.CUSTOM_WALLPAPER) } else actions.pickWallpaper(mode)
        },
    ) {
        val image = rememberThumbnail(file)
        if (file != null) {
            SplitImage(image, image)
        } else {
            val color = FractionsTheme.colors.title
            Column(Modifier.fillMaxSize(), Arrangement.spacedBy(Space.x12, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                Icon(FractionsIcons.Plus, null, Modifier.size(Space.x28), color)
                Text(pick, style = FractionsType.bodyMedium, color = color)
            }
        }
    }
}

@Composable
private fun WallpaperCard(name: String, description: String, isSelected: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    val colors = FractionsTheme.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.x10)) {
        Text(name, style = FractionsType.sized(WallpaperSize.Name, FontWeight.Black), color = colors.title, maxLines = 1)
        Box(
            Modifier.size(WallpaperSize.CardWidth, WallpaperSize.CardHeight).clip(Shapes.panel).background(colors.panel)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics {
                    contentDescription = description
                    selected = isSelected
                }
                .then(if (isSelected) Modifier.border(WallpaperSize.Selected, colors.title, Shapes.panel) else Modifier),
        ) { content() }
    }
}

/** The light version on the left half, the dark one on the right half. */
@Composable
private fun SplitImage(light: ImageBitmap?, dark: ImageBitmap?) = Canvas(Modifier.fillMaxSize()) {
    light?.let { clipRect(right = size.width / 2) { drawCovering(it) } }
    dark?.let { clipRect(left = size.width / 2) { drawCovering(it) } }
}

private fun DrawScope.drawCovering(image: ImageBitmap) {
    val scale = max(size.width / image.width, size.height / image.height)
    val width = image.width * scale
    val height = image.height * scale
    drawImage(
        image,
        dstOffset = IntOffset(((size.width - width) / 2).roundToInt(), ((size.height - height) / 2).roundToInt()),
        dstSize = IntSize(width.roundToInt(), height.roundToInt()),
        filterQuality = FilterQuality.Medium,
    )
}
