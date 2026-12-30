package com.fractions.launcher.core.data.conversations

import android.database.SQLException
import android.service.notification.StatusBarNotification
import androidx.room.withTransaction
import com.fractions.launcher.BuildConfig
import com.fractions.launcher.core.data.AppScope
import com.fractions.launcher.core.data.AppStartable
import com.fractions.launcher.core.data.apps.AppCatalog
import com.fractions.launcher.core.data.db.FractionsDatabase
import com.fractions.launcher.core.data.db.MessageEntity
import com.fractions.launcher.core.data.db.RemovedThreadEntity
import com.fractions.launcher.core.data.db.TagEntity
import com.fractions.launcher.core.data.db.ThreadEntity
import com.fractions.launcher.core.data.db.ThreadTagEntity
import com.fractions.launcher.core.data.settings.SettingsRepository
import com.fractions.launcher.core.system.ChatActions
import com.fractions.launcher.core.system.ChatAlert
import com.fractions.launcher.core.system.ChatNotification
import com.fractions.launcher.core.system.ChatNotificationReader
import com.fractions.launcher.core.system.ChatNotifier
import com.fractions.launcher.core.system.ChatPictures
import com.fractions.launcher.core.system.NotificationHub
import com.fractions.launcher.core.system.isGroupSummary
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Chats built from the notifications of the supported apps. Everything stays in the local database. */
@Singleton
class ConversationsRepository @Inject constructor(
    private val db: FractionsDatabase,
    private val hub: NotificationHub,
    private val reader: ChatNotificationReader,
    private val actions: ChatActions,
    private val pictures: ChatPictures,
    private val drafts: ReplyDrafts,
    private val notifier: ChatNotifier,
    private val settings: SettingsRepository,
    private val catalog: AppCatalog,
    @param:AppScope private val scope: CoroutineScope,
) : AppStartable {
    private val dao = db.conversations()

    /** The notification that last spoke for a thread. [kept] ones left the shade through us, so they can still take a reply. */
    private class Source(val notification: StatusBarNotification, val kept: Boolean)

    private val sources = MutableStateFlow<Map<String, Source>>(emptyMap())

    /** The threads that the user is looking at. */
    private val onScreen = MutableStateFlow<Set<String>>(emptySet())

    /** The threads that are being answered from our notification. It goes away by itself a moment later. */
    private val answering = MutableStateFlow<Set<String>>(emptySet())

    /** Held while our own notifications change, so that a chat which is read meanwhile cannot leave one behind. */
    private val alerts = Mutex()

    /** Newest first. Null until the first load. */
    val conversations: StateFlow<List<Conversation>?> = combine(dao.threads(), dao.tags(), dao.threadTags(), ::conversationsOf)
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), null)

    val tags: Flow<List<TagEntity>> = dao.tags()

    /** Ids of the threads that can be answered from here. */
    val answerable: Flow<Set<String>> = combine(sources, hub.active) { all, active ->
        all.filterValues { source ->
            (source.kept || source.notification.key in active) && ChatActions.replyAction(source.notification.notification) != null
        }.keys
    }.distinctUntilChanged().flowOn(Dispatchers.Default)

    fun messages(threadIds: List<String>): Flow<List<MessageEntity>> = dao.messages(threadIds)

    override fun start() {
        scope.launch {
            settings.settings.map { ChatApps.accepted(it, BuildConfig.TEST_BUILD) }.distinctUntilChanged().collectLatest { packages ->
                hub.posted
                    // What is in the shade already is read again. Known messages are recognised, so nothing appears twice.
                    .onSubscription { hub.active.value.values.sortedBy { it.postTime }.forEach { emit(it) } }
                    .filter { it.packageName in packages }
                    .collect(::receive)
            }
        }
    }

    private suspend fun receive(sbn: StatusBarNotification) {
        val replace = settings.current().replaceNotifications
        if (sbn.isGroupSummary) {
            if (replace) removeLonelySummary(sbn.groupKey, except = emptySet())
            return
        }
        val notification = reader.read(sbn) ?: return
        val id = ConversationLogic.threadId(notification.content) ?: return
        val picture = pictures.save(id, reader.picture(sbn, notification.content.isGroupConversation), dao.threadOnce(id)?.image)
        val stored = try {
            store(id, notification, picture)
        } catch (e: SQLException) {
            // Without room on the phone the message stays where it is: in the notification.
            return
        }
        if (stored == null) {
            picture?.let { pictures.delete(listOf(it)) }
            return
        }
        val hide = (replace || stored.muted) && sbn.isClearable
        remember(id, Source(sbn, kept = hide))
        if (hide) {
            hub.cancel(sbn.key)
            removeLonelySummary(sbn.groupKey, except = setOf(sbn.key))
        }
        // Without a connection to Android nothing was hidden.
        alert(id, stored.added, replaced = replace && hide && hub.connected.value, canReply = ChatActions.replyAction(sbn.notification) != null)
    }

    /** Shows, keeps or removes our own notification of a thread. The state is read again, because the user may have changed it by now. */
    private suspend fun alert(id: String, added: List<IncomingMessage>, replaced: Boolean, canReply: Boolean) = alerts.withLock {
        val thread = dao.threadOnce(id)
        val change = if (thread == null) {
            AlertChange.REMOVE
        } else {
            ChatAlerts.changeFor(added, replaced, thread.read, thread.muted, thread.archived, onScreen = id in onScreen.value)
        }
        // The chat app repeats the reply in its own notification, long before ours may go.
        if (change == AlertChange.REMOVE && id in answering.value) return@withLock
        when {
            thread == null || change == AlertChange.REMOVE -> notifier.cancel(id)
            change == AlertChange.ALERT -> notifier.show(alertOf(thread, ChatAlerts.messagesToShow(notifier.shown(id), added), canReply), isNew = true)
            else -> Unit
        }
    }

    private suspend fun alertOf(thread: ThreadEntity, messages: List<IncomingMessage>, canReply: Boolean): ChatAlert {
        val main = mainOf(thread)
        return ChatAlert(thread.id, main.shownTitle, thread.isGroup, thread.packageName, main.image, messages, canReply)
    }

    /** The thread that gives a merged conversation its id, name and photo, as in [conversationsOf]. */
    private suspend fun mainOf(thread: ThreadEntity): ThreadEntity = thread.mergedInto?.let { dao.threadOnce(it) } ?: thread

    /** Removes our notifications of the threads that need none any more. */
    private suspend fun clearAlerts(threadIds: List<String>) = alerts.withLock {
        threadIds.forEach { id ->
            val thread = dao.threadOnce(id)
            if (thread == null || thread.read || thread.muted || thread.archived) notifier.cancel(id)
        }
    }

    private class Stored(val muted: Boolean, val added: List<IncomingMessage>)

    /** Returns what was new, or null when the chat was removed and the notification only repeats its old messages. */
    private suspend fun store(id: String, notification: ChatNotification, picture: String?): Stored? = db.withTransaction {
        val content = notification.content
        val old = dao.threadOnce(id)
        // Also when the chat is back already: its next notification repeats the removed messages again.
        val messages = ConversationLogic.afterRemoval(content.messages, dao.removedUntil(id))
        if (old == null && messages.isEmpty()) return@withTransaction null
        val known = if (old == null) emptyList() else dao.latestMessages(id, COMPARED_MESSAGES).map { it.toIncoming() }
        val added = ConversationLogic.newMessages(known.asReversed(), messages)
        val title = ConversationLogic.threadTitle(content)
        // With own messages only, the title can be the user's name, which must not replace a known one.
        val named = title.isNotEmpty() && (old == null || content.isGroupConversation || content.messages.any { !it.fromMe })
        val newest = added.maxByOrNull { it.time }
        val thread = (old ?: ThreadEntity(id, content.packageName, notification.userSerial, notification.appLabel, isGroup = false, lastTime = 0, read = true)).let {
            it.copy(
                title = if (named) title else it.title,
                isGroup = it.isGroup || content.isGroupConversation,
                image = picture,
                lastTime = maxOf(it.lastTime, newest?.time ?: 0),
                // Every message counts here, also the echo of a reply, which has a later time than the reply itself.
                seenUntil = maxOf(it.seenUntil, messages.maxOfOrNull { message -> message.time } ?: 0),
                // An answer given in the chat app means that the chat was read there.
                read = newest?.fromMe ?: it.read,
            )
        }
        if (thread != old) dao.upsertThread(thread)
        if (added.isNotEmpty()) dao.insertMessages(added.map { MessageEntity(threadId = id, sender = it.sender, text = it.text, time = it.time, fromMe = it.fromMe) })
        Stored(thread.muted, added)
    }

    private fun remember(id: String, source: Source) = sources.update { old ->
        val active = hub.active.value
        // An app that uses one notification for several chats has redirected its reply button, so the older chat loses it.
        val others = old.filter { (thread, other) ->
            thread != id && other.notification.key != source.notification.key && (other.kept || other.notification.key in active)
        }
        (others.toList().takeLast(MAX_SOURCES - 1) + (id to source)).toMap()
    }

    /** Removes the summary line of a group whose last chat has gone. */
    private fun removeLonelySummary(groupKey: String, except: Set<String>) {
        val group = hub.active.value.values.filter { it.groupKey == groupKey && it.key !in except }
        if (group.all { it.isGroupSummary }) group.filter { it.isClearable }.forEach { hub.cancel(it.key) }
    }

    private fun sourceOf(threadId: String): StatusBarNotification? {
        val source = sources.value[threadId] ?: return null
        if (source.kept) return source.notification
        val current = hub.active.value[source.notification.key] ?: return null
        if (current === source.notification) return current
        // Updated a moment ago and not read yet. It may be about another chat by now.
        return current.takeIf { sbn -> reader.read(sbn)?.let { ConversationLogic.threadId(it.content) } == threadId }
    }

    /** Sends a reply through the notification and stores it. False when the notification can no longer do that. */
    suspend fun reply(threadId: String, text: String): Boolean {
        val sent = send(threadId, text)
        if (sent) clearAlerts(listOf(threadId))
        return sent
    }

    /** Sends a reply that was typed into our own notification. When that fails, the text becomes the draft of the conversation. */
    suspend fun replyFromNotification(threadId: String, text: String): Boolean {
        answering.update { it + threadId }
        return try {
            answer(threadId, text)
        } finally {
            answering.update { it - threadId }
        }
    }

    private suspend fun answer(threadId: String, text: String): Boolean {
        val sent = send(threadId, text)
        val thread = dao.threadOnce(threadId) ?: return sent
        if (!sent) {
            val conversationId = mainOf(thread).id
            val draft = drafts.load(conversationId)
            drafts.save(conversationId, if (draft.isBlank()) text else "$draft\n$text")
        }
        // Android shows the reply as being sent until the notification is posted again, also when it is cancelled.
        alerts.withLock {
            val shown = notifier.shown(threadId)
            if (shown.isNotEmpty()) {
                val messages = if (sent) shown + IncomingMessage(null, text, System.currentTimeMillis(), fromMe = true) else shown
                notifier.show(alertOf(thread, messages, canReply = sent), isNew = false, replyFailed = !sent)
            }
        }
        if (sent) {
            delay(SENT_REPLY_MS)
            clearAlerts(listOf(threadId))
        }
        return sent
    }

    private suspend fun send(threadId: String, text: String): Boolean {
        val source = sourceOf(threadId)
        if (source == null || !actions.reply(source.notification, text)) {
            sources.update { it - threadId }
            return false
        }
        db.withTransaction {
            val thread = dao.threadOnce(threadId) ?: return@withTransaction
            val now = System.currentTimeMillis()
            dao.insertMessages(listOf(MessageEntity(threadId = threadId, sender = null, text = text, time = now, fromMe = true)))
            dao.upsertThread(thread.copy(lastTime = maxOf(thread.lastTime, now), seenUntil = maxOf(thread.seenUntil, now), read = true))
        }
        return true
    }

    /** Opens the chat itself while its notification is there, otherwise the app. */
    suspend fun openInApp(thread: ChatThread): Boolean {
        val source = sourceOf(thread.id)
        if (source != null && actions.open(source.notification)) return true
        val apps = catalog.apps.first { it != null }.orEmpty()
        val app = apps.firstOrNull { it.packageName == thread.packageName && it.key.userSerial == thread.userSerial } ?: return false
        return catalog.launch(app.key)
    }

    /** Ids of the threads that contain [text]. */
    suspend fun threadsWith(text: String): Set<String> = dao.threadsWithText(escapeLike(text)).toSet()

    /** The id under which the list opens the conversation that [threadId] belongs to, or null when there is none. */
    suspend fun conversationId(threadId: String, onlyUnread: Boolean): String? {
        val thread = dao.threadOnce(threadId) ?: return null
        return if (onlyUnread && thread.read) null else mainOf(thread).id
    }

    /** While a conversation is on screen, its messages need no notification. */
    fun onShown(threadIds: Set<String>) {
        onScreen.update { it + threadIds }
        scope.launch { alerts.withLock { threadIds.forEach(notifier::cancel) } }
    }

    fun onHidden(threadIds: Set<String>) = onScreen.update { it - threadIds }

    suspend fun markRead(threadIds: List<String>) {
        dao.setRead(threadIds, true)
        clearAlerts(threadIds)
    }

    suspend fun setMuted(threadIds: List<String>, muted: Boolean) {
        change(threadIds) { it.copy(muted = muted) }
        clearAlerts(threadIds)
    }

    suspend fun setArchived(threadIds: List<String>, archived: Boolean) {
        change(threadIds) { it.copy(archived = archived) }
        clearAlerts(threadIds)
    }

    suspend fun setPinned(threadIds: List<String>, pinned: Boolean) {
        val time = if (pinned) System.currentTimeMillis() else null
        change(threadIds) { it.copy(pinnedAt = time) }
    }

    /** A blank name brings the original one back. */
    suspend fun rename(threadId: String, name: String) =
        change(listOf(threadId)) { thread -> thread.copy(customTitle = name.trim().takeIf { it.isNotEmpty() && it != thread.title }) }

    /** Deletes the chats here and their notifications, which would otherwise bring them back. */
    suspend fun remove(threadIds: List<String>) {
        val notifications = threadIds.mapNotNull(::sourceOf)
        val cancelled = notifications.map { it.key }.toSet()
        cancelled.forEach(hub::cancel)
        notifications.map { it.groupKey }.distinct().forEach { removeLonelySummary(it, except = cancelled) }
        sources.update { it - threadIds.toSet() }
        val images = db.withTransaction {
            val threads = threadIds.mapNotNull { dao.threadOnce(it) }
            dao.upsertRemoved(threads.map { RemovedThreadEntity(it.id, until = maxOf(it.seenUntil, it.lastTime)) })
            dao.deleteThreads(threadIds)
            threads.mapNotNull { it.image }
        }
        clearAlerts(threadIds)
        pictures.delete(images)
        // An unsent reply must not wait on the phone for the chat to return.
        threadIds.forEach { drafts.save(it, "") }
    }

    /** [main] gives the merged conversation its name, photo and state. */
    suspend fun merge(threadIds: List<String>, main: String): MergeResult {
        val result = join(threadIds, main)
        // The conversation may be muted or archived now.
        clearAlerts(threadIds)
        return result
    }

    private suspend fun join(threadIds: List<String>, main: String): MergeResult = db.withTransaction {
        val threads = threadIds.mapNotNull { dao.threadOnce(it) }
        val result = ConversationLogic.canMerge(threads.map { MergeCandidate(it.id, it.packageName, it.isGroup) })
        val first = threads.firstOrNull { it.id == main }
        if (result == MergeResult.OK && first != null) {
            dao.updateThreads(
                threads.map {
                    it.copy(
                        mergedInto = if (it.id == main) null else main,
                        muted = first.muted, archived = first.archived, pinnedAt = first.pinnedAt,
                    )
                },
            )
        }
        result
    }

    suspend fun unmerge(threadIds: List<String>) = change(threadIds) { it.copy(mergedInto = null) }

    private suspend fun change(threadIds: List<String>, edit: (ThreadEntity) -> ThreadEntity) = db.withTransaction {
        dao.updateThreads(threadIds.mapNotNull { dao.threadOnce(it) }.map(edit))
    }

    /** Leaves only a fingerprint, by which the message is recognised when its notification repeats it. */
    suspend fun deleteMessage(id: Long) = db.withTransaction {
        val message = dao.messageOnce(id)
        if (message != null && !message.deleted) {
            dao.updateMessage(message.copy(sender = null, text = ConversationLogic.fingerprint(message.toIncoming()), deleted = true))
            dao.refreshLastTime(message.threadId)
        }
    }

    private fun MessageEntity.toIncoming() = IncomingMessage(sender, text, time, fromMe, deleted)

    /** Adds or removes one tag for each of [conversations]. */
    suspend fun setTag(conversations: List<Conversation>, label: String, on: Boolean) = db.withTransaction {
        // Only this label is touched: the conversations may be older than a change made a moment ago.
        if (on) {
            dao.addThreadTags(conversations.map { ThreadTagEntity(label, it.id) })
        } else {
            dao.removeThreadTag(label, conversations.flatMap { it.threadIds })
        }
    }

    /** False when a tag with this name exists. */
    suspend fun createTag(label: String, emoji: String): Boolean =
        !isTaken(label) && dao.insertTag(TagEntity(label, emoji, System.currentTimeMillis())) != -1L

    /** False when another tag has the new name. */
    suspend fun updateTag(label: String, newLabel: String, emoji: String): Boolean {
        if (!newLabel.equals(label, ignoreCase = true) && isTaken(newLabel)) return false
        dao.updateTag(label, newLabel, emoji)
        return true
    }

    suspend fun deleteTag(label: String) = dao.deleteTag(label)

    private suspend fun isTaken(label: String): Boolean = dao.tags().first().any { it.label.equals(label, ignoreCase = true) }

    private companion object {
        const val STOP_AFTER_MS = 5_000L

        /** Older Android versions bring a notification back that is cancelled right after a reply. */
        const val SENT_REPLY_MS = 1_000L

        /** More than any app sends along in one notification. */
        const val COMPARED_MESSAGES = 100

        /** Notifications hold pictures, so only the latest are kept in memory. */
        const val MAX_SOURCES = 40
    }
}
