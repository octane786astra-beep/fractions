package com.fractions.launcher.feature.conversations

import android.content.Context
import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.fractions.launcher.R
import com.fractions.launcher.core.data.conversations.Conversation
import com.fractions.launcher.core.data.db.TagEntity
import com.fractions.launcher.core.theme.Dimens
import com.fractions.launcher.core.theme.FractionsColors
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.theme.ThemeMode
import com.fractions.launcher.core.ui.AppIcon
import com.fractions.launcher.core.ui.backdrop.frosted
import com.fractions.launcher.core.ui.icons.FractionsIcons
import com.fractions.launcher.core.ui.rememberHaptics
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

private object CardSize {
    val MinHeight = 85.dp
    val Start = 15.dp
    val End = 19.dp
    val Avatar = 24.dp
    val NameToTime = 12.5.dp
    val Badge = 13.dp
    val Dot = 8.dp
    val Gap = 5.dp
    val TagStrip = 116.dp
    val TagMinimum = 52.dp
    val TagFade = 40.dp
    const val MAX_TAGS = 5
    const val PREVIEW_ALPHA = 0.7f
}

/** The yellow of dots, ticks and tags. On the white Sun page it is a dark grey. */
internal val FractionsColors.mark: Color get() = if (mode == ThemeMode.SUN) pill else accent
internal val FractionsColors.onMark: Color get() = if (mode == ThemeMode.SUN) onPill else onAccent

