package com.fractions.launcher.feature.root.notes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.FractionsSheet
import com.fractions.launcher.core.ui.rememberLast
import com.fractions.launcher.feature.root.freeContentHeight

@Composable
private fun actions(model: NotesViewModel) = remember(model) {
    NotesActions(create = model::create, open = model::open, edit = model::edit, close = model::close, delete = model::delete)
}

@Composable
fun NotesContent(heightDp: Int?, active: Boolean, model: NotesViewModel = hiltViewModel()) {
    val notes by model.notes.collectAsStateWithLifecycle()
    NotesCard(notes, model.draft, heightDp, active, actions(model))
}

/** On the Tiles page the editor opens in a sheet. */
@Composable
fun PinnedNotesContent(model: NotesViewModel = hiltViewModel()) {
    val notes by model.notes.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf(false) }
    val draft = model.draft
    PinnedNotes(
        notes,
        onOpen = {
            val newest = notes?.firstOrNull()
            if (newest == null) model.create() else model.open(newest)
            editing = true
        },
        onCreate = {
            model.create()
            editing = true
        },
    )
    val close = {
        editing = false
        model.close()
    }
    val shown = rememberLast(draft)
    FractionsSheet(visible = editing && draft != null, onDismiss = close) {
        if (shown != null) {
            key(shown.note.id) {
                NoteEditor(
                    shown, freeContentHeight() - Space.x64, active = true,
                    NotesActions(
                        edit = model::edit,
                        close = close,
                        delete = {
                            editing = false
                            model.delete()
                        },
                    ),
                )
            }
        }
    }
}
