package com.fractions.launcher.feature.conversations

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fractions.launcher.R
import com.fractions.launcher.core.data.AppScope
import com.fractions.launcher.core.data.conversations.ConversationLogic
import com.fractions.launcher.core.data.conversations.ConversationsRepository
import com.fractions.launcher.core.data.conversations.MergeCandidate
import com.fractions.launcher.core.data.conversations.MergeResult
import com.fractions.launcher.core.data.settings.SettingsRepository
import com.fractions.launcher.core.system.AppPermission
import com.fractions.launcher.core.system.Permissions
import com.fractions.launcher.core.system.SystemActions
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the long-press pills do with the selected conversations. */
interface SelectionActions {
    fun markRead(items: List<ConversationItem>) = Unit
    fun rename(item: ConversationItem) = Unit
    fun chooseTags(items: List<ConversationItem>) = Unit
    fun setMuted(items: List<ConversationItem>, muted: Boolean) = Unit
    fun merge(items: List<ConversationItem>) = Unit
    fun unmerge(item: ConversationItem) = Unit
    fun setPinned(items: List<ConversationItem>, pinned: Boolean) = Unit
    fun setArchived(items: List<ConversationItem>, archived: Boolean) = Unit
    fun remove(items: List<ConversationItem>) = Unit
}

/** The page and the chips above the bar share one instance. The archive has its own, with its own selection. */
@HiltViewModel
class ConversationsViewModel @Inject constructor(
    items: ConversationItems,
    private val repository: ConversationsRepository,
    permissions: Permissions,
    settings: SettingsRepository,
    private val system: SystemActions,
    @param:AppScope private val appScope: CoroutineScope,
) : ViewModel(), SelectionActions, SheetActions {
    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow<ConversationFilter?>(null)
    private val selection = MutableStateFlow<Set<String>>(emptySet())

    var sheet by mutableStateOf<ConversationSheet?>(null)
        private set

    private class Search(val query: String, val hits: Set<String>)
    private class View(val search: Search, val filter: ConversationFilter?, val selection: Set<String>)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val search: Flow<Search> = combine(query, repository.conversations) { text, _ -> text.trim() }.mapLatest { text ->
        if (text.isEmpty()) {
            Search("", emptySet())
        } else {
            delay(TYPING_PAUSE_MS)
            Search(text, repository.threadsWith(text))
        }
    }

    /** Null until the first load. */
    val state: StateFlow<ConversationsState?> = combine(
        items.all,
        repository.tags,
        combine(search, filter, selection) { found, chosen, ids -> View(found, chosen, ids) },
        permissions.granted,
        settings.settings,
    ) { all, tags, view, granted, current ->
        val shownFilter = view.filter.ifStillValid(tags)
        ConversationsState(
            all = all,
            shown = all.filter { !it.chat.archived && it.chat.matches(shownFilter) && it.chat.matches(view.search.query, view.search.hits) },
            tags = tags,
            filter = shownFilter,
            query = view.search.query,
            selection = view.selection,
            hasAccess = AppPermission.NOTIFICATION_ACCESS in granted,
            setupDone = current.conversationsSetupDone,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun search(text: String) {
        query.value = text
    }

    /** Choosing the active filter again removes it. */
    fun toggleFilter(chosen: ConversationFilter) = filter.update { if (it == chosen) null else chosen }

    fun toggleSelected(id: String) = selection.update { if (id in it) it - id else it + id }

    fun clearSelection() {
        selection.value = emptySet()
    }

    override fun markRead(items: List<ConversationItem>) = change { repository.markRead(items.threadIds()) }

    override fun setMuted(items: List<ConversationItem>, muted: Boolean) =
        change(if (muted) R.string.conversations_muted else R.string.conversations_unmuted) { repository.setMuted(items.threadIds(), muted) }

    override fun setPinned(items: List<ConversationItem>, pinned: Boolean) =
        change(if (pinned) R.string.conversations_pinned else R.string.conversations_unpinned) { repository.setPinned(items.threadIds(), pinned) }

    override fun setArchived(items: List<ConversationItem>, archived: Boolean) =
        change(if (archived) R.string.conversations_archived else R.string.conversations_unarchived) { repository.setArchived(items.threadIds(), archived) }

    override fun rename(item: ConversationItem) = show(ConversationSheet.Rename(item))
    override fun chooseTags(items: List<ConversationItem>) = show(ConversationSheet.Tags(items.map { it.id }))
    override fun unmerge(item: ConversationItem) = show(ConversationSheet.Unmerge(item))
    override fun remove(items: List<ConversationItem>) = show(ConversationSheet.Remove(items))

    override fun merge(items: List<ConversationItem>) {
        val threads = items.flatMap { item -> item.chat.threads.map { MergeCandidate(it.id, it.packageName, item.chat.isGroup) } }
        when (ConversationLogic.canMerge(threads)) {
            MergeResult.OK -> show(ConversationSheet.Merge(items))
            MergeResult.GROUP -> system.toast(R.string.conversations_merge_group)
            MergeResult.SAME_APP -> system.toast(R.string.conversations_merge_same_app)
            MergeResult.TOO_FEW -> Unit
        }
    }

    override fun dismiss() {
        sheet = null
    }

    override fun confirmRename(item: ConversationItem, name: String) = finish { repository.rename(item.id, name) }

    override fun confirmRemove(items: List<ConversationItem>) = finish(R.string.conversations_removed) { repository.remove(items.threadIds()) }

    override fun confirmMerge(items: List<ConversationItem>, main: String) = finish(R.string.conversations_merged) { repository.merge(items.threadIds(), main) }

    override fun confirmUnmerge(item: ConversationItem) = finish(R.string.conversations_unmerged) { repository.unmerge(item.chat.threadIds) }

    override fun setTag(items: List<ConversationItem>, label: String, on: Boolean) = change { repository.setTag(items.map { it.chat }, label, on) }

    override fun createTag(items: List<ConversationItem>, label: String, emoji: String) = change {
        if (repository.createTag(label, emoji)) repository.setTag(items.map { it.chat }, label, true)
    }

    private fun show(next: ConversationSheet) {
        clearSelection()
        sheet = next
    }

    private fun finish(@StringRes message: Int? = null, block: suspend () -> Unit) {
        dismiss()
        change(message, block)
    }

    private fun change(@StringRes message: Int? = null, block: suspend () -> Unit) {
        clearSelection()
        appScope.launch {
            block()
            if (message != null) withContext(Dispatchers.Main) { system.toast(message) }
        }
    }

    private fun List<ConversationItem>.threadIds() = flatMap { it.chat.threadIds }

    private companion object {
        const val TYPING_PAUSE_MS = 120L
    }
}
