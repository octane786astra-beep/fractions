package com.fractions.launcher.feature.tiles

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.fractions.launcher.R
import com.fractions.launcher.core.data.apps.AppShortcut
import com.fractions.launcher.core.data.search.SearchEngine
import com.fractions.launcher.core.data.tiles.Tile
import com.fractions.launcher.core.system.AppPermission
import com.fractions.launcher.core.system.Contact
import com.fractions.launcher.core.theme.Dimens
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.AppIcon
import com.fractions.launcher.core.ui.FractionsButton
import com.fractions.launcher.core.ui.FractionsSheet
import com.fractions.launcher.core.ui.backdrop.frosted
import com.fractions.launcher.core.ui.icons.FractionsIcons
import com.fractions.launcher.core.ui.keyboardOrNavigationHeight
import com.fractions.launcher.core.ui.nav.LocalAuthenticate
import com.fractions.launcher.core.ui.nav.LocalRequestPermission
import com.fractions.launcher.core.ui.nav.ShellState
import com.fractions.launcher.core.ui.statusBarHeight
import kotlinx.coroutines.flow.first

private object SearchSize {
    const val PER_ROW = 5
    val Panel = 80.dp
    val PanelGap = 8.dp
    val AppIcon = 30.dp
    /** Height of the centre of icons and photos inside a panel. */
    val IconCenter = 32.7.dp
    val LabelTop = 53.dp
    val Photo = 34.dp
    val PhotoGlyph = 20.dp
    val MatchWidth = 58.dp
    val MatchHeight = 68.dp
    val Row = 32.dp
    /** Rows that stand alone are touch targets of their own, so they are taller. */
    val SingleRow = 40.dp
    val RowIconStart = 16.dp
    val RowIcon = 20.dp
    val RowGlyph = 16.dp
    val RowTextGap = 9.dp
    val EngineRow = 48.dp
    val Confirm = 45.dp
}

private val Gray = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

@Composable
internal fun SearchPage(shell: ShellState) {
    val model: SearchViewModel = hiltViewModel()
    val state by model.state.collectAsStateWithLifecycle()
    val authenticate = LocalAuthenticate.current
    val request = LocalRequestPermission.current
    val openApp = stringResource(R.string.tiles_open_locked_app)
    // The query that waits for an engine, or an empty text when only the engine is to be chosen.
    var choosingFor by remember { mutableStateOf<String?>(null) }

    val actions = remember(model, shell, authenticate, request, openApp) {
        object : SearchActions by model {
            override fun openApp(tile: Tile, bounds: Rect?) {
                val open = {
                    model.openApp(tile, bounds)
                    shell.closeSearch()
                }
                if (tile.locked) authenticate(openApp, open) else open()
            }

            override fun openPerson(contact: Contact) {
                model.openPerson(contact)
                shell.closeSearch()
            }

            override fun openShortcut(shortcut: AppShortcut) {
                val open = {
                    model.openShortcut(shortcut)
                    shell.closeSearch()
                }
                if (model.isLocked(shortcut)) authenticate(openApp, open) else open()
            }

            override fun openWeb(query: String) {
                if (model.state.value.engine == null) {
                    choosingFor = query
                } else {
                    model.openWeb(query)
                    shell.closeSearch()
                }
            }

            override fun chooseEngine() {
                choosingFor = ""
            }

            override fun allowContacts() = request(AppPermission.CONTACTS)
            override fun close() = shell.closeSearch()
        }
    }

    LaunchedEffect(shell, model) { snapshotFlow { shell.query }.collect { model.onQuery(it) } }
    // The model stays alive, and the next search must not start with these results.
    DisposableEffect(model) { onDispose { model.onQuery("") } }
    LaunchedEffect(shell, model) {
        shell.submit.collect {
            // The results may be a moment behind the last letter.
            when (val match = topMatch(model.state.first { it.query == shell.query })) {
                null -> shell.closeSearch()
                is TopMatch.App -> actions.openApp(match.tile, null)
                is TopMatch.Person -> actions.openPerson(match.contact)
                is TopMatch.Shortcut -> actions.openShortcut(match.shortcut)
                is TopMatch.Web -> actions.openWeb(match.query)
            }
        }
    }

    SearchScreen(state, actions)
    FractionsSheet(choosingFor != null, { choosingFor = null }) {
        EngineContent(state.engine) { engine ->
            val waiting = choosingFor.orEmpty()
            choosingFor = null
            model.setEngine(engine, waiting)
            if (waiting.isNotEmpty()) shell.closeSearch()
        }
    }
}

