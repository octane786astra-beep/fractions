package com.fractions.launcher.feature.conversations

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.fractions.launcher.core.system.AppPermission
import com.fractions.launcher.core.theme.Motion
import com.fractions.launcher.core.ui.FractionsSheet
import com.fractions.launcher.core.ui.nav.Destination
import com.fractions.launcher.core.ui.nav.HomePage
import com.fractions.launcher.core.ui.nav.LocalNavigate
import com.fractions.launcher.core.ui.nav.LocalRequestPermission
import com.fractions.launcher.core.ui.nav.ShellState

@Composable
fun ConversationsPage(shell: ShellState) {
    val model: ConversationsViewModel = hiltViewModel()
    val state by model.state.collectAsStateWithLifecycle()
    val navigate = LocalNavigate.current
    val keyboard = LocalSoftwareKeyboardController.current
    val onPage = shell.page == HomePage.CONVERSATIONS
    val query = if (onPage) shell.query else ""

    LaunchedEffect(query) { model.search(query) }
    LaunchedEffect(onPage) { if (!onPage) model.clearSelection() }
    LaunchedEffect(shell) { shell.home.collect { model.clearSelection() } }
    // The list filters while typing, so the keyboard's action key only has to put the keyboard away.
    LaunchedEffect(shell, onPage) { if (onPage) shell.submit.collect { keyboard?.hide() } }
    BackHandler(onPage && state?.selection.orEmpty().isNotEmpty()) { model.clearSelection() }

    ConversationsContent(
        state = state,
        actions = remember(model, navigate, keyboard) {
            ConversationsActions(
                open = {
                    keyboard?.hide()
                    navigate(Destination.Thread(it.id))
                },
                select = { model.toggleSelected(it.id) },
                openSetup = { navigate(Destination.ConversationsSetup) },
                openArchive = {
                    model.clearSelection()
                    keyboard?.hide()
                    navigate(Destination.ArchivedConversations)
                },
            )
        },
    )
    ConversationSheets(model.sheet, state ?: ConversationsState(), model)
}

/** The filter chips above the input bar. They stay in place while the pages move, so the shell draws them. */
@Composable
fun ConversationChips(shell: ShellState) {
    val model: ConversationsViewModel = hiltViewModel()
    val state by model.state.collectAsStateWithLifecycle()
    ChipLayer(shell) {
        val current = state ?: return@ChipLayer
        if (current.selected.isEmpty()) FilterChips(current.tags, current.filter, model::toggleFilter) else SelectionPills(current.selected, model)
    }
}

/** Fades [row] in after the page has settled, and out in step with a swipe away from it. */
@Composable
fun ChipLayer(shell: ShellState, row: @Composable () -> Unit) {
    val settled = shell.page == HomePage.CONVERSATIONS
    val preview = LocalInspectionMode.current
    val fade = remember { Animatable(if (preview) 1f else 0f) }
    LaunchedEffect(settled) { if (settled) fade.animateTo(1f, Motion.chips()) else fade.snapTo(0f) }
    if (!settled) return
    Box(
        Modifier.fillMaxSize().padding(bottom = chipRowBottom()).graphicsLayer {
            val swipe = 1f - CHIPS_GONE_FACTOR * shell.distanceTo(HomePage.CONVERSATIONS)
            alpha = (fade.value * swipe).coerceIn(0f, 1f)
        },
        Alignment.BottomStart,
    ) { row() }
}

/** The chips have gone after four fifths of the way to the next page. */
private const val CHIPS_GONE_FACTOR = 1.25f

@Composable
fun ThreadScreen(threadId: String, onClose: () -> Unit) {
    val model: ThreadViewModel = hiltViewModel()
    val state by remember(model, threadId) { model.state(threadId) }.collectAsStateWithLifecycle(ThreadState())
    var draft by remember(threadId) { mutableStateOf("") }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(threadId, lifecycle) {
        // Read again on every return: a reply from the notification that could not be sent is added to the draft.
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val saved = model.draft(threadId)
            if (saved.startsWith(draft)) draft = saved
        }
    }

    val chat = state.item?.chat
    val threadIds = chat?.threadIds.orEmpty().toSet()
    LifecycleResumeEffect(threadIds) {
        model.onShown(threadIds)
        onPauseOrDispose { model.onHidden(threadIds) }
    }
    // Also while the conversation is open: whatever arrives has been seen.
    LaunchedEffect(chat?.read, chat?.lastTime) { if (chat != null && !chat.read) model.markRead(chat.threadIds) }
    LaunchedEffect(state.removed) { if (state.removed) onClose() }

    fun changeDraft(text: String) {
        draft = text
        model.saveDraft(threadId, text)
    }
    ThreadContent(
        state = state,
        draft = draft,
        actions = ThreadActions(
            close = onClose,
            openInApp = model::openInApp,
            changeDraft = ::changeDraft,
            send = { target ->
                val text = draft.trim()
                changeDraft("")
                model.send(target.threadId, text, onFailure = { changeDraft(text) })
            },
            deleteMessage = model::deleteMessage,
        ),
    )
}

@Composable
fun ConversationsSetupScreen(onClose: () -> Unit) {
    val model: ConversationsSetupViewModel = hiltViewModel()
    val state by model.state.collectAsStateWithLifecycle()
    val request = LocalRequestPermission.current
    SetupContent(
        state = state,
        actions = SetupActions(
            requestAccess = { request(AppPermission.NOTIFICATION_ACCESS) },
            setReplaceNotifications = { on ->
                model.setReplaceNotifications(on)
                if (on && state?.canNotify == false) request(AppPermission.POST_NOTIFICATIONS)
            },
            setReadRealApps = model::setReadRealApps,
            setApp = model::setApp,
            finish = {
                model.finish()
                onClose()
            },
            close = onClose,
        ),
    )
}

@Composable
fun ArchivedConversationsScreen(onClose: () -> Unit) {
    val model: ConversationsViewModel = hiltViewModel(key = "archived")
    val state by model.state.collectAsStateWithLifecycle()
    val navigate = LocalNavigate.current
    LaunchedEffect(model) { model.clearSelection() }
    BackHandler(state?.selection.orEmpty().isNotEmpty()) { model.clearSelection() }
    ArchivedContent(
        state = state,
        actions = ConversationsActions(open = { navigate(Destination.Thread(it.id)) }, select = { model.toggleSelected(it.id) }),
        selectionActions = model,
        onClose = onClose,
    )
    ConversationSheets(model.sheet, state ?: ConversationsState(), model)
}

@Composable
fun ManageTagsScreen(onClose: () -> Unit) {
    val model: TagsViewModel = hiltViewModel()
    val tags by model.tags.collectAsStateWithLifecycle()
    ManageTagsContent(tags, TagActions(model::create, model::update, model::delete), onClose)
}

@Composable
fun NewTagSheet(visible: Boolean, onDismiss: () -> Unit) {
    val model: TagsViewModel = hiltViewModel()
    val tags by model.tags.collectAsStateWithLifecycle()
    FractionsSheet(visible, onDismiss) {
        TagEditor(
            tag = null,
            taken = tags.orEmpty().map { it.tag.label },
            onSave = { label, emoji ->
                model.create(label, emoji)
                onDismiss()
            },
        )
    }
}
