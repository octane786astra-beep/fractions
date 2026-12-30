package com.fractions.launcher.feature.conversations

import android.content.ClipData
import android.content.Context
import android.text.format.DateUtils
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fractions.launcher.R
import com.fractions.launcher.core.data.conversations.ChatThread
import com.fractions.launcher.core.theme.Dimens
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Motion
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.AppIcon
import com.fractions.launcher.core.ui.FractionsIconButton
import com.fractions.launcher.core.ui.PillAction
import com.fractions.launcher.core.ui.PillMenu
import com.fractions.launcher.core.ui.backdrop.frosted
import com.fractions.launcher.core.ui.icons.FractionsIcons
import com.fractions.launcher.core.ui.keyboardOrNavigationHeight
import com.fractions.launcher.core.ui.rememberHaptics
import com.fractions.launcher.core.ui.statusBarHeight
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.launch

private object ThreadSize {
    val HeaderShape = RoundedCornerShape(9.dp)
    val HeaderHeight = 60.dp
    val Avatar = 40.dp
    val BubbleMin = 60.dp
    /** Free space on the side of the other person. */
    val Opposite = 40.dp
    val RunGap = 10.dp
    /** How far the bubbles move aside to show the times. */
    val TimeWidth = 72.dp
    val Bubble = FractionsType.sized(15.sp)
    val DayLabel = FractionsType.sized(12.5.sp)
    const val REPLY_LINES = 5
}

@Immutable
data class ThreadActions(
    val close: () -> Unit = {},
    val openInApp: (ChatThread) -> Unit = {},
    val changeDraft: (String) -> Unit = {},
    val send: (ReplyTarget) -> Unit = {},
    val deleteMessage: (Long) -> Unit = {},
)

/** An open conversation. It has its own reply bar in the place of the search bar. */
@Composable
fun ThreadContent(state: ThreadState, draft: String, actions: ThreadActions, modifier: Modifier = Modifier) {
    val item = state.item ?: return
    Column(modifier.fillMaxSize().padding(top = statusBarHeight() + Space.x8)) {
        ThreadHeader(item, state, actions)
        Messages(state.entries, actions.deleteMessage, Modifier.weight(1f))
        ReplyArea(state, draft, actions)
    }
}

