package com.fractions.launcher.feature.conversations

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fractions.launcher.R
import com.fractions.launcher.core.data.db.TagEntity
import com.fractions.launcher.core.theme.Dimens
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Glass
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.MenuPill
import com.fractions.launcher.core.ui.PillAction
import com.fractions.launcher.core.ui.backdrop.frosted
import com.fractions.launcher.core.ui.icons.FractionsIcons
import com.fractions.launcher.core.ui.keyboardOrNavigationHeight

private object ChipSize {
    val Height = 30.dp
    val Side = 12.5.dp
    /** The row is higher than its chips, for the finger. */
    val Row = 40.dp
    val AboveBar = 16.dp
}

/** Distance from the screen's lower edge to the row of chips. The row rides on the keyboard together with the bar. */
@Composable
internal fun chipRowBottom(): Dp =
    keyboardOrNavigationHeight() + Dimens.barBottomGap + Dimens.barHeight + ChipSize.AboveBar - (ChipSize.Row - ChipSize.Height) / 2

/** Room below a list that ends above the chips. */
@Composable
internal fun chipRowTop(): Dp = chipRowBottom() + ChipSize.Row

@Composable
fun FilterChips(tags: List<TagEntity>, active: ConversationFilter?, onToggle: (ConversationFilter) -> Unit, modifier: Modifier = Modifier) {
    ScrollingRow(modifier) {
        Chip(stringResource(R.string.conversations_filter_unread), active == ConversationFilter.Unread) { onToggle(ConversationFilter.Unread) }
        Chip(stringResource(R.string.conversations_filter_individual), active == ConversationFilter.Individual) { onToggle(ConversationFilter.Individual) }
        Chip(stringResource(R.string.conversations_filter_group), active == ConversationFilter.Group) { onToggle(ConversationFilter.Group) }
        tags.forEach { tag ->
            val filter = ConversationFilter.Tagged(tag.label)
            Chip(stringResource(R.string.conversations_tag_name, tag.label), active == filter) { onToggle(filter) }
        }
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    val colors = FractionsTheme.colors
    Box(
        Modifier.height(ChipSize.Row).selectable(selected, remember { MutableInteractionSource() }, indication = null, role = Role.Tab, onClick = onClick),
        Alignment.Center,
    ) {
        Box(
            Modifier.height(ChipSize.Height)
                .frosted(if (selected) Glass(colors.chipSelected, colors.chipSelected) else colors.chip, Shapes.pill)
                .padding(horizontal = ChipSize.Side),
            Alignment.Center,
        ) { Text(text, style = FractionsType.chip, color = colors.chipText, maxLines = 1) }
    }
}

/** What can be done with the selected conversations, in place of the filter chips. */
@Composable
fun SelectionPills(selected: List<ConversationItem>, actions: SelectionActions, modifier: Modifier = Modifier) {
    ScrollingRow(modifier) { selectionActions(selected, actions).forEach { MenuPill(it) } }
}

@Composable
private fun selectionActions(selected: List<ConversationItem>, actions: SelectionActions): List<PillAction> {
    val chats = selected.map { it.chat }
    val single = selected.singleOrNull()
    val muted = chats.all { it.muted }
    val pinned = chats.all { it.pinned }
    val archived = chats.all { it.archived }
    val tagsLabel = if (single != null) R.string.conversations_tags else R.string.conversations_add_tag
    val muteLabel = if (muted) R.string.conversations_unmute else R.string.conversations_mute
    val pinLabel = if (pinned) R.string.conversations_unpin else R.string.conversations_pin
    val archiveLabel = if (archived) R.string.conversations_unarchive else R.string.conversations_archive
    return listOfNotNull(
        PillAction(stringResource(R.string.conversations_mark_read), FractionsIcons.MarkRead) { actions.markRead(selected) }.takeIf { chats.any { !it.read } },
        single?.let { PillAction(stringResource(R.string.rename), FractionsIcons.Rename) { actions.rename(it) } },
        PillAction(stringResource(tagsLabel), FractionsIcons.Tag) { actions.chooseTags(selected) },
        PillAction(stringResource(muteLabel), if (muted) FractionsIcons.Unmute else FractionsIcons.Mute) { actions.setMuted(selected, !muted) },
        PillAction(stringResource(R.string.conversations_merge), FractionsIcons.Merge) { actions.merge(selected) }.takeIf { single == null },
        single?.takeIf { it.chat.isMerged }?.let { PillAction(stringResource(R.string.conversations_unmerge), FractionsIcons.Unmerge) { actions.unmerge(it) } },
        PillAction(stringResource(pinLabel), if (pinned) FractionsIcons.Unpin else FractionsIcons.Pin) { actions.setPinned(selected, !pinned) },
        PillAction(stringResource(archiveLabel), if (archived) FractionsIcons.Unarchive else FractionsIcons.Archive) { actions.setArchived(selected, !archived) },
        PillAction(stringResource(R.string.remove), FractionsIcons.Trash) { actions.remove(selected) },
    )
}

@Composable
private fun ScrollingRow(modifier: Modifier, content: @Composable () -> Unit) {
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).height(ChipSize.Row).padding(horizontal = Dimens.sideMargin),
        horizontalArrangement = Arrangement.spacedBy(Space.x8),
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}
