package com.fractions.launcher.feature.conversations

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fractions.launcher.R
import com.fractions.launcher.core.data.AppScope
import com.fractions.launcher.core.data.conversations.ConversationsRepository
import com.fractions.launcher.core.data.db.TagEntity
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.ConfirmContent
import com.fractions.launcher.core.ui.EmptyMessage
import com.fractions.launcher.core.ui.FractionsButton
import com.fractions.launcher.core.ui.FractionsIconButton
import com.fractions.launcher.core.ui.FractionsSheet
import com.fractions.launcher.core.ui.FractionsTextField
import com.fractions.launcher.core.ui.backdrop.frosted
import com.fractions.launcher.core.ui.icons.FractionsIcons
import com.fractions.launcher.core.ui.navigationBarHeight
import com.fractions.launcher.core.ui.statusBarHeight
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private object TagSize {
    val Circle = 34.dp
    val Choice = 40.dp
    val Row = 60.dp
    const val NAME_LENGTH = 16
    const val CHOICES_PER_ROW = 6
}

private val EmojiChoices = listOf(
    "\u2B50", "\uD83C\uDFE0", "\uD83D\uDCBC", "\uD83C\uDF93", "\u26BD", "\uD83C\uDFB5",
    "\u2708\uFE0F", "\uD83C\uDF55", "\uD83D\uDC36", "\uD83C\uDF31", "\uD83D\uDCDA", "\uD83C\uDFAE",
    "\uD83D\uDED2", "\uD83D\uDCA1", "\uD83D\uDD27", "\uD83C\uDF89", "\u2764\uFE0F", "\uD83D\uDD25",
)

@Composable
internal fun EmojiCircle(emoji: String, modifier: Modifier = Modifier) {
    Box(modifier.size(TagSize.Circle).background(FractionsTheme.colors.avatar, CircleShape), Alignment.Center) { Text(emoji, style = FractionsType.cardTitle) }
}

/** Emoji and name of a new tag, or of [tag]. [taken] holds the names of all tags. */
@Composable
fun ColumnScope.TagEditor(tag: TagEntity?, taken: List<String>, onSave: (label: String, emoji: String) -> Unit, onDelete: (() -> Unit)? = null) {
    val colors = FractionsTheme.colors
    var emoji by remember { mutableStateOf(tag?.emoji ?: EmojiChoices.first()) }
    var name by remember { mutableStateOf(tag?.label.orEmpty()) }
    val label = name.trim()
    val duplicate = taken.any { it.equals(label, ignoreCase = true) && it != tag?.label }
    val valid = label.isNotEmpty() && !duplicate
    val save = { if (valid) onSave(label, emoji) }

    Text(stringResource(if (tag == null) R.string.conversations_new_tag_title else R.string.conversations_edit_tag), style = FractionsType.sheetTitle, color = colors.title)
    Text(stringResource(R.string.conversations_tag_editor_text), Modifier.padding(top = Space.x8, bottom = Space.x12), style = FractionsType.bodySmall, color = colors.description)
    // An emoji from elsewhere, such as an earlier version, stays available.
    val choices = if (emoji in EmojiChoices) EmojiChoices else listOf(emoji) + EmojiChoices.dropLast(1)
    choices.chunked(TagSize.CHOICES_PER_ROW).forEach { row ->
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            row.forEach { choice ->
                Box(
                    Modifier.size(TagSize.Choice).clip(CircleShape)
                        .background(if (choice == emoji) colors.mark else Color.Transparent)
                        .selectable(choice == emoji, role = Role.RadioButton) { emoji = choice },
                    Alignment.Center,
                ) { Text(choice, style = FractionsType.listLetter) }
            }
        }
    }
    FractionsTextField(
        value = name,
        onChange = { name = it.trimStart('#', ' ').take(TagSize.NAME_LENGTH) },
        hint = stringResource(R.string.conversations_tag_hint),
        modifier = Modifier.padding(top = Space.x16),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { save() }),
    )
    if (duplicate) {
        Text(stringResource(R.string.conversations_tag_exists), Modifier.padding(top = Space.x8), style = FractionsType.bodySmall, color = colors.destructive)
    }
    Row(Modifier.padding(top = Space.x20).fillMaxWidth(), Arrangement.spacedBy(Space.x12)) {
        if (onDelete != null) FractionsButton(stringResource(R.string.delete), onDelete, Modifier.weight(1f), filled = false)
        FractionsButton(stringResource(R.string.conversations_save), save, Modifier.weight(1f), enabled = valid)
    }
}

@Immutable
data class TagUse(val tag: TagEntity, val conversations: Int)