@Composable
private fun ThreadHeader(item: ConversationItem, state: ThreadState, actions: ThreadActions) {
    val colors = FractionsTheme.colors
    Row(
        Modifier.padding(horizontal = Dimens.sideMargin).fillMaxWidth().heightIn(min = ThreadSize.HeaderHeight)
            .frosted(colors.threadHeader, ThreadSize.HeaderShape).padding(horizontal = Space.x4, vertical = Space.x6),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FractionsIconButton(FractionsIcons.Back, stringResource(R.string.back), actions.close)
        Avatar(item.picture, item.chat.isGroup, ThreadSize.Avatar)
        Text(
            item.chat.title, Modifier.weight(1f).padding(horizontal = Space.x12).semantics { heading() },
            style = FractionsType.threadName, color = colors.title, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        item.apps.forEach { AppIcon(it.key, it.label, colors.icon, Dimens.iconSmall, Modifier.padding(start = Space.x4)) }
        val thread = state.newestThread
        val app = state.newestApp
        if (thread != null && app != null) {
            FractionsIconButton(FractionsIcons.OpenInApp, stringResource(R.string.conversations_open_in, app.label), { actions.openInApp(thread) })
        }
    }
}

@Composable
private fun Messages(entries: List<ThreadEntry>, onDelete: (Long) -> Unit, modifier: Modifier) {
    val list = rememberLazyListState()
    val newest = entries.lastOrNull() as? ThreadEntry.Bubble
    // Follow the conversation, but do not pull away somebody who is reading further up.
    LaunchedEffect(newest?.id) {
        if (newest != null && (newest.fromMe || list.firstVisibleItemIndex <= 2)) list.animateScrollToItem(0)
    }

    val scope = rememberCoroutineScope()
    val timeWidth = with(LocalDensity.current) { ThreadSize.TimeWidth.toPx() }
    val shift = remember { Animatable(0f) }
    var menu by remember { mutableStateOf<BubbleMenu?>(null) }

    LazyColumn(
        modifier.fillMaxWidth().draggable(
            orientation = Orientation.Horizontal,
            state = rememberDraggableState { delta -> scope.launch { shift.snapTo((shift.value - delta).coerceIn(0f, timeWidth)) } },
            onDragStopped = { shift.animateTo(0f, Motion.settle()) },
        ),
        state = list,
        reverseLayout = true,
        contentPadding = PaddingValues(horizontal = Dimens.sideMargin, vertical = Space.x12),
    ) {
        items(entries.asReversed(), key = { it.key }) { entry ->
            when (entry) {
                is ThreadEntry.Day -> DaySeparator(entry.date)
                is ThreadEntry.Bubble -> Box(Modifier.fillMaxWidth().padding(top = if (entry.startsRun) ThreadSize.RunGap else Space.x4)) {
                    MessageBubble(entry, { bounds -> menu = BubbleMenu(entry, bounds) }, Modifier.graphicsLayer { translationX = -shift.value })
                    Text(
                        clockTime(LocalContext.current, entry.time),
                        Modifier.align(Alignment.BottomEnd).padding(bottom = Space.x8).graphicsLayer {
                            translationX = timeWidth - shift.value
                            alpha = shift.value / timeWidth
                        },
                        style = FractionsType.caption, color = FractionsTheme.colors.description, maxLines = 1,
                    )
                }
            }
        }
    }
    menu?.let { open -> MessageMenu(open, onDelete, onDismiss = { menu = null }) }
}

private class BubbleMenu(val message: ThreadEntry.Bubble, val bounds: Rect)

private class Place(var coordinates: LayoutCoordinates? = null)

@Composable
private fun MessageBubble(message: ThreadEntry.Bubble, onMenu: (Rect) -> Unit, modifier: Modifier) {
    val colors = FractionsTheme.colors
    val haptics = rememberHaptics()
    val place = remember { Place() }
    val time = clockTime(LocalContext.current, message.time)
    Column(
        modifier.fillMaxWidth().padding(start = if (message.fromMe) ThreadSize.Opposite else Space.x1, end = if (message.fromMe) Space.x1 else ThreadSize.Opposite),
        horizontalAlignment = if (message.fromMe) Alignment.End else Alignment.Start,
    ) {
        if (message.sender != null) {
            Text(
                message.sender, Modifier.padding(start = Space.x10, bottom = Space.x4),
                style = FractionsType.bodyMedium, color = colors.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            message.text,
            Modifier
                .onGloballyPositioned { place.coordinates = it }
                .clip(Shapes.tile)
                .background(colors.bubble)
                .combinedClickable(
                    interactionSource = null,
                    indication = null,
                    onLongClickLabel = stringResource(R.string.conversations_message_actions),
                    onLongClick = {
                        haptics.longPress()
                        place.coordinates?.takeIf { it.isAttached }?.let { onMenu(it.boundsInRoot()) }
                    },
                    hapticFeedbackEnabled = false,
                    onClick = {},
                )
                .semantics { stateDescription = time }
                .widthIn(min = ThreadSize.BubbleMin)
                .padding(horizontal = Space.x10, vertical = Space.x8),
            style = ThreadSize.Bubble,
            color = colors.bubbleText,
        )
    }
}

@Composable
private fun MessageMenu(menu: BubbleMenu, onDelete: (Long) -> Unit, onDismiss: () -> Unit) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val text = menu.message.text
    PillMenu(
        anchor = menu.bounds,
        actions = listOf(
            PillAction(stringResource(R.string.conversations_copy), FractionsIcons.Copy) {
                scope.launch { clipboard.setClipEntry(ClipData.newPlainText("", text).toClipEntry()) }
            },
            PillAction(stringResource(R.string.delete), FractionsIcons.Trash) { onDelete(menu.message.id) },
        ),
        onDismiss = onDismiss,
    )
}

@Composable
private fun DaySeparator(date: LocalDate) {
    val today = LocalDate.now()
    val label = when (date) {
        today -> stringResource(R.string.conversations_today)
        today.minusDays(1) -> stringResource(R.string.conversations_yesterday)
        else -> longDate(LocalContext.current, date)
    }
    Box(Modifier.fillMaxWidth().padding(top = Space.x16, bottom = Space.x4), Alignment.Center) {
        Text(label, style = ThreadSize.DayLabel, color = FractionsTheme.colors.description)
    }
}

private fun longDate(context: Context, date: LocalDate): String {
    val millis = date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    return DateUtils.formatDateTime(context, millis, DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_SHOW_DATE)
}

/** The reply bar, or the way to the original app when its notification has gone. */
@Composable
private fun ReplyArea(state: ThreadState, draft: String, actions: ThreadActions) {
    var chosen by remember { mutableStateOf<String?>(null) }
    var pinned by remember { mutableStateOf<String?>(null) }
    val target = state.targets.firstOrNull { it.threadId == chosen }
        ?: state.targets.firstOrNull { it.threadId == pinned }
        ?: state.targets.firstOrNull()
    // The app stays the same while a reply is being written, also when a message arrives through another one.
    SideEffect { pinned = if (draft.isEmpty()) null else pinned ?: target?.threadId }
    val colors = FractionsTheme.colors
    val bar = Modifier
        .padding(start = Dimens.sideMargin, end = Dimens.sideMargin, top = Space.x4, bottom = keyboardOrNavigationHeight() + Dimens.barBottomGap)
        .fillMaxWidth().heightIn(min = Dimens.barHeight).frosted(colors.bar, Shapes.card)
    if (target != null) {
        val send = { to: ReplyTarget ->
            actions.send(to)
            chosen = null
            pinned = null
        }
        ReplyBar(state.targets, target, draft, actions.copy(send = send), onTarget = { chosen = it.threadId }, bar)
        return
    }
    val thread = state.newestThread ?: return
    val app = state.newestApp ?: return
    Row(
        bar.clip(Shapes.card).clickable(role = Role.Button) { actions.openInApp(thread) }.padding(horizontal = Dimens.barHintInset),
        Arrangement.spacedBy(Space.x12), Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.conversations_reply_in, app.label), Modifier.weight(1f),
            style = FractionsType.input, color = colors.barText, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Icon(FractionsIcons.OpenInApp, null, Modifier.size(Dimens.iconSmall), colors.barText)
    }
}

