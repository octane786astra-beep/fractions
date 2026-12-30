package com.fractions.launcher.feature.conversations

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fractions.launcher.R
import com.fractions.launcher.core.theme.Dimens
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.EmptyMessage
import com.fractions.launcher.core.ui.FractionsIconButton
import com.fractions.launcher.core.ui.backdrop.frosted
import com.fractions.launcher.core.ui.icons.FractionsIcons
import com.fractions.launcher.core.ui.statusBarHeight

private object PageSize {
    /** The title sits this far above the middle of the header. */
    val TitleLift = 3.dp
    val HeaderTop = 5.dp
    val HeaderHeight = 52.5.dp
    val TitleStart = 32.dp
    val HeaderEnd = 17.dp
    val HeaderIcon = 22.dp
    val SetupTop = 5.5.dp
    val SetupHeight = 44.dp
    val SetupIconStart = 16.dp
    val SetupTextStart = 52.5.dp
    val SetupToList = 14.dp
    val CardGap = 10.dp
    /** The block behind pinned cards is wider than the cards. */
    val PinnedInset = 6.dp
    val PinnedShape = RoundedCornerShape(11.dp)
}

@Immutable
data class ConversationsActions(
    val open: (ConversationItem) -> Unit = {},
    val select: (ConversationItem) -> Unit = {},
    val openSetup: () -> Unit = {},
    val openArchive: () -> Unit = {},
)