/** Results in panels that stack up from the input bar. The best one is always at the lower right, nearest to the thumb. */
@Composable
fun SearchScreen(state: SearchUiState, actions: SearchActions, modifier: Modifier = Modifier) {
    val current by rememberUpdatedState(actions)
    val typed = state.query.isNotBlank()
    val query = state.query.trim()
    Column(
        modifier.fillMaxSize()
            .padding(bottom = keyboardOrNavigationHeight() + Dimens.barBottomGap + Dimens.barHeight + Dimens.listEndGap)
            .verticalScroll(rememberScrollState(), reverseScrolling = true)
            .pointerInput(Unit) { detectTapGestures(onTap = { current.close() }) }
            .padding(start = Dimens.sideMargin, end = Dimens.sideMargin, top = statusBarHeight()),
        Arrangement.spacedBy(SearchSize.PanelGap, Alignment.Bottom),
    ) {
        if (typed && state.engine == null) {
            Panel { TextRow(FractionsIcons.Globe, AnnotatedString(stringResource(R.string.tiles_search_choose_engine_hint)), actions::chooseEngine, isSingle = true) }
        }
        state.web?.let { text ->
            Panel { TextRow(FractionsIcons.SearchBold, completion(text, query), { actions.openWeb(text) }, isSingle = true) }
        }
        if (state.shortcuts.isNotEmpty()) {
            ListPanel {
                state.shortcuts.asReversed().forEach { shortcut -> key(shortcut) { ShortcutRow(shortcut, query, actions) } }
            }
        }
        if (state.people.isNotEmpty()) {
            GridPanel(state.people) { contact, isFirst ->
                val isBest = isFirst && typed && state.apps.isEmpty()
                PersonCell(contact, query, isBest) { actions.openPerson(contact) }
            }
        } else if (!typed && !state.contactsAllowed) {
            Panel { TextRow(FractionsIcons.Person, AnnotatedString(stringResource(R.string.tiles_search_allow_contacts)), actions::allowContacts, isSingle = true) }
        }
        if (state.apps.isNotEmpty()) {
            GridPanel(state.apps) { tile, isFirst -> AppCell(tile, query, isFirst) { actions.openApp(tile, it) } }
        }
    }
}

@Composable
private fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().frosted(FractionsTheme.colors.searchPanel, Shapes.panel).clip(Shapes.panel), content = content)
}

@Composable
private fun ListPanel(content: @Composable ColumnScope.() -> Unit) {
    Panel { Column(Modifier.fillMaxWidth().padding(vertical = Space.x8), content = content) }
}

/** Five places, filled from the right. */
@Composable
private fun <T : Any> GridPanel(items: List<T>, cell: @Composable (item: T, isFirst: Boolean) -> Unit) {
    val shown = items.take(SearchSize.PER_ROW)
    Panel(Modifier.height(SearchSize.Panel)) {
        Row(Modifier.fillMaxSize()) {
            repeat(SearchSize.PER_ROW - shown.size) { Box(Modifier.weight(1f)) }
            shown.asReversed().forEachIndexed { index, item ->
                Box(Modifier.weight(1f).fillMaxHeight(), Alignment.Center) { key(item) { cell(item, index == shown.lastIndex) } }
            }
        }
    }
}

@Composable
private fun AppCell(tile: Tile, query: String, isBest: Boolean, onClick: (Rect) -> Unit) {
    val bounds = rememberBounds()
    Cell(tile.label, query, isBest, Modifier.trackBounds(bounds), { onClick(bounds.value) }) {
        AppIcon(tile.key, tile.label, FractionsTheme.colors.title, SearchSize.AppIcon)
    }
}

