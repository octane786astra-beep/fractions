package com.fractions.launcher.feature.tiles

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fractions.launcher.R
import com.fractions.launcher.core.data.apps.AppKey
import com.fractions.launcher.core.data.tiles.Tile
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.AppIcon
import com.fractions.launcher.core.ui.EmptyMessage
import com.fractions.launcher.core.ui.FractionsButton
import com.fractions.launcher.core.ui.FractionsTextField
import com.fractions.launcher.core.ui.icons.FractionsIcons

private object PickerSize {
    val Row = 52.dp
    val Icon = 34.dp
    val Check = 22.dp
    val CheckIcon = 14.dp
    val CheckStroke = 1.5.dp
    val Confirm = 45.dp
}

/** All apps under letters, each with a check mark. [selected] keeps the order in which apps were chosen. */
@Composable
internal fun AppPicker(
    apps: List<Tile>,
    selected: List<AppKey>,
    onChange: (List<AppKey>) -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FractionsTheme.colors
    var query by remember { mutableStateOf("") }
    val sections = remember(apps, query) { letterSections(apps.filter { it.label.contains(query.trim(), ignoreCase = true) }) }
    val chosen = remember(selected) { selected.toSet() }
    Column(modifier, Arrangement.spacedBy(Space.x12)) {
        FractionsTextField(query, { query = it }, stringResource(R.string.tiles_search_apps))
        if (sections.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) { EmptyMessage(stringResource(R.string.tiles_no_app_found)) }
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                sections.forEach { section ->
                    item(key = section.letter, contentType = "letter") {
                        Text(section.letter, Modifier.padding(top = Space.x12, bottom = Space.x4), style = FractionsType.listLetter, color = colors.title)
                    }
                    items(section.tiles, key = { it.key.toString() }, contentType = { "app" }) { tile ->
                        val isChosen = tile.key in chosen
                        PickerRow(tile, isChosen) { onChange(if (isChosen) selected - tile.key else selected + tile.key) }
                    }
                }
            }
        }
        val confirm = if (selected.isEmpty()) stringResource(R.string.confirm) else pluralStringResource(R.plurals.tiles_confirm_apps, selected.size, selected.size)
        FractionsButton(confirm, onConfirm, Modifier.fillMaxWidth(), height = PickerSize.Confirm)
    }
}

@Composable
private fun PickerRow(tile: Tile, checked: Boolean, onToggle: () -> Unit) {
    val colors = FractionsTheme.colors
    Row(
        Modifier.fillMaxWidth().height(PickerSize.Row).clip(Shapes.medium)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() }),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(tile.key, tile.label, colors.title, PickerSize.Icon)
        Text(
            tile.label, Modifier.weight(1f).padding(horizontal = Space.x14),
            style = FractionsType.body, color = colors.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        CheckMark(checked)
    }
}

@Composable
internal fun CheckMark(checked: Boolean, modifier: Modifier = Modifier) {
    val colors = FractionsTheme.colors
    val look = if (checked) Modifier.background(colors.button, CircleShape) else Modifier.border(PickerSize.CheckStroke, colors.sheetHandle, CircleShape)
    Box(modifier.size(PickerSize.Check).then(look), Alignment.Center) {
        if (checked) Icon(FractionsIcons.Check, null, Modifier.size(PickerSize.CheckIcon), colors.onButton)
    }
}