@HiltViewModel
class TagsViewModel @Inject constructor(
    private val repository: ConversationsRepository,
    @param:AppScope private val appScope: CoroutineScope,
) : ViewModel() {
    /** Null until the first load. */
    val tags: StateFlow<List<TagUse>?> = combine(repository.tags, repository.conversations.filterNotNull()) { tags, chats ->
        tags.map { tag -> TagUse(tag, chats.count { chat -> chat.tags.any { it.label == tag.label } }) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun create(label: String, emoji: String) {
        appScope.launch { repository.createTag(label, emoji) }
    }

    fun update(tag: TagEntity, label: String, emoji: String) {
        appScope.launch { repository.updateTag(tag.label, label, emoji) }
    }

    fun delete(tag: TagEntity) {
        appScope.launch { repository.deleteTag(tag.label) }
    }
}

@Immutable
data class TagActions(
    val create: (label: String, emoji: String) -> Unit = { _, _ -> },
    val update: (tag: TagEntity, label: String, emoji: String) -> Unit = { _, _, _ -> },
    val delete: (TagEntity) -> Unit = {},
)

/** The list of tags. [tags] is null while loading. */
@Composable
fun ManageTagsContent(tags: List<TagUse>?, actions: TagActions, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val colors = FractionsTheme.colors
    var adding by remember { mutableStateOf(false) }
    var edited by remember { mutableStateOf<TagEntity?>(null) }
    Column(modifier.fillMaxSize().padding(top = statusBarHeight())) {
        ScreenHeader(stringResource(R.string.conversations_tags), onClose) {
            FractionsIconButton(FractionsIcons.Plus, stringResource(R.string.conversations_new_tag_title), { adding = true })
        }
        when {
            tags == null -> Unit
            tags.isEmpty() -> Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
                EmptyMessage(stringResource(R.string.conversations_no_tags), text = stringResource(R.string.conversations_no_tags_text), icon = FractionsIcons.Tag)
            }
            else -> LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = Space.x16, end = Space.x16, top = Space.x8, bottom = navigationBarHeight() + Space.x16),
                verticalArrangement = Arrangement.spacedBy(Space.x8),
            ) { items(tags, key = { it.tag.label }) { use -> TagRow(use) { edited = use.tag } } }
        }
    }
    val taken = tags.orEmpty().map { it.tag.label }
    FractionsSheet(adding, { adding = false }) {
        TagEditor(null, taken, onSave = { label, emoji ->
            actions.create(label, emoji)
            adding = false
        })
    }
    val current = edited
    FractionsSheet(current != null, { edited = null }) { if (current != null) EditTag(current, taken, actions) { edited = null } }
}

@Composable
private fun ColumnScope.EditTag(tag: TagEntity, taken: List<String>, actions: TagActions, onDone: () -> Unit) {
    var deleting by remember { mutableStateOf(false) }
    if (deleting) {
        ConfirmContent(
            title = stringResource(R.string.conversations_delete_tag),
            text = stringResource(R.string.conversations_delete_tag_text, tag.label),
            confirm = stringResource(R.string.delete),
            cancel = stringResource(R.string.cancel),
            onConfirm = {
                actions.delete(tag)
                onDone()
            },
            onCancel = { deleting = false },
        )
    } else {
        TagEditor(
            tag, taken,
            onSave = { label, emoji ->
                actions.update(tag, label, emoji)
                onDone()
            },
            onDelete = { deleting = true },
        )
    }
}

@Composable
private fun TagRow(use: TagUse, onClick: () -> Unit) {
    val colors = FractionsTheme.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = TagSize.Row).frosted(colors.surface, Shapes.tile).clip(Shapes.tile)
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.conversations_edit_tag), onClick = onClick)
            .padding(horizontal = Space.x14),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EmojiCircle(use.tag.emoji)
        Text(
            stringResource(R.string.conversations_tag_name, use.tag.label), Modifier.weight(1f).padding(horizontal = Space.x12),
            style = FractionsType.threadName, color = colors.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Text(pluralStringResource(R.plurals.conversations_count, use.conversations, use.conversations), style = FractionsType.small, color = colors.description)
    }
}

/** Back button and title of the full-screen lists. */
@Composable
internal fun ScreenHeader(title: String, onClose: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().height(Space.x64).padding(horizontal = Space.x8), verticalAlignment = Alignment.CenterVertically) {
        FractionsIconButton(FractionsIcons.Back, stringResource(R.string.back), onClose)
        Text(title, Modifier.weight(1f).semantics { heading() }, style = FractionsType.pageTitle, color = FractionsTheme.colors.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
        trailing()
    }
}
