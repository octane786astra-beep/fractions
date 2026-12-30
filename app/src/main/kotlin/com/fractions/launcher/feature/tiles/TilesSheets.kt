package com.fractions.launcher.feature.tiles

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.fractions.launcher.R
import com.fractions.launcher.core.data.apps.AppKey
import com.fractions.launcher.core.data.tiles.DRAWER_NAME_MAX
import com.fractions.launcher.core.data.tiles.Drawer
import com.fractions.launcher.core.data.tiles.Tile
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.ConfirmContent
import com.fractions.launcher.core.ui.FractionsButton
import com.fractions.launcher.core.ui.FractionsSheet
import com.fractions.launcher.core.ui.FractionsTextField
import com.fractions.launcher.core.ui.rememberLast

@Composable
internal fun TilesPageSheet(state: TilesUiState, ui: TilesPageState, actions: TilesActions) {
    val close = { ui.sheet = null }
    val shown = rememberLast(ui.sheet)
    FractionsSheet(ui.sheet != null, close) {
        when (shown) {
            null -> Unit
            is TilesSheet.Rename -> RenameContent(shown.drawer.label, close) {
                actions.renameDrawer(shown.drawer, it)
                close()
            }
            is TilesSheet.Edit -> key(shown.drawer.id) {
                EditContent(shown.drawer, state.apps) { apps ->
                    actions.setApps(shown.drawer, apps)
                    close()
                }
            }
            is TilesSheet.Delete -> ConfirmContent(
                title = stringResource(R.string.tiles_delete_title, shown.drawer.label),
                text = stringResource(R.string.tiles_delete_text),
                confirm = stringResource(R.string.delete),
                cancel = stringResource(R.string.cancel),
                onConfirm = {
                    actions.deleteDrawer(shown.drawer)
                    close()
                },
                onCancel = close,
            )
            TilesSheet.LockService -> ConfirmContent(
                title = stringResource(R.string.tiles_lock_service_title),
                text = stringResource(R.string.tiles_lock_service_text),
                confirm = stringResource(R.string.grant_access),
                cancel = stringResource(R.string.cancel),
                onConfirm = {
                    actions.enableLockService()
                    close()
                },
                onCancel = close,
            )
        }
    }
}

@Composable
internal fun ColumnScope.RenameContent(name: String, onCancel: () -> Unit, onRename: (String) -> Unit) {
    var text by remember(name) { mutableStateOf(name) }
    val save: () -> Unit = { if (text.isNotBlank()) onRename(text.trim()) }
    Text(stringResource(R.string.tiles_rename_title), style = FractionsType.sheetTitle, color = FractionsTheme.colors.title)
    DrawerNameField(text, { text = it }, save, Modifier.padding(top = Space.x20))
    Row(Modifier.padding(top = Space.x24).fillMaxWidth(), Arrangement.spacedBy(Space.x12)) {
        FractionsButton(stringResource(R.string.cancel), onCancel, Modifier.weight(1f), filled = false)
        FractionsButton(stringResource(R.string.rename), save, Modifier.weight(1f), enabled = text.isNotBlank())
    }
}

/** Takes the keyboard at once and stops at the longest allowed name. */
@Composable
internal fun DrawerNameField(value: String, onChange: (String) -> Unit, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val focus = remember { FocusRequester() }
    val preview = LocalInspectionMode.current
    LaunchedEffect(Unit) { if (!preview) focus.requestFocus() }
    Column(modifier, Arrangement.spacedBy(Space.x8)) {
        FractionsTextField(
            value = value,
            onChange = { onChange(it.take(DRAWER_NAME_MAX)) },
            hint = stringResource(R.string.tiles_name_hint),
            maxLength = DRAWER_NAME_MAX,
            modifier = Modifier.focusRequester(focus),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
        )
        Text(stringResource(R.string.tiles_name_rule, DRAWER_NAME_MAX), style = FractionsType.small, color = FractionsTheme.colors.description)
    }
}

@Composable
internal fun ColumnScope.EditContent(drawer: Drawer, apps: List<Tile>, onConfirm: (List<AppKey>) -> Unit) {
    var selected by remember { mutableStateOf(drawer.tiles.map { it.key }) }
    Text(drawer.label, Modifier.padding(bottom = Space.x16), style = FractionsType.sheetTitle, color = FractionsTheme.colors.title)
    AppPicker(apps, selected, { selected = it }, { onConfirm(selected) }, Modifier.weight(1f))
}