@Composable
private fun ReplyBar(targets: List<ReplyTarget>, target: ReplyTarget, draft: String, actions: ThreadActions, onTarget: (ReplyTarget) -> Unit, modifier: Modifier) {
    val colors = FractionsTheme.colors
    Row(modifier, verticalAlignment = Alignment.Bottom) {
        // A merged conversation can answer through several apps. The badge says which one, and a tap changes it.
        if (targets.size > 1) {
            val next = targets[(targets.indexOf(target) + 1) % targets.size]
            Box(
                Modifier.padding(start = Space.x4).size(Dimens.barHeight).clip(Shapes.pill)
                    .clickable(role = Role.Button, onClickLabel = stringResource(R.string.conversations_reply_with, next.app.label)) { onTarget(next) }
                    .semantics { stateDescription = target.app.label },
                Alignment.Center,
            ) { AppIcon(target.app.key, target.app.label, colors.barText, Dimens.iconSmall) }
        }
        val hint = stringResource(R.string.conversations_message_hint)
        BasicTextField(
            value = draft,
            onValueChange = actions.changeDraft,
            modifier = Modifier.weight(1f),
            maxLines = ThreadSize.REPLY_LINES,
            textStyle = FractionsType.input.copy(color = colors.barText),
            cursorBrush = SolidColor(colors.barText),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        ) { field ->
            Box(
                Modifier.heightIn(min = Dimens.barHeight).padding(start = if (targets.size > 1) Space.x4 else Dimens.barHintInset, top = Space.x12, bottom = Space.x12),
                Alignment.CenterStart,
            ) {
                if (draft.isEmpty()) Text(hint, style = FractionsType.input, color = colors.barHint, maxLines = 1)
                field()
            }
        }
        FractionsIconButton(
            FractionsIcons.Send, stringResource(R.string.conversations_send), { actions.send(target) },
            Modifier.size(Dimens.barHeight), tint = colors.barText, iconSize = Dimens.barIcon, enabled = draft.isNotBlank(),
        )
    }
}
