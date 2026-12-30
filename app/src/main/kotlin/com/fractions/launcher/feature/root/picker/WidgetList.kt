package com.fractions.launcher.feature.root.picker

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.fractions.launcher.R
import com.fractions.launcher.core.system.HostedWidgetApp
import com.fractions.launcher.core.system.WidgetApp
import com.fractions.launcher.core.theme.Dimens
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Motion
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.FractionsIconButton
import com.fractions.launcher.core.ui.icons.FractionsIcons
import com.fractions.launcher.core.ui.keyboardOrNavigationHeight
import com.fractions.launcher.core.ui.rememberTextInput
import com.fractions.launcher.core.ui.statusBarHeight
import com.fractions.launcher.feature.root.CardType
import com.fractions.launcher.feature.root.hosted.WidgetAppIcon

/** What stays of the list's content while the widgets of one app are open above it. */
private const val COVERED_ALPHA = 0.12f

private object ListSize {
    val belowStatusBar = 1.5.dp
    val titleBottom = 33.5.dp
    val row = 77.dp
    val rowStart = 50.5.dp
    val icon = 33.5.dp
    val iconGap = 21.dp
    val lineGap = 6.dp
    val letter = 45.3.dp
    val letterStart = 42.7.dp
    val letterTop = 19.dp
    val fade = 89.dp
    val searchGap = 26.5.dp
    val searchBottom = 41.dp
}

/** Who offers the widgets of one row: we, or another app. */
sealed interface WidgetSource {
    data object Own : WidgetSource
    data class App(val app: WidgetApp) : WidgetSource
}

internal sealed interface PickerRow {
    data class Letter(val letter: Char) : PickerRow
    data class App(val app: WidgetApp) : PickerRow
}

/** Puts a letter above the first app that starts with it. Names that start with a digit or a sign share "#". */
internal fun pickerRows(apps: List<WidgetApp>, query: String): List<PickerRow> {
    val wanted = query.trim()
    return apps.filter { it.label.contains(wanted, ignoreCase = true) }
        .groupBy { app -> app.label.firstOrNull()?.uppercaseChar()?.takeIf(Char::isLetter) ?: '#' }
        .flatMap { (letter, group) -> listOf(PickerRow.Letter(letter)) + group.map { PickerRow.App(it) } }
}

/** The sheet "Add a widget": our own cards first, then every app that offers widgets. */
@Composable
fun WidgetListSheet(visible: Boolean, apps: List<WidgetApp>?, onOpen: (WidgetSource) -> Unit, onDismiss: () -> Unit, covered: Boolean = false) {
    val colors = FractionsTheme.colors
    PickerSheet(
        visible = visible,
        onDismiss = onDismiss,
        area = Modifier.fillMaxHeight().padding(top = statusBarHeight() + ListSize.belowStatusBar),
        shape = Shapes.sheet,
        handle = colors.sheetHandle,
        handleSize = DpSize(Dimens.sheetHandleWidth, Dimens.sheetHandleHeight),
        handleTop = Space.x12,
        contentAlpha = if (covered) COVERED_ALPHA else 1f,
    ) {
        var query by remember { mutableStateOf("") }
        val list = rememberLazyListState()
        val focus = LocalFocusManager.current
        // The gallery opens over this sheet, and the keyboard would cover half of it.
        val open = { source: WidgetSource ->
            focus.clearFocus()
            onOpen(source)
        }
        val own = stringResource(R.string.root_picker_own)
        val ownFits = own.contains(query.trim(), ignoreCase = true)
        val rows = remember(apps, query) { pickerRows(apps.orEmpty(), query) }
        LaunchedEffect(query) { list.scrollToItem(0) }
        Text(
            stringResource(R.string.root_picker_title),
            Modifier.align(Alignment.CenterHorizontally).padding(top = Space.x32, bottom = ListSize.titleBottom).semantics { heading() },
            style = FractionsType.pageTitle, color = colors.title,
        )
        LazyColumn(Modifier.weight(1f).fillMaxWidth().fadingEnds(list), list) {
            if (ownFits) {
                item(key = "own") {
                    SourceRow(own, CardType.Own.size, { open(WidgetSource.Own) }) {
                        Icon(painterResource(R.drawable.ic_logo), null, Modifier.size(ListSize.icon), colors.title)
                    }
                }
            }
            items(rows, key = ::keyOf) { row ->
                when (row) {
                    is PickerRow.Letter -> Text(
                        row.letter.toString(),
                        Modifier.height(ListSize.letter).padding(start = ListSize.letterStart, top = ListSize.letterTop).semantics { heading() },
                        style = FractionsType.listLetter, color = colors.title,
                    )
                    is PickerRow.App -> SourceRow(row.app.label, row.app.widgets.size, { open(WidgetSource.App(row.app)) }) {
                        WidgetAppIcon(HostedWidgetApp(row.app.label, row.app.key, row.app.icon), ListSize.icon)
                    }
                }
            }
            if (apps == null) {
                item(key = "loading") {
                    Box(Modifier.fillMaxWidth().height(ListSize.row), Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(Space.x32), colors.title)
                    }
                }
            } else if (rows.isEmpty() && !ownFits) {
                item(key = "nothing") {
                    Box(Modifier.fillMaxWidth().height(ListSize.row * 2), Alignment.Center) {
                        Text(stringResource(R.string.root_picker_none), style = FractionsType.cardTitle, color = colors.title)
                    }
                }
            }
        }
        SearchField(
            query, { query = it },
            Modifier.padding(horizontal = Dimens.sheetSide)
                .padding(top = ListSize.searchGap, bottom = ListSize.searchBottom + keyboardOrNavigationHeight()),
        )
    }
}

