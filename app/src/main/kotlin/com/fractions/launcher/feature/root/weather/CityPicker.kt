package com.fractions.launcher.feature.root.weather

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import com.fractions.launcher.R
import com.fractions.launcher.core.theme.Dimens
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.FractionsSheet
import com.fractions.launcher.core.ui.FractionsTextField
import com.fractions.launcher.core.ui.icons.FractionsIcons

/** Chooses the place for the weather: the phone's rough location or a typed city. */
@Composable
fun CityPickerSheet(
    visible: Boolean,
    state: CityPickerState,
    onSearch: (String) -> Unit,
    onChoose: (CityAnswer) -> Unit,
    onUseLocation: () -> Unit,
    onDismiss: () -> Unit,
) {
    FractionsSheet(visible, onDismiss) {
        val colors = FractionsTheme.colors
        Column(Modifier.fillMaxWidth().fillMaxHeight()) {
            Text(stringResource(R.string.root_city_title), style = FractionsType.display, color = colors.title)
            FractionsTextField(
                value = state.query,
                onChange = onSearch,
                hint = stringResource(R.string.root_city_hint),
                modifier = Modifier.padding(top = Space.x24, bottom = Space.x12),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Search),
                trailing = { if (state.searching) CircularProgressIndicator(Modifier.size(Dimens.iconSmall), colors.title, Space.x2) },
            )
            LocationRow(state, onUseLocation)
            val problem = when {
                state.failed -> R.string.root_city_failed
                state.nothingFound -> R.string.root_city_none
                else -> null
            }
            if (problem != null) {
                Text(stringResource(problem), Modifier.padding(vertical = Space.x16), style = FractionsType.bodySmall, color = colors.description)
            }
            LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                items(state.cities) { city -> CityRow(city) { onChoose(city) } }
            }
            Text(
                stringResource(R.string.root_weather_source), Modifier.padding(top = Space.x12).align(Alignment.CenterHorizontally),
                style = FractionsType.caption, color = colors.description,
            )
        }
    }
}

@Composable
private fun LocationRow(state: CityPickerState, onClick: () -> Unit) {
    val colors = FractionsTheme.colors
    val hint = when {
        state.locationFailed -> R.string.root_city_location_failed
        !state.locationGranted -> R.string.root_city_location_needed
        else -> null
    }
    Row(
        Modifier.fillMaxWidth().clip(Shapes.inner).background(colors.sheetField)
            .clickable(enabled = !state.locating, role = Role.Button, onClick = onClick)
            .heightIn(min = Space.x48).padding(horizontal = Space.x16, vertical = Space.x12),
        Arrangement.spacedBy(Space.x12),
        Alignment.CenterVertically,
    ) {
        Box(Modifier.size(Dimens.iconSmall), Alignment.Center) {
            if (state.locating) {
                CircularProgressIndicator(Modifier.size(Dimens.iconSmall), colors.title, Space.x2)
            } else {
                Icon(FractionsIcons.Location, null, Modifier.size(Dimens.iconSmall), colors.icon)
            }
        }
        Column(Modifier.weight(1f), Arrangement.spacedBy(Space.x4)) {
            Text(stringResource(R.string.root_city_use_location), style = FractionsType.body, color = colors.title)
            if (hint != null) Text(stringResource(hint), style = FractionsType.small, color = colors.description)
        }
    }
}

@Composable
private fun CityRow(city: CityAnswer, onClick: () -> Unit) {
    val colors = FractionsTheme.colors
    Column(
        Modifier.fillMaxWidth().clip(Shapes.medium).clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = Space.x48).padding(vertical = Space.x10),
        Arrangement.spacedBy(Space.x4, Alignment.CenterVertically),
    ) {
        Text(city.name, style = FractionsType.body, color = colors.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (city.region.isNotEmpty()) {
            Text(city.region, style = FractionsType.small, color = colors.description, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
