package com.fractions.launcher.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.fractions.launcher.R
import com.fractions.launcher.core.data.settings.Settings
import com.fractions.launcher.core.theme.Dimens
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.FractionsSwitch
import com.fractions.launcher.core.ui.icons.FractionsIcons
import kotlin.math.roundToInt

/** Sizes of the settings rows. */
internal object SettingsSize {
    val SectionRow = 56.dp
    val EntryStart = 31.dp
    val EntryEnd = 31.dp
    val EntryRow = 47.dp
}

/** One of the eight names of the accordion. */
@Composable
internal fun SectionRow(icon: ImageVector, title: String, isOpen: Boolean, onClick: () -> Unit) {
    val colors = FractionsTheme.colors
    val state = stringResource(if (isOpen) R.string.settings_open else R.string.settings_closed)
    Row(
        Modifier.fillMaxWidth().height(SettingsSize.SectionRow).clickable(role = Role.Button, onClick = onClick)
            .semantics {
                heading()
                stateDescription = state
            }
            .padding(horizontal = Space.x24),
        Arrangement.spacedBy(Space.x16), Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(Dimens.iconSmall), colors.title)
        Text(title, style = FractionsType.settingsSection, color = colors.title, maxLines = 1)
    }
}

/** A line inside a section. With [checked] it is a switch. */
@Composable
internal fun Entry(
    icon: ImageVector,
    title: String,
    text: String? = null,
    checked: Boolean? = null,
    state: String? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val touch = when {
        checked != null -> Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = { onClick() })
        onLongClick != null -> Modifier.combinedClickable(
            role = Role.Button, onLongClickLabel = stringResource(R.string.settings_permission_details), onLongClick = onLongClick, onClick = onClick,
        )
        else -> Modifier.clickable(role = Role.Button, onClick = onClick)
    }
    EntryRow(icon, title, text, checked, touch.then(if (state != null) Modifier.semantics { stateDescription = state } else Modifier))
}

/** A line that only tells something. */
@Composable
internal fun Fact(icon: ImageVector, title: String, text: String) = EntryRow(icon, title, text, checked = null, modifier = Modifier)

@Composable
private fun EntryRow(icon: ImageVector, title: String, text: String?, checked: Boolean?, modifier: Modifier) {
    val colors = FractionsTheme.colors
    Row(
        Modifier.fillMaxWidth().then(modifier).heightIn(min = SettingsSize.EntryRow)
            .padding(start = SettingsSize.EntryStart, end = SettingsSize.EntryEnd, top = Space.x12, bottom = Space.x12),
        Arrangement.spacedBy(Space.x16), Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(Dimens.iconSmall), colors.title)
        Column(Modifier.weight(1f), Arrangement.spacedBy(Space.x4)) {
            Text(title, style = FractionsType.settingsEntry, color = colors.title)
            if (text != null) Text(text, style = FractionsType.bodySmall, color = colors.description)
        }
        if (checked != null) FractionsSwitch(checked, Modifier.clearAndSetSemantics {})
    }
}

/** A switch inside a sheet. */
@Composable
internal fun SheetSwitch(title: String, checked: Boolean, text: String? = null, onChange: (Boolean) -> Unit) {
    val colors = FractionsTheme.colors
    Row(
        Modifier.fillMaxWidth().clip(Shapes.medium).toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = Space.x48).padding(vertical = Space.x8),
        Arrangement.spacedBy(Space.x16), Alignment.CenterVertically,
    ) {
        SheetLabel(title, text, Modifier.weight(1f))
        FractionsSwitch(checked, Modifier.clearAndSetSemantics {})
    }
}

/** One of several answers inside a sheet. */
@Composable
internal fun SheetChoice(title: String, selected: Boolean, text: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(Shapes.medium).selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = Space.x48).padding(vertical = Space.x8),
        Arrangement.spacedBy(Space.x16), Alignment.CenterVertically,
    ) {
        SheetLabel(title, text, Modifier.weight(1f))
        if (selected) Icon(FractionsIcons.Check, null, Modifier.size(Dimens.iconSmall), FractionsTheme.colors.title)
    }
}

@Composable
private fun SheetLabel(title: String, text: String?, modifier: Modifier) {
    val colors = FractionsTheme.colors
    Column(modifier, Arrangement.spacedBy(Space.x4)) {
        Text(title, style = FractionsType.settingsEntry, color = colors.title)
        if (text != null) Text(text, style = FractionsType.bodySmall, color = colors.description)
    }
}

/** A size in percent, in steps of [Settings.TEXT_STEP]. [onDone] is called when the finger leaves, so that not every step is stored. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PercentSlider(title: String, percent: Int, range: IntRange, modifier: Modifier = Modifier, onChange: (Int) -> Unit, onDone: () -> Unit) {
    val colors = FractionsTheme.colors
    val text = stringResource(R.string.settings_percent, percent)
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, Arrangement.SpaceBetween) {
            Text(title, style = FractionsType.settingsEntry, color = colors.title)
            Text(text, style = FractionsType.bodyMedium, color = colors.description)
        }
        Slider(
            value = percent.toFloat(),
            onValueChange = { onChange((it / Settings.TEXT_STEP).roundToInt() * Settings.TEXT_STEP) },
            onValueChangeFinished = onDone,
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = (range.last - range.first) / Settings.TEXT_STEP - 1,
            colors = SliderDefaults.colors(
                thumbColor = colors.title, activeTrackColor = colors.title, inactiveTrackColor = colors.sheetField,
                activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent,
            ),
            // At its smallest value the thumb sits where the Back gesture starts.
            modifier = Modifier.systemGestureExclusion().semantics {
                contentDescription = title
                stateDescription = text
            },
        )
    }
}