@Composable
private fun PersonCell(contact: Contact, query: String, isBest: Boolean, onClick: () -> Unit) {
    val colors = FractionsTheme.colors
    Cell(contact.name, query, isBest, Modifier, onClick) {
        Box(Modifier.size(SearchSize.Photo).clip(CircleShape).background(colors.avatar), Alignment.Center) {
            Icon(FractionsIcons.Person, null, Modifier.size(SearchSize.PhotoGlyph), colors.icon)
            if (contact.photoUri != null) AsyncImage(contact.photoUri, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

@Composable
private fun Cell(label: String, query: String, isBest: Boolean, modifier: Modifier, onClick: () -> Unit, picture: @Composable () -> Unit) {
    val colors = FractionsTheme.colors
    // The highlight is smaller than the panel, so everything in it is placed from the panel's upper edge.
    val inset = (SearchSize.Panel - SearchSize.MatchHeight) / 2
    Box(
        modifier.width(SearchSize.MatchWidth).height(SearchSize.MatchHeight).clip(Shapes.medium)
            .background(if (isBest) colors.searchTopMatch else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Box(Modifier.align(Alignment.TopCenter).offset(y = SearchSize.IconCenter - inset - SearchSize.Photo / 2).size(SearchSize.Photo), Alignment.Center) { picture() }
        Text(
            matched(label, query), Modifier.align(Alignment.TopCenter).offset(y = SearchSize.LabelTop - inset).fillMaxWidth(),
            style = FractionsType.searchLabel, color = colors.searchLabel, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ShortcutRow(shortcut: AppShortcut, query: String, actions: SearchActions) {
    val image by produceState<ImageBitmap?>(null, shortcut) { value = actions.shortcutIcon(shortcut) }
    SearchRow(matched(shortcutText(shortcut), query), { actions.openShortcut(shortcut) }) {
        val picture = image
        if (picture == null) {
            Icon(FractionsIcons.Chat, null, Modifier.size(SearchSize.RowGlyph), FractionsTheme.colors.title)
        } else {
            Image(picture, null, Modifier.fillMaxSize().clip(Shapes.small), colorFilter = Gray)
        }
    }
}

@Composable
private fun TextRow(icon: ImageVector, text: AnnotatedString, onClick: () -> Unit, isSingle: Boolean = false) =
    SearchRow(text, onClick, isSingle) { Icon(icon, null, Modifier.size(SearchSize.RowGlyph), FractionsTheme.colors.title) }

@Composable
private fun SearchRow(text: AnnotatedString, onClick: () -> Unit, isSingle: Boolean = false, picture: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(if (isSingle) SearchSize.SingleRow else SearchSize.Row)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = SearchSize.RowIconStart),
        Arrangement.spacedBy(SearchSize.RowTextGap),
        Alignment.CenterVertically,
    ) {
        Box(Modifier.size(SearchSize.RowIcon), Alignment.Center) { picture() }
        Text(text, style = FractionsType.searchRow, color = FractionsTheme.colors.searchRow, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Shows the first place where [query] occurs in strong letters. */
@Composable
private fun matched(text: String, query: String): AnnotatedString {
    val at = if (query.isEmpty()) -1 else text.indexOf(query, ignoreCase = true)
    return strong(text, if (at < 0) IntRange.EMPTY else at until at + query.length)
}

/** The other way round: what the user has not typed yet is strong. */
@Composable
private fun completion(text: String, query: String): AnnotatedString =
    strong(text, if (text.startsWith(query, ignoreCase = true)) query.length until text.length else text.indices)

@Composable
private fun strong(text: String, range: IntRange): AnnotatedString {
    val style = SpanStyle(color = FractionsTheme.colors.title, fontWeight = FontWeight.SemiBold)
    return remember(text, range, style) {
        buildAnnotatedString {
            if (range.isEmpty()) {
                append(text)
            } else {
                append(text.substring(0, range.first))
                withStyle(style) { append(text.substring(range.first, range.last + 1)) }
                append(text.substring(range.last + 1))
            }
        }
    }
}

/** The sheet with all search engines. Nothing is sent to any of them before one is confirmed here. */
@Composable
fun ColumnScope.EngineContent(chosen: SearchEngine?, onConfirm: (SearchEngine) -> Unit) {
    val colors = FractionsTheme.colors
    var selected by remember { mutableStateOf(chosen ?: SearchEngine.entries.first()) }
    Text(stringResource(R.string.tiles_search_engine_title), style = FractionsType.sheetTitle, color = colors.title)
    Text(stringResource(R.string.tiles_search_engine_text), Modifier.padding(top = Space.x12, bottom = Space.x12), style = FractionsType.bodySmall, color = colors.description)
    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
        SearchEngine.entries.forEach { engine ->
            Row(
                Modifier.fillMaxWidth().height(SearchSize.EngineRow).clip(Shapes.medium).clickable(role = Role.RadioButton) { selected = engine },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(engine.title, Modifier.weight(1f), style = FractionsType.listLetter, color = colors.title, maxLines = 1)
                CheckMark(engine == selected)
            }
        }
    }
    FractionsButton(stringResource(R.string.continue_label), { onConfirm(selected) }, Modifier.padding(top = Space.x16).fillMaxWidth(), height = SearchSize.Confirm)
}
