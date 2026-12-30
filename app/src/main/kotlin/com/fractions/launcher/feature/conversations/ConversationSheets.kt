package com.fractions.launcher.feature.conversations

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fractions.launcher.R
import com.fractions.launcher.core.data.db.TagEntity
import com.fractions.launcher.core.theme.Dimens
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.AppIcon
import com.fractions.launcher.core.ui.ConfirmContent
import com.fractions.launcher.core.ui.FractionsButton
import com.fractions.launcher.core.ui.FractionsSheet
import com.fractions.launcher.core.ui.FractionsTextField
import com.fractions.launcher.core.ui.icons.FractionsIcons

private object SheetSize {
    val Row = 52.dp
    val Avatar = 34.dp
    const val NAME_LENGTH = 30
}

sealed interface ConversationSheet {
    data class Rename(val item: ConversationItem) : ConversationSheet
    data class Tags(val ids: List<String>) : ConversationSheet
    data class Merge(val items: List<ConversationItem>) : ConversationSheet
    data class Unmerge(val item: ConversationItem) : ConversationSheet
    data class Remove(val items: List<ConversationItem>) : ConversationSheet
}

interface SheetActions {
    fun dismiss() = Unit
    fun confirmRename(item: ConversationItem, name: String) = Unit
    fun confirmRemove(items: List<ConversationItem>) = Unit
    fun confirmMerge(items: List<ConversationItem>, main: String) = Unit
    fun confirmUnmerge(item: ConversationItem) = Unit
    fun setTag(items: List<ConversationItem>, label: String, on: Boolean) = Unit

    /** Creates a tag and gives it to [items]. */
    fun createTag(items: List<ConversationItem>, label: String, emoji: String) = Unit
}

@Composable
fun ConversationSheets(sheet: ConversationSheet?, state: ConversationsState, actions: SheetActions) {
    FractionsSheet(visible = sheet != null, onDismiss = actions::dismiss) {
        when (sheet) {
            is ConversationSheet.Rename -> RenameContent(sheet.item, actions)
            is ConversationSheet.Tags -> TagsContent(state.all.filter { it.id in sheet.ids }, state.tags, actions)
            is ConversationSheet.Merge -> MergeContent(sheet.items, actions)
            is ConversationSheet.Unmerge -> ConfirmContent(
                title = stringResource(R.string.conversations_unmerge_title),
                text = stringResource(R.string.conversations_unmerge_text),
                confirm = stringResource(R.string.conversations_unmerge),
                cancel = stringResource(R.string.cancel),
                onConfirm = { actions.confirmUnmerge(sheet.item) },
                onCancel = actions::dismiss,
            )
            is ConversationSheet.Remove -> ConfirmContent(
                title = pluralStringResource(R.plurals.conversations_remove_title, sheet.items.size, sheet.items.size),
                text = stringResource(R.string.conversations_remove_text),
                confirm = stringResource(R.string.remove),
                cancel = stringResource(R.string.cancel),
                onConfirm = { actions.confirmRemove(sheet.items) },
                onCancel = actions::dismiss,
            )
            null -> Unit
        }
    }
}

@Composable
private fun ColumnScope.RenameContent(item: ConversationItem, actions: SheetActions) {
    var name by remember { mutableStateOf(item.chat.title) }
    val save = { actions.confirmRename(item, name) }
    Text(stringResource(R.string.rename), style = FractionsType.sheetTitle, color = FractionsTheme.colors.title)
    FractionsTextField(
        value = name,
        onChange = { name = it.take(SheetSize.NAME_LENGTH) },
        hint = stringResource(R.string.conversations_rename_hint),
        modifier = Modifier.padding(top = Space.x20),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { save() }),
    )
    Row(Modifier.padding(top = Space.x24).fillMaxWidth(), Arrangement.spacedBy(Space.x12)) {
        FractionsButton(stringResource(R.string.cancel), actions::dismiss, Modifier.weight(1f), filled = false)
        FractionsButton(stringResource(R.string.done), save, Modifier.weight(1f))
    }
}