/** The work profile can hold the same app a second time. */
private fun keyOf(row: PickerRow): String = when (row) {
    is PickerRow.Letter -> row.letter.toString()
    is PickerRow.App -> "${row.app.packageName}:${row.app.userSerial}"
}

@Composable
private fun SourceRow(name: String, count: Int, onClick: () -> Unit, icon: @Composable () -> Unit) {
    val colors = FractionsTheme.colors
    Row(
        Modifier.fillMaxWidth().height(ListSize.row).clickable(role = Role.Button, onClick = onClick)
            .padding(start = ListSize.rowStart, end = Dimens.sheetSide),
        Arrangement.spacedBy(ListSize.iconGap),
        Alignment.CenterVertically,
    ) {
        Box(Modifier.size(ListSize.icon), Alignment.Center) { icon() }
        Column(Modifier.weight(1f), Arrangement.spacedBy(ListSize.lineGap)) {
            Text(name, style = FractionsType.settingsEntry, color = colors.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(pluralStringResource(R.plurals.root_picker_count, count, count), style = FractionsType.bodySmall, color = colors.description)
        }
    }
}

/** Fades rows out towards both ends of the list, but not where the list has ended. */
@Composable
private fun Modifier.fadingEnds(list: LazyListState): Modifier {
    val below by animateFloatAsState(if (list.canScrollForward) 1f else 0f, Motion.expand(), label = "below")
    return graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        val length = ListSize.fade.toPx()
        val above = if (list.firstVisibleItemIndex > 0) 1f else (list.firstVisibleItemScrollOffset / length).coerceIn(0f, 1f)
        val fades = Size(size.width, length)
        drawRect(
            Brush.verticalGradient(listOf(Color.Black.copy(alpha = 1f - above), Color.Black), endY = length),
            size = fades, blendMode = BlendMode.DstIn,
        )
        val start = size.height - length
        drawRect(
            Brush.verticalGradient(listOf(Color.Black, Color.Black.copy(alpha = 1f - below)), startY = start, endY = size.height),
            topLeft = Offset(0f, start), size = fades, blendMode = BlendMode.DstIn,
        )
    }
}

/** Looks like the bar of the home screen, but filters the list above it. */
@Composable
private fun SearchField(query: String, onChange: (String) -> Unit, modifier: Modifier) {
    val colors = FractionsTheme.colors
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val hint = stringResource(R.string.hint_search)
    val input = rememberTextInput(query, onChange)
    Row(
        modifier.fillMaxWidth().height(Dimens.barHeight).background(colors.bar.glass, Shapes.pill),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = input.field,
            onValueChange = input::onChange,
            modifier = Modifier.weight(1f).focusRequester(focus).semantics { contentDescription = hint },
            singleLine = true,
            textStyle = FractionsType.input.copy(color = colors.barText),
            cursorBrush = SolidColor(colors.barText),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        ) { field ->
            Box(Modifier.height(Dimens.barHeight).padding(start = Dimens.barHintInset), Alignment.CenterStart) {
                if (input.field.text.isEmpty()) Text(hint, style = FractionsType.input, color = colors.barHint, maxLines = 1)
                field()
            }
        }
        FractionsIconButton(
            icon = if (query.isEmpty()) FractionsIcons.SearchBold else FractionsIcons.Close,
            description = if (query.isEmpty()) hint else stringResource(R.string.root_picker_clear),
            onClick = { if (query.isEmpty()) focus.requestFocus() else onChange("") },
            tint = colors.barText,
            iconSize = Dimens.barIcon,
        )
    }
}
