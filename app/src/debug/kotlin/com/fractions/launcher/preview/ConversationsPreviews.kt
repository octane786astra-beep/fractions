package com.fractions.launcher.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.fractions.launcher.core.data.apps.AppKey
import com.fractions.launcher.core.data.conversations.ChatThread
import com.fractions.launcher.core.data.conversations.Conversation
import com.fractions.launcher.core.data.conversations.LastMessage
import com.fractions.launcher.core.data.db.MessageEntity
import com.fractions.launcher.core.data.db.TagEntity
import com.fractions.launcher.core.theme.ThemeMode
import com.fractions.launcher.core.ui.FractionsSheet
import com.fractions.launcher.core.ui.nav.HomePage
import com.fractions.launcher.core.ui.nav.ShellState
import com.fractions.launcher.feature.conversations.ArchivedContent
import com.fractions.launcher.feature.conversations.ChatApp
import com.fractions.launcher.feature.conversations.ChatAppChoice
import com.fractions.launcher.feature.conversations.ChipLayer
import com.fractions.launcher.feature.conversations.ConversationFilter
import com.fractions.launcher.feature.conversations.ConversationItem
import com.fractions.launcher.feature.conversations.ConversationSheet
import com.fractions.launcher.feature.conversations.ConversationSheets
import com.fractions.launcher.feature.conversations.ConversationsActions
import com.fractions.launcher.feature.conversations.ConversationsContent
import com.fractions.launcher.feature.conversations.ConversationsState
import com.fractions.launcher.feature.conversations.FilterChips
import com.fractions.launcher.feature.conversations.ManageTagsContent
import com.fractions.launcher.feature.conversations.ReplyTarget
import com.fractions.launcher.feature.conversations.SelectionActions
import com.fractions.launcher.feature.conversations.SelectionPills
import com.fractions.launcher.feature.conversations.SetupActions
import com.fractions.launcher.feature.conversations.SetupContent
import com.fractions.launcher.feature.conversations.SetupState
import com.fractions.launcher.feature.conversations.SheetActions
import com.fractions.launcher.feature.conversations.TagActions
import com.fractions.launcher.feature.conversations.TagEditor
import com.fractions.launcher.feature.conversations.TagUse
import com.fractions.launcher.feature.conversations.ThreadActions
import com.fractions.launcher.feature.conversations.ThreadContent
import com.fractions.launcher.feature.conversations.ThreadState
import com.fractions.launcher.feature.conversations.threadEntries
import java.time.LocalDate
import java.time.ZoneId

/** Everybody in these previews is invented. */
private object Chats {
    val family = TagEntity("Family", "\uD83C\uDFE0")
    val club = TagEntity("Climbing", "\u26F0\uFE0F")
    val tags = listOf(family, club)

    private val chatter = app("Chatter")
    private val friendly = app("Friendly")

    private fun app(name: String) = SampleApps.named(name).first().let { ChatApp(it.key, it.label) }

