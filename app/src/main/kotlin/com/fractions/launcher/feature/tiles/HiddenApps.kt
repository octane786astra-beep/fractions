package com.fractions.launcher.feature.tiles

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.fractions.launcher.R
import com.fractions.launcher.core.data.apps.AppInfo
import com.fractions.launcher.core.data.apps.AppKey
import com.fractions.launcher.core.data.tiles.TilesRepository
import com.fractions.launcher.core.system.SystemActions
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.AppIcon
import com.fractions.launcher.core.ui.EmptyMessage
import com.fractions.launcher.core.ui.FractionsIconButton
import com.fractions.launcher.core.ui.icons.FractionsIcons
import com.fractions.launcher.core.ui.navigationBarHeight
import com.fractions.launcher.core.ui.statusBarHeight
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private object HiddenSize {
    val Row = 56.dp
    val Icon = 34.dp
}

@HiltViewModel
class HiddenAppsViewModel @Inject constructor(private val tiles: TilesRepository, private val system: SystemActions) : ViewModel() {
    /** Null until the layout has loaded. */
    val apps: StateFlow<List<AppInfo>?> = tiles.layout.map { it?.hidden }.stateIn(viewModelScope, SharingStarted.Eagerly, tiles.layout.value?.hidden)

    fun unhide(key: AppKey) {
        viewModelScope.launch {
            tiles.unhide(key)
            system.toast(R.string.tiles_unhidden)
        }
    }
}

@Composable
internal fun HiddenAppsPage(onClose: () -> Unit) {
    val model: HiddenAppsViewModel = hiltViewModel()
    val apps by model.apps.collectAsStateWithLifecycle()
    HiddenAppsContent(apps, model::unhide, onClose)
}

/** Hidden apps, each with a button that brings it back. [apps] is null while loading. */
@Composable
fun HiddenAppsContent(apps: List<AppInfo>?, onUnhide: (AppKey) -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val colors = FractionsTheme.colors
    Column(modifier.fillMaxSize().padding(top = statusBarHeight())) {
        Row(Modifier.fillMaxWidth().padding(horizontal = Space.x8, vertical = Space.x8), verticalAlignment = Alignment.CenterVertically) {
            FractionsIconButton(FractionsIcons.Back, stringResource(R.string.back), onClose)
            Text(stringResource(R.string.tiles_hidden_title), Modifier.semantics { heading() }, style = FractionsType.pageTitle, color = colors.title)
        }
        when {
            apps == null -> Unit
            apps.isEmpty() -> Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
                EmptyMessage(stringResource(R.string.tiles_hidden_empty), text = stringResource(R.string.tiles_hidden_empty_text), icon = FractionsIcons.EyeOff)
            }
            else -> LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = Space.x24, end = Space.x16, bottom = navigationBarHeight() + Space.x16),
            ) { items(apps, key = { it.key.toString() }) { app -> HiddenRow(app) { onUnhide(app.key) } } }
        }
    }
}

@Composable
private fun HiddenRow(app: AppInfo, onUnhide: () -> Unit) {
    val colors = FractionsTheme.colors
    Row(Modifier.fillMaxWidth().height(HiddenSize.Row), verticalAlignment = Alignment.CenterVertically) {
        AppIcon(app.key, app.label, colors.title, HiddenSize.Icon)
        Text(
            app.label, Modifier.weight(1f).padding(horizontal = Space.x14),
            style = FractionsType.body, color = colors.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Box(
            Modifier.heightIn(min = Space.x40).clip(Shapes.pill).clickable(role = Role.Button, onClick = onUnhide).padding(horizontal = Space.x12),
            Alignment.Center,
        ) { Text(stringResource(R.string.tiles_unhide), style = FractionsType.button, color = colors.title) }
    }
}
