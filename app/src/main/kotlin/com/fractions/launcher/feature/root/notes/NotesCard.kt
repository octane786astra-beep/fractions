package com.fractions.launcher.feature.root.notes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fractions.launcher.R
import com.fractions.launcher.core.data.db.NoteEntity
import com.fractions.launcher.core.theme.Dimens
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.FractionsIconButton
import com.fractions.launcher.core.ui.icons.FractionsIcons
import com.fractions.launcher.core.ui.rememberTextInput
import com.fractions.launcher.feature.root.RootLimits
import com.fractions.launcher.feature.root.freeContentHeight
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private object NoteSize {
    val list = 280.dp
    val lowest = 104.dp
    const val BUTTON_SHARE = 0.175f
    val confirmHeight = 44.dp
    val confirmGap = 10.5.dp
}

class NotesActions(
    val create: () -> Unit = {},
    val open: (NoteEntity) -> Unit = {},
    val edit: (title: String, content: String) -> Unit = { _, _ -> },
    val close: () -> Unit = {},
    val delete: () -> Unit = {},
)

/** The list of notes, or the editor when [draft] is set. [active] is false while the user looks at another page. */
@Composable
fun NotesCard(notes: List<NoteEntity>?, draft: NoteDraft?, heightDp: Int?, active: Boolean, actions: NotesActions) {
    if (draft == null) {
        NotesList(notes, heightDp, actions)
    } else {
        NoteEditor(draft, freeContentHeight(), active, actions)
    }
}

@Composable
private fun NotesList(notes: List<NoteEntity>?, heightDp: Int?, actions: NotesActions) {
    val colors = FractionsTheme.colors
    val newNote = stringResource(R.string.root_note_new)
    Layout(
        content = {
            when {
                notes == null -> Box(Modifier)
                notes.isEmpty() -> Column(
                    Modifier.clip(Shapes.inner).background(colors.panel).padding(Space.x16),
                    Arrangement.spacedBy(Space.x8, Alignment.CenterVertically),
                ) {
                    Text(stringResource(R.string.root_notes_empty), style = FractionsType.itemTitle, color = colors.title)
                    Text(stringResource(R.string.root_notes_empty_text), style = FractionsType.bodySmall, color = colors.secondary)
                }
                else -> LazyColumn(Modifier.clip(Shapes.inner), verticalArrangement = Arrangement.spacedBy(Space.x8)) {
                    items(notes, key = { it.id }) { note -> NoteRow(note) { actions.open(note) } }
                }
            }
            Box(
                Modifier.clip(Shapes.inner).background(colors.panelActive).clickable(role = Role.Button, onClick = actions.create)
                    .semantics { contentDescription = newNote },
                Alignment.Center,
            ) { Icon(FractionsIcons.Pencil, null, Modifier.size(Dimens.iconSmall), colors.icon) }
        },
        modifier = Modifier.fillMaxWidth(),
    ) { (list, button), constraints ->
        val gap = Space.x8.roundToPx()
        val buttonWidth = (constraints.maxWidth * NoteSize.BUTTON_SHARE).roundToInt()
        val listWidth = constraints.maxWidth - buttonWidth - gap
        val lowest = (heightDp?.dp ?: NoteSize.lowest).roundToPx()
        val highest = (heightDp?.dp ?: NoteSize.list).roundToPx()
        // The list decides the height, and the button beside it is as tall.
        val listArea = list.measure(Constraints(listWidth, listWidth, lowest, highest))
        val buttonArea = button.measure(Constraints.fixed(buttonWidth, listArea.height))
        layout(constraints.maxWidth, listArea.height) {
            listArea.placeRelative(0, 0)
            buttonArea.placeRelative(listWidth + gap, 0)
        }
    }
}

@Composable
private fun NoteEntity.shownTitle(): String = title.trim().ifEmpty { stringResource(R.string.root_note_untitled) }

private fun shownDate(time: Long): String =
    DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()).format(Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()))