    fun at(hour: Int, minute: Int, daysAgo: Long = 0): Long =
        LocalDate.now().minusDays(daysAgo).atTime(hour, minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun chat(
        name: String,
        time: Long,
        last: LastMessage?,
        apps: List<ChatApp> = listOf(chatter),
        isGroup: Boolean = false,
        read: Boolean = true,
        muted: Boolean = false,
        pinned: Boolean = false,
        archived: Boolean = false,
        tags: List<TagEntity> = emptyList(),
    ) = ConversationItem(
        chat = Conversation(
            name, name, null, isGroup, time, last, read, muted, pinned, archived, tags,
            apps.map { ChatThread("$name-${it.label}", it.key.packageName, 0) },
        ),
        apps = apps,
    )

    private fun from(sender: String, text: String) = LastMessage(text, fromMe = false, sender = sender)

    val single = chat("Nora Lind", at(16, 36), null)
    val nora = chat("Nora Lind", at(16, 36), from("Nora Lind", "Are you coming on Saturday? I can pick you up at nine."), listOf(chatter, friendly), read = false, tags = listOf(family))
    val hikers = chat("Saturday climbers", at(15, 2), from("Emil", "The big wall is open again"), isGroup = true, read = false, tags = listOf(club), pinned = true)
    val tariq = chat("Tariq Aziz", at(11, 48), LastMessage("Thanks, I will send it tonight", fromMe = true, sender = null), listOf(friendly))
    val longName = chat("Margarethe von Hohenstein", at(9, 5, daysAgo = 1), from("Margarethe", "Photo"), muted = true, tags = listOf(family, club))
    val bakery = chat("Corner bakery", at(8, 30, daysAgo = 9), from("Corner bakery", "Your order is ready"), listOf(friendly), archived = true)
    val all = listOf(nora, hikers, tariq, longName, bakery)
    val visible = all.filter { !it.chat.archived }

    val state = ConversationsState(all = all, shown = visible, tags = tags)

    private var id = 0L
    private fun message(sender: String?, text: String, time: Long) = MessageEntity(++id, "t", sender, text, time, fromMe = sender == null)

    private val messages = listOf(
        message("Nora Lind", "Did you find the tent?", at(19, 10, daysAgo = 1)),
        message(null, "Yes, it was behind the bikes the whole time", at(19, 12, daysAgo = 1)),
        message(null, "One pole is missing though", at(19, 12, daysAgo = 1)),
        message("Nora Lind", "Good morning!", at(9, 1)),
        message("Nora Lind", "Emil has a spare one. He brings it on Friday, together with the stove and the blue lamp.", at(9, 2)),
        message(null, "Perfect", at(9, 20)),
        message("Nora Lind", "Are you coming on Saturday? I can pick you up at nine.", at(16, 36)),
    )
    private val groupMessages = listOf(
        message("Emil", "The big wall is open again", at(14, 40)),
        message("Emil", "Who is in?", at(14, 41)),
        message("Priya", "Me!", at(14, 50)),
        message(null, "I will bring the rope", at(15, 2)),
    )

    fun thread(canReply: Boolean) = ThreadState(
        item = nora,
        entries = threadEntries(messages, isGroup = false, zone = ZoneId.systemDefault()),
        targets = if (canReply) nora.chat.threads.zip(nora.apps) { thread, app -> ReplyTarget(thread.id, app) } else emptyList(),
    )

    fun group() = ThreadState(
        item = hikers,
        entries = threadEntries(groupMessages, isGroup = true, zone = ZoneId.systemDefault()),
        targets = listOf(ReplyTarget(hikers.chat.threads.first().id, hikers.apps.first())),
    )

    fun setup(hasAccess: Boolean) = SetupState(
        hasAccess = hasAccess,
        replaceNotifications = true,
        // One preview shows the hint about the missing permission, the other the plain text.
        canNotify = hasAccess,
        readRealApps = false,
        apps = listOf(chatter, friendly).map { ChatAppChoice(it, installed = true, chosen = true) } +
            ChatAppChoice(ChatApp(AppKey("com.example.quickchat", ""), "Quick Chat"), installed = false, chosen = false),
    )
}

private object NoSelectionActions : SelectionActions
private object NoSheetActions : SheetActions

@Composable
private fun Page(state: ConversationsState, change: ShellState.() -> Unit = {}) = PagePreview(HomePage.CONVERSATIONS, change) { shell ->
    ConversationsContent(state, ConversationsActions())
    ChipLayer(shell) {
        if (state.selected.isEmpty()) FilterChips(state.tags, state.filter, {}) else SelectionPills(state.selected, NoSelectionActions)
    }
}

/** One chat without text, setup not finished. */
@Preview(device = PHONE)
@Composable
fun ConversationsDark() = PhonePreview(ThemeMode.DARK) {
    Page(ConversationsState(all = listOf(Chats.single), shown = listOf(Chats.single), setupDone = false))
}

/** Several chats: unread, pinned, muted, merged and tagged. */
@Preview(device = FOUR_PHONES)
@Composable
fun ConversationsAll() = FourThemes { mode ->
    if (mode == ThemeMode.LIGHT || mode == ThemeMode.SUN) {
        val filter = ConversationFilter.Unread
        Page(Chats.state.copy(filter = filter, shown = Chats.visible.filter { !it.chat.read }))
    } else {
        Page(Chats.state)
    }
}

/** No access, no chats yet, nothing for the filter, a search. */
@Preview(device = FOUR_PHONES)
@Composable
fun ConversationsStates() = FourThemes { mode ->
    when (mode) {
        ThemeMode.DARK -> Page(ConversationsState(hasAccess = false, setupDone = false))
        ThemeMode.LIGHT -> Page(ConversationsState())
        ThemeMode.SUN -> Page(Chats.state.copy(shown = emptyList(), filter = ConversationFilter.Tagged("Climbing")))
        ThemeMode.FOCUS -> Page(Chats.state.copy(shown = listOf(Chats.nora), query = "saturday"), change = { query = "saturday" })
    }
}

@Preview(device = FOUR_PHONES)
@Composable
fun ConversationsSelection() = FourThemes { mode ->
    val selected = if (mode == ThemeMode.DARK || mode == ThemeMode.SUN) setOf(Chats.nora.id) else setOf(Chats.tariq.id, Chats.longName.id)
    Page(Chats.state.copy(selection = selected))
}

@Preview(device = FOUR_PHONES)
@Composable
fun ConversationsSheets() = FourThemes { mode ->
    Page(Chats.state)
    val sheet = when (mode) {
        ThemeMode.DARK -> ConversationSheet.Tags(listOf(Chats.nora.id))
        ThemeMode.LIGHT -> ConversationSheet.Merge(listOf(Chats.tariq, Chats.longName))
        ThemeMode.SUN -> ConversationSheet.Rename(Chats.nora)
        ThemeMode.FOCUS -> ConversationSheet.Remove(listOf(Chats.nora, Chats.tariq))
    }
    ConversationSheets(sheet, Chats.state, NoSheetActions)
}

@Preview(device = PHONE)
@Composable
fun ThreadDark() = PhonePreview(ThemeMode.DARK, blur = 1f) { ThreadContent(Chats.thread(canReply = true), "", ThreadActions()) }

/** A person in two apps, the same chat without a notification to reply to, and a group. */
@Preview(device = FOUR_PHONES)
@Composable
fun ThreadAll() = FourThemes(blur = 1f) { mode ->
    when (mode) {
        ThemeMode.DARK -> ThreadContent(Chats.group(), "", ThreadActions())
        ThemeMode.LIGHT -> ThreadContent(Chats.thread(canReply = false), "", ThreadActions())
        ThemeMode.SUN -> ThreadContent(Chats.group(), "See you at the station, I will wait next to the old clock tower like last time", ThreadActions())
        ThemeMode.FOCUS -> ThreadContent(Chats.thread(canReply = true), "", ThreadActions())
    }
}

@Preview(device = PHONE)
@Composable
fun ConversationsSetupDark() = PhonePreview(ThemeMode.DARK, blur = 1f) { SetupContent(Chats.setup(hasAccess = false), SetupActions()) }

@Preview(device = FOUR_PHONES)
@Composable
fun ConversationsSetupAll() = FourThemes(blur = 1f) { SetupContent(Chats.setup(hasAccess = true), SetupActions()) }

/** Filled and empty archive, filled and empty tag list. */
@Preview(device = FOUR_PHONES)
@Composable
fun ArchiveAndTags() = FourThemes(blur = 1f) { mode ->
    when (mode) {
        ThemeMode.DARK -> ArchivedContent(Chats.state.copy(selection = setOf(Chats.bakery.id)), ConversationsActions(), NoSelectionActions, {})
        ThemeMode.LIGHT -> ArchivedContent(ConversationsState(), ConversationsActions(), NoSelectionActions, {})
        ThemeMode.SUN -> ManageTagsContent(Chats.tags.map { TagUse(it, 2) }, TagActions(), {})
        ThemeMode.FOCUS -> ManageTagsContent(emptyList(), TagActions(), {})
    }
}

@Preview(device = FOUR_PHONES)
@Composable
fun NewTagAll() = FourThemes { mode ->
    Page(Chats.state)
    FractionsSheet(true, {}) {
        val tag = Chats.family.takeIf { mode == ThemeMode.LIGHT || mode == ThemeMode.FOCUS }
        TagEditor(tag, Chats.tags.map { it.label }, onSave = { _, _ -> }, onDelete = if (tag != null) ({}) else null)
    }
}
