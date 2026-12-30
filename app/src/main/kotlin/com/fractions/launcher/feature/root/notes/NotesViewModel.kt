package com.fractions.launcher.feature.root.notes

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fractions.launcher.core.data.db.NoteEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/** The note in the editor. */
@Immutable
data class NoteDraft(val note: NoteEntity, val isNew: Boolean = false)

@HiltViewModel
class NotesViewModel @Inject constructor(private val store: NoteStore) : ViewModel() {
    /** Newest first. Null until the notes have been read. */
    val notes: StateFlow<List<NoteEntity>?> = store.notes.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    var draft by mutableStateOf<NoteDraft?>(null)
        private set

    fun create() {
        val now = System.currentTimeMillis()
        // The time is also the id, so that every later change of the unsaved note reaches the same row.
        draft = NoteDraft(NoteEntity(id = now, title = "", content = "", createdAt = now, updatedAt = now), isNew = true)
    }

    fun open(note: NoteEntity) {
        draft = NoteDraft(note)
    }

    fun edit(title: String, content: String) {
        val old = draft ?: return
        if (title == old.note.title && content == old.note.content) return
        val note = old.note.copy(title = title, content = content, updatedAt = System.currentTimeMillis())
        draft = old.copy(note = note)
        store.save(note)
    }

    fun close() {
        draft = null
    }

    fun delete() {
        draft?.let { store.delete(it.note.id) }
        draft = null
    }
}