@Composable
fun ConversationCard(item: ConversationItem, selected: Boolean, onClick: () -> Unit, onLongClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = FractionsTheme.colors
    val haptics = rememberHaptics()
    val chat = item.chat
    Column(
        modifier
            .fillMaxWidth()
            .heightIn(min = CardSize.MinHeight)
            .frosted(colors.surface, Shapes.tile)
            .then(if (selected) Modifier.border(Dimens.hairline, colors.selection.copy(alpha = 0.5f), Shapes.tile) else Modifier)
            .clip(Shapes.tile)
            .combinedClickable(
                onLongClickLabel = stringResource(R.string.conversations_select),
                onLongClick = {
                    haptics.longPress()
                    onLongClick()
                },
                hapticFeedbackEnabled = false,
                onClick = onClick,
            )
            .semantics { this.selected = selected }
            .padding(start = CardSize.Start, end = CardSize.End, top = CardSize.Start, bottom = Space.x14),
        verticalArrangement = Arrangement.spacedBy(Space.x8),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (selected) SelectedMark() else Avatar(item.picture, chat.isGroup, CardSize.Avatar)
            Row(Modifier.weight(1f).padding(horizontal = Space.x8), verticalAlignment = Alignment.CenterVertically) {
                val hasTags = chat.tags.isNotEmpty()
                NameTimeTags(
                    hasTags,
                    name = { Text(chat.title, style = FractionsType.threadName, color = colors.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    time = { Text(cardTime(LocalContext.current, chat.lastTime), style = FractionsType.small, color = colors.description, maxLines = 1) },
                    tags = { if (hasTags) TagStrip(chat.tags, Modifier) },
                )
            }
            CardState(chat, item.apps)
        }
        previewOf(chat)?.let {
            Text(it, style = FractionsType.bodySmall, color = colors.body.copy(alpha = CardSize.PREVIEW_ALPHA), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The name matters most, so the tags give way first, down to [CardSize.TagMinimum]. */
@Composable
private fun NameTimeTags(hasTags: Boolean, name: @Composable () -> Unit, time: @Composable () -> Unit, tags: @Composable () -> Unit) {
    Layout(listOf(name, time, tags)) { (nameParts, timeParts, tagParts), constraints ->
        val free = Constraints(maxWidth = constraints.maxWidth)
        val nameGap = CardSize.NameToTime.roundToPx()
        val tagGap = if (hasTags) Space.x10.roundToPx() else 0
        val clock = timeParts.first().measure(free)
        val room = (constraints.maxWidth - clock.width - nameGap - tagGap).coerceAtLeast(0)
        val wanted = if (hasTags) minOf(tagParts.first().maxIntrinsicWidth(Constraints.Infinity), CardSize.TagMinimum.roundToPx()) else 0
        val title = nameParts.first().measure(Constraints(maxWidth = (room - wanted).coerceAtLeast(0)))
        val strip = tagParts.firstOrNull()?.measure(Constraints(maxWidth = (room - title.width).coerceAtLeast(0)))
        val height = maxOf(title.height, clock.height, strip?.height ?: 0)
        layout(title.width + nameGap + clock.width + tagGap + (strip?.width ?: 0), height) {
            val top = (height - title.height) / 2
            title.placeRelative(0, top)
            clock.placeRelative(title.width + nameGap, top + title[FirstBaseline] - clock[FirstBaseline])
            strip?.placeRelative(title.width + nameGap + clock.width + tagGap, (height - strip.height) / 2)
        }
    }
}

/** Muted, unread and the badges of the apps, at the end of the card. */
@Composable
private fun CardState(chat: Conversation, apps: List<ChatApp>) {
    val colors = FractionsTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(CardSize.Gap), verticalAlignment = Alignment.CenterVertically) {
        if (chat.muted) Icon(FractionsIcons.Mute, stringResource(R.string.conversations_muted), Modifier.size(CardSize.Badge), colors.icon)
        if (!chat.read) {
            val unread = stringResource(R.string.conversations_unread)
            Box(Modifier.size(CardSize.Dot).background(colors.mark, CircleShape).semantics { contentDescription = unread })
        }
        apps.forEach { app -> AppIcon(app.key, app.label, colors.icon, CardSize.Badge, Modifier.semantics { contentDescription = app.label }) }
    }
}

@Composable
private fun SelectedMark() {
    val colors = FractionsTheme.colors
    Box(Modifier.size(CardSize.Avatar).background(colors.mark, CircleShape), Alignment.Center) {
        Icon(FractionsIcons.Check, null, Modifier.size(Dimens.iconTiny), colors.onMark)
    }
}

/** The photo from the notification, over a plain figure that shows while there is none. */
@Composable
internal fun Avatar(picture: File?, isGroup: Boolean, size: Dp, modifier: Modifier = Modifier) {
    val colors = FractionsTheme.colors
    Box(modifier.size(size).clip(CircleShape).background(colors.avatar), Alignment.Center) {
        Icon(if (isGroup) FractionsIcons.Group else FractionsIcons.Person, null, Modifier.size(size * 0.55f), colors.onAvatar)
        if (picture != null) AsyncImage(picture, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

private val FractionsColors.onAvatar: Color get() = if (mode == ThemeMode.SUN) onPill else title

/** Small labels that fade out where the room ends. */
@Composable
private fun TagStrip(tags: List<TagEntity>, modifier: Modifier) {
    val colors = FractionsTheme.colors
    val scroll = rememberScrollState()
    Row(
        modifier
            .widthIn(max = CardSize.TagStrip)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                if (scroll.maxValue > 0) {
                    val brush = Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), startX = size.width - CardSize.TagFade.toPx(), endX = size.width)
                    drawRect(brush, blendMode = BlendMode.DstIn)
                }
            }
            .horizontalScroll(scroll, enabled = false),
        horizontalArrangement = Arrangement.spacedBy(Space.x6),
    ) {
        tags.take(CardSize.MAX_TAGS).forEach { tag ->
            Text(
                "${tag.emoji} ${tag.label}".trim(),
                Modifier.background(colors.mark, Shapes.pill).padding(horizontal = Space.x6, vertical = Space.x2),
                style = FractionsType.captionStrong, color = colors.onMark, maxLines = 1,
            )
        }
    }
}

@Composable
private fun previewOf(chat: Conversation): String? {
    val last = chat.lastMessage ?: return null
    val text = last.text.replace('\n', ' ')
    val sender = last.sender
    return when {
        last.fromMe -> stringResource(R.string.conversations_preview_named, stringResource(R.string.conversations_you), text)
        chat.isGroup && sender != null -> stringResource(R.string.conversations_preview_named, sender, text)
        else -> text
    }
}

internal fun clockTime(context: Context, millis: Long): String = DateFormat.getTimeFormat(context).format(Date(millis))

/** The time for today's messages, the date for older ones. */
private fun cardTime(context: Context, millis: Long): String {
    val today = LocalDate.now()
    val day = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
    if (day == today) return clockTime(context, millis)
    val year = if (day.year == today.year) DateUtils.FORMAT_NO_YEAR else DateUtils.FORMAT_SHOW_YEAR
    return DateUtils.formatDateTime(context, millis, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH or year)
}
