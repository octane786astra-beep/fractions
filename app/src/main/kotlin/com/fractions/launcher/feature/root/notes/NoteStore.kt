package com.fractions.launcher.feature.root.notes

import com.fractions.launcher.core.data.AppScope
import com.fractions.launcher.core.data.db.NoteEntity
import com.fractions.launcher.core.data.db.RootDao
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/** Saves notes while they are typed. One queue keeps the changes in order and finishes them after the screen has closed. */
@Singleton
class NoteStore @Inject constructor(private val dao: RootDao, @AppScope scope: CoroutineScope) {
    private sealed interface Change
    private class Put(val note: NoteEntity) : Change
    private class Delete(val id: Long) : Change

    private val changes = Channel<Change>(Channel.UNLIMITED)

    val notes: Flow<List<NoteEntity>> = dao.notes()

    init {
        scope.launch {
            for (change in changes) {
                when (change) {
                    is Put -> dao.upsertNote(change.note)
                    is Delete -> dao.deleteNote(change.id)
                }
            }
        }
    }

    /** A note without any text is not kept. */
    fun save(note: NoteEntity) {
        changes.trySend(if (note.title.isBlank() && note.content.isBlank()) Delete(note.id) else Put(note))
    }

    fun delete(id: Long) {
        changes.trySend(Delete(id))
    }
}