@Composable
private fun NoteRow(note: NoteEntity, onClick: () -> Unit) {
    val colors = FractionsTheme.colors
    Column(
        Modifier.fillMaxWidth().clip(Shapes.inner).background(colors.panel).clickable(role = Role.Button, onClick = onClick).padding(Space.x16),
        Arrangement.spacedBy(Space.x8),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.x8), verticalAlignment = Alignment.CenterVertically) {
            Text(note.shownTitle(), Modifier.weight(1f), style = FractionsType.itemTitle, color = colors.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(shownDate(note.updatedAt), style = FractionsType.captionStrong, color = colors.secondary, maxLines = 1)
        }
        if (note.content.isNotBlank()) {
            Text(note.content.trim(), style = FractionsType.bodySmall, color = colors.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Title and text of one note. Everything typed is saved at once, so there is no save button. */
@Composable
fun NoteEditor(draft: NoteDraft, height: Dp, active: Boolean, actions: NotesActions) {
    val colors = FractionsTheme.colors
    val note = draft.note
    val focus = LocalFocusManager.current
    val titleFocus = remember { FocusRequester() }
    var deleting by remember(note.id) { mutableStateOf(false) }
    LaunchedEffect(note.id) { if (draft.isNew && active) titleFocus.requestFocus() }
    BackHandler(active) { if (deleting) deleting = false else actions.close() }

    Column(Modifier.fillMaxWidth().height(height), Arrangement.spacedBy(Space.x8)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FractionsIconButton(FractionsIcons.Back, stringResource(R.string.root_notes_back), actions.close)
            Text(
                shownDate(note.updatedAt), Modifier.weight(1f).padding(end = Space.x16),
                style = FractionsType.captionStrong, color = colors.secondary,
            )
        }
        Column(
            Modifier.fillMaxWidth().weight(1f).clip(Shapes.inner).background(colors.panel).padding(Space.x16),
            Arrangement.spacedBy(Space.x12),
        ) {
            NoteField(
                note.title, { actions.edit(it, note.content) }, stringResource(R.string.root_note_title), FractionsType.largeTitle,
                Modifier.focusRequester(titleFocus),
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }),
            )
            NoteField(
                note.content, { actions.edit(note.title, it) }, stringResource(R.string.root_note_text), FractionsType.body,
                Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
        }
        if (deleting) {
            Text(
                stringResource(R.string.root_note_delete_question), Modifier.padding(start = Space.x12, top = Space.x4),
                style = FractionsType.labelStrong, color = colors.title,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Space.x16)) {
                EditorButton(FractionsIcons.Check, stringResource(R.string.root_yes), Modifier.weight(1f), actions.delete)
                EditorButton(FractionsIcons.Close, stringResource(R.string.root_no), Modifier.weight(1f)) { deleting = false }
            }
        } else {
            EditorButton(FractionsIcons.Trash, stringResource(R.string.delete), Modifier.fillMaxWidth()) {
                focus.clearFocus()
                deleting = true
            }
        }
    }
}

@Composable
private fun NoteField(
    value: String,
    onChange: (String) -> Unit,
    hint: String,
    style: TextStyle,
    modifier: Modifier,
    keyboardOptions: KeyboardOptions,
    singleLine: Boolean = false,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val colors = FractionsTheme.colors
    val input = rememberTextInput(value, onChange)
    BasicTextField(
        value = input.field,
        onValueChange = input::onChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = singleLine,
        textStyle = style.copy(color = colors.title),
        cursorBrush = SolidColor(colors.title),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
    ) { field ->
        Box {
            if (input.field.text.isEmpty()) Text(hint, style = style, color = colors.secondary.copy(alpha = 0.5f))
            field()
        }
    }
}

@Composable
private fun EditorButton(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    val colors = FractionsTheme.colors
    Row(
        modifier.heightIn(min = NoteSize.confirmHeight).clip(Shapes.tile).background(colors.panel)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = Space.x16),
        Arrangement.spacedBy(NoteSize.confirmGap),
        Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(Dimens.iconTiny), colors.icon)
        Text(label, style = FractionsType.labelStrong, color = colors.title)
    }
}

/** The notes on the Tiles page: the newest one, and a button for another. */
@Composable
fun PinnedNotes(notes: List<NoteEntity>?, onOpen: () -> Unit, onCreate: () -> Unit) {
    val colors = FractionsTheme.colors
    val newest = notes?.firstOrNull()
    Row(
        Modifier.fillMaxWidth().height(RootLimits.PINNED_ROW_DP.dp).clickable(role = Role.Button, onClick = onOpen).padding(start = Space.x12),
        Arrangement.spacedBy(Space.x12),
        Alignment.CenterVertically,
    ) {
        Icon(FractionsIcons.Notes, null, Modifier.size(Dimens.iconSmall), colors.icon)
        Column(Modifier.weight(1f), Arrangement.spacedBy(Space.x2)) {
            Text(
                newest?.shownTitle() ?: stringResource(R.string.root_note_text),
                style = FractionsType.labelStrong, color = colors.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (newest != null && newest.content.isNotBlank()) {
                Text(newest.content.trim(), style = FractionsType.small, color = colors.secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        FractionsIconButton(FractionsIcons.Pencil, stringResource(R.string.root_note_new), onCreate)
    }
}