/** The page to the right of Tiles. [state] is null while loading. */
@Composable
fun ConversationsContent(state: ConversationsState?, actions: ConversationsActions, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(top = statusBarHeight() + PageSize.HeaderTop, bottom = chipRowTop())) {
        if (state != null && state.query.isNotEmpty()) SearchHeader(state.query, state.shown.size) else PageHeader(actions.openArchive)
        if (state == null) return@Column
        val setup = state.query.isEmpty() && (!state.setupDone || !state.hasAccess)
        if (setup) SetupCard(actions.openSetup)
        if (state.shown.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) { NothingToShow(state) }
        } else {
            ConversationList(
                items = state.shown,
                selection = state.selection,
                actions = actions,
                top = if (setup) PageSize.SetupToList else PageSize.SetupTop,
                separatePinned = true,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PageHeader(onArchive: () -> Unit) {
    val colors = FractionsTheme.colors
    Row(
        Modifier.fillMaxWidth().height(PageSize.HeaderHeight).padding(start = PageSize.TitleStart, end = PageSize.HeaderEnd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.conversations_title), Modifier.weight(1f).offset(y = -PageSize.TitleLift).semantics { heading() },
            style = FractionsType.conversationsTitle, color = colors.title, maxLines = 1,
        )
        FractionsIconButton(FractionsIcons.Archive, stringResource(R.string.conversations_open_archive), onArchive, iconSize = PageSize.HeaderIcon)
    }
}

@Composable
private fun SearchHeader(query: String, count: Int) {
    val colors = FractionsTheme.colors
    Column(Modifier.fillMaxWidth().height(PageSize.HeaderHeight).padding(horizontal = PageSize.TitleStart), Arrangement.Center) {
        Text(query, Modifier.semantics { heading() }, style = FractionsType.conversationsTitle, color = colors.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(pluralStringResource(R.plurals.conversations_count, count, count), style = FractionsType.bodySmall, color = colors.description, maxLines = 1)
    }
}

@Composable
private fun SetupCard(onClick: () -> Unit) {
    val colors = FractionsTheme.colors
    Box(
        Modifier.padding(start = Dimens.sideMargin, end = Dimens.sideMargin, top = PageSize.SetupTop)
            .fillMaxWidth().height(PageSize.SetupHeight)
            .frosted(colors.bar, Shapes.medium).clip(Shapes.medium)
            .clickable(role = Role.Button, onClick = onClick),
        Alignment.CenterStart,
    ) {
        Icon(FractionsIcons.ChatSetup, null, Modifier.padding(start = PageSize.SetupIconStart).size(Dimens.iconSmall), colors.icon)
        Text(
            stringResource(R.string.conversations_setup_card), Modifier.padding(start = PageSize.SetupTextStart, end = Space.x12),
            style = FractionsType.settingsEntry, color = if (colors.usesWallpaper) colors.title else colors.barText, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The cards. With [separatePinned], pinned ones come first, on a block of their own. */
@Composable
internal fun ConversationList(
    items: List<ConversationItem>,
    selection: Set<String>,
    actions: ConversationsActions,
    separatePinned: Boolean,
    modifier: Modifier = Modifier,
    top: Dp = 0.dp,
    bottom: Dp = Space.x4,
) {
    val colors = FractionsTheme.colors
    val (pinned, others) = items.partition { separatePinned && it.chat.pinned }

    @Composable
    fun Card(item: ConversationItem, modifier: Modifier) = ConversationCard(
        item = item,
        selected = item.id in selection,
        // While something is selected, a tap adds to the selection.
        onClick = { if (selection.isEmpty()) actions.open(item) else actions.select(item) },
        onLongClick = { actions.select(item) },
        modifier = modifier,
    )

    val list = rememberLazyListState()
    StayAtTop(list, firstKey = if (pinned.isEmpty()) others.firstOrNull()?.id else PINNED_KEY)
    LazyColumn(
        modifier.fillMaxWidth(),
        state = list,
        contentPadding = PaddingValues(start = Dimens.sideMargin - PageSize.PinnedInset, end = Dimens.sideMargin - PageSize.PinnedInset, top = top, bottom = bottom),
        verticalArrangement = Arrangement.spacedBy(PageSize.CardGap),
    ) {
        if (pinned.isNotEmpty()) {
            item(key = PINNED_KEY) {
                Column(
                    Modifier.animateItem().frosted(colors.surface2, PageSize.PinnedShape).padding(PageSize.PinnedInset),
                    Arrangement.spacedBy(PageSize.PinnedInset),
                ) { pinned.forEach { Card(it, Modifier) } }
            }
        }
        items(others, key = { it.id }) { Card(it, Modifier.animateItem().padding(horizontal = PageSize.PinnedInset)) }
    }
}

private const val PINNED_KEY = "pinned"

private class FirstKey(var value: String?)

/** A list keeps its first visible card in place, so a chat that moves up to the top would land out of sight above it. */
@Composable
private fun StayAtTop(list: LazyListState, firstKey: String?) {
    val shown = remember { FirstKey(firstKey) }
    // After the composition but before the list is measured, so its position is still the old one.
    SideEffect {
        if (shown.value == firstKey) return@SideEffect
        shown.value = firstKey
        val atTop = list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset == 0
        if (atTop && !list.isScrollInProgress) list.requestScrollToItem(0)
    }
}

@Composable
private fun NothingToShow(state: ConversationsState) {
    val filter = state.filter
    when {
        state.query.isNotEmpty() -> EmptyMessage(stringResource(R.string.conversations_search_none), icon = FractionsIcons.Search)
        filter is ConversationFilter.Tagged -> EmptyMessage(
            stringResource(R.string.conversations_tag_name, filter.label), text = stringResource(R.string.conversations_empty_tag), icon = FractionsIcons.Tag,
        )
        filter == ConversationFilter.Unread -> EmptyMessage(stringResource(R.string.conversations_empty_unread), icon = FractionsIcons.Check)
        filter == ConversationFilter.Individual -> EmptyMessage(stringResource(R.string.conversations_empty_individual), icon = FractionsIcons.Person)
        filter == ConversationFilter.Group -> EmptyMessage(stringResource(R.string.conversations_empty_group), icon = FractionsIcons.Group)
        !state.hasAccess -> EmptyMessage(
            stringResource(R.string.conversations_no_access), text = stringResource(R.string.conversations_no_access_text), icon = FractionsIcons.Lock,
        )
        else -> EmptyMessage(stringResource(R.string.conversations_empty), text = stringResource(R.string.conversations_empty_text), icon = FractionsIcons.Chat)
    }
}