/** Every tap is stored at once. "New" turns the sheet into the tag editor. */
@Composable
private fun ColumnScope.TagsContent(items: List<ConversationItem>, tags: List<TagEntity>, actions: SheetActions) {
    val colors = FractionsTheme.colors
    var editing by remember { mutableStateOf(false) }
    if (editing) {
        TagEditor(tag = null, taken = tags.map { it.label }, onSave = { label, emoji ->
            actions.createTag(items, label, emoji)
            editing = false
        })
        return
    }
    val single = items.singleOrNull()
    Text(stringResource(if (single != null) R.string.conversations_choose_tags else R.string.conversations_add_tag), style = FractionsType.sheetTitle, color = colors.title)
    val explanation = when {
        tags.isEmpty() -> stringResource(R.string.conversations_no_tags_yet)
        single != null -> stringResource(R.string.conversations_choose_tags_for, single.chat.title)
        else -> pluralStringResource(R.plurals.conversations_choose_tags_many, items.size, items.size)
    }
    Text(explanation, Modifier.padding(top = Space.x8, bottom = Space.x12), style = FractionsType.bodySmall, color = colors.description)
    LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(Space.x4)) {
        items(tags, key = { it.label }) { tag ->
            val chosen = items.isNotEmpty() && items.all { item -> item.chat.tags.any { it.label == tag.label } }
            Row(
                Modifier.fillMaxWidth().heightIn(min = SheetSize.Row).clip(Shapes.pill)
                    .background(if (chosen) colors.mark else Color.Transparent)
                    .toggleable(chosen, role = Role.Checkbox) { actions.setTag(items, tag.label, it) }
                    .padding(horizontal = Space.x10),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EmojiCircle(tag.emoji)
                Text(
                    stringResource(R.string.conversations_tag_name, tag.label), Modifier.weight(1f).padding(horizontal = Space.x12),
                    style = FractionsType.threadName, color = if (chosen) colors.onMark else colors.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (chosen) Icon(FractionsIcons.Check, null, Modifier.size(Dimens.iconSmall), colors.onMark)
            }
        }
    }
    Row(Modifier.padding(top = Space.x20).fillMaxWidth(), Arrangement.spacedBy(Space.x12)) {
        FractionsButton(stringResource(R.string.conversations_new_tag), { editing = true }, Modifier.weight(1f), filled = false)
        FractionsButton(stringResource(R.string.done), actions::dismiss, Modifier.weight(1f))
    }
}

@Composable
private fun ColumnScope.MergeContent(items: List<ConversationItem>, actions: SheetActions) {
    val colors = FractionsTheme.colors
    var main by remember { mutableStateOf(items.first().id) }
    Text(stringResource(R.string.conversations_merge_title), style = FractionsType.sheetTitle, color = colors.title)
    Text(stringResource(R.string.conversations_merge_text), Modifier.padding(top = Space.x8, bottom = Space.x12), style = FractionsType.bodySmall, color = colors.description)
    LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(Space.x4)) {
        items(items, key = { it.id }) { item ->
            val chosen = item.id == main
            val content = if (chosen) colors.onMark else colors.title
            Row(
                Modifier.fillMaxWidth().heightIn(min = SheetSize.Row).clip(Shapes.pill)
                    .background(if (chosen) colors.mark else Color.Transparent)
                    .selectable(chosen, role = Role.RadioButton) { main = item.id }
                    .padding(horizontal = Space.x10),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Avatar(item.picture, item.chat.isGroup, SheetSize.Avatar)
                Text(
                    item.chat.title, Modifier.weight(1f).padding(horizontal = Space.x12),
                    style = FractionsType.threadName, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                item.apps.forEach { AppIcon(it.key, it.label, content, Dimens.iconSmall, Modifier.padding(start = Space.x6)) }
            }
        }
    }
    Row(Modifier.padding(top = Space.x20).fillMaxWidth(), Arrangement.spacedBy(Space.x12)) {
        FractionsButton(stringResource(R.string.cancel), actions::dismiss, Modifier.weight(1f), filled = false)
        FractionsButton(stringResource(R.string.conversations_merge), { actions.confirmMerge(items, main) }, Modifier.weight(1f))
    }
}
