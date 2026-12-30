package com.fractions.launcher.core.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fractions.launcher.core.theme.Dimens
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Motion
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.backdrop.frosted
import kotlinx.coroutines.delay

const val DISABLED_ALPHA = 0.45f

/** A click without the ripple. */
@Composable
fun Modifier.plainClickable(enabled: Boolean = true, onClick: () -> Unit): Modifier =
    clickable(remember { MutableInteractionSource() }, indication = null, enabled = enabled, onClick = onClick)

/** The main button of sheets and setup screens. [filled] false gives the outlined second choice. */
@Composable
fun FractionsButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = true,
    enabled: Boolean = true,
    height: Dp = Dimens.buttonHeight,
    icon: ImageVector? = null,
) {
    val colors = FractionsTheme.colors
    val content = if (filled) colors.onButton else colors.button
    Row(
        modifier
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .heightIn(min = height)
            .clip(Shapes.pill)
            .then(if (filled) Modifier.background(colors.button) else Modifier.border(Dimens.hairline, colors.buttonOutline, Shapes.pill))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = Space.x20, vertical = Space.x8),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, Modifier.padding(end = Space.x8).size(Dimens.iconSmall), content)
        Text(text, style = FractionsType.button, color = content, textAlign = TextAlign.Center)
    }
}

/** An icon with a full-size touch area. */
@Composable
fun FractionsIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = FractionsTheme.colors.icon,
    iconSize: Dp = Dimens.iconSmall,
    enabled: Boolean = true,
) {
    Box(
        modifier.size(Space.x48).clip(CircleShape)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        Alignment.Center,
    ) { Icon(icon, null, Modifier.size(iconSize), tint) }
}

/** The drawing of the switch. The whole row around it should be the touch target. */
@Composable
fun FractionsSwitch(checked: Boolean, modifier: Modifier = Modifier, onChange: ((Boolean) -> Unit)? = null) {
    val colors = FractionsTheme.colors
    val centre by animateDpAsState(Dimens.switchWidth * (if (checked) 0.74f else 0.26f), Motion.expand(), label = "thumb")
    val width by animateDpAsState(if (checked) Dimens.switchBarWidth else Dimens.switchThumb, Motion.expand(), label = "width")
    val track by animateColorAsState(if (checked) colors.switchOn else colors.switchOff, Motion.expand(), label = "track")
    Box(
        modifier.size(Dimens.switchWidth, Dimens.switchHeight)
            .background(track, Shapes.pill)
            .then(if (onChange != null) Modifier.plainClickable { onChange(!checked) } else Modifier)
            .semantics {
                role = Role.Switch
                toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
            },
    ) {
        // On is a short bar, off is a ring.
        val mark = if (checked) Modifier.background(colors.switchThumb, Shapes.pill) else Modifier.border(Dimens.switchStroke, colors.switchThumb, CircleShape)
        Box(Modifier.align(Alignment.CenterStart).offset(x = centre - width / 2).size(width, Dimens.switchThumb).then(mark))
    }
}

/** Equal parts in one pill, one of them selected. */
@Composable
fun SegmentedControl(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    track: Color = FractionsTheme.colors.sheetField,
    height: Dp = Dimens.buttonHeight,
    /** Free space around the selected part. */
    inset: Dp = 0.dp,
) {
    val colors = FractionsTheme.colors
    Row(modifier.fillMaxWidth().height(height).clip(Shapes.pill).background(track).padding(inset)) {
        options.forEachIndexed { index, label ->
            val active = index == selected
            Box(
                Modifier.weight(1f).fillMaxHeight().clip(Shapes.pill)
                    .background(if (active) colors.button else Color.Transparent)
                    .clickable(role = Role.RadioButton) { onSelect(index) },
                Alignment.Center,
            ) {
                Text(label, style = FractionsType.bodyMedium, color = if (active) colors.onButton else colors.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** The text and the cursor of a field whose text belongs to somebody else, who may answer late. */
class TextInput(text: String) {
    var field by mutableStateOf(TextFieldValue(text, TextRange(text.length)))
        private set
    internal var report: (String) -> Unit = {}
    internal var maxLength = Int.MAX_VALUE

    /** Typed texts that the owner has not given back yet, oldest first. */
    private val sent = ArrayDeque<String>()

    fun onChange(typed: TextFieldValue) {
        // Refused at once. The owner would only do so after a pause.
        val new = if (typed.text.length <= maxLength) {
            typed
        } else {
            TextFieldValue(typed.text.take(maxLength), TextRange(typed.selection.end.coerceAtMost(maxLength)))
        }
        val changed = new.text != field.text
        field = new
        if (!changed) return
        sent += new.text
        report(new.text)
    }

    /** The owner has a new text. One that was typed here is no news: by now the user may be further. */
    fun onOwnerText(text: String) {
        val known = sent.lastIndexOf(text)
        if (known >= 0) repeat(known + 1) { sent.removeFirst() } else adopt(text)
    }

    /** The owner had time to answer. A text that still differs was refused, for example because it is too long. */
    fun onSettled(text: String) = adopt(text)

    private fun adopt(text: String) {
        sent.clear()
        if (text == field.text) return
        // Where only the start was removed, the cursor stays between the same letters.
        val removed = if (field.text.endsWith(text)) field.text.length - text.length else 0
        field = TextFieldValue(text, TextRange((field.selection.end - removed).coerceIn(0, text.length)))
    }
}

/**
 * For every text field in a sheet. [OverlayHost] draws sheets in another place than the one that declares them, so for a while the field can
 * see the text from before the last key. A plain text field then starts over, with the cursor in front.
 */
@Composable
fun rememberTextInput(value: String, onChange: (String) -> Unit, maxLength: Int = Int.MAX_VALUE): TextInput {
    val input = remember { TextInput(value) }
    val current by rememberUpdatedState(value)
    val report by rememberUpdatedState(onChange)
    input.report = { report(it) }
    input.maxLength = maxLength
    LaunchedEffect(value) { input.onOwnerText(value) }
    LaunchedEffect(input.field.text) {
        delay(SETTLED_MILLIS)
        input.onSettled(current)
    }
    return input
}

private const val SETTLED_MILLIS = 500L

/** Single-line or multi-line text entry in a rounded field. */
@Composable
fun FractionsTextField(
    value: String,
    onChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    maxLength: Int = Int.MAX_VALUE,
    textStyle: TextStyle = FractionsType.body,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailing: @Composable (RowScope.() -> Unit)? = null,
) {
    val colors = FractionsTheme.colors
    val input = rememberTextInput(value, onChange, maxLength)
    BasicTextField(
        value = input.field,
        onValueChange = input::onChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = singleLine,
        textStyle = textStyle.copy(color = colors.title),
        cursorBrush = SolidColor(colors.title),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
    ) { field ->
        Row(
            Modifier.heightIn(min = Dimens.fieldHeight).background(colors.sheetField, Shapes.card).padding(horizontal = Space.x20, vertical = Space.x12),
            verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
        ) {
            Box(Modifier.weight(1f)) {
                if (input.field.text.isEmpty()) Text(hint, style = textStyle, color = colors.title.copy(alpha = 0.5f), maxLines = if (singleLine) 1 else Int.MAX_VALUE)
                field()
            }
            trailing?.invoke(this)
        }
    }
}

/** Shown in place of a feature whose permission is missing. */
@Composable
fun PermissionCard(title: String, text: String, button: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val colors = FractionsTheme.colors
    Column(
        modifier.fillMaxWidth().frosted(colors.card, Shapes.card).padding(Space.x20),
        verticalArrangement = Arrangement.spacedBy(Space.x12),
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(Space.x28), colors.icon)
        Text(title, style = FractionsType.cardTitle, color = colors.title)
        Text(text, style = FractionsType.bodySmall, color = colors.description)
        FractionsButton(button, onClick, Modifier.padding(top = Space.x4))
    }
}

/** A quiet centred message for lists without content. */
@Composable
fun EmptyMessage(title: String, modifier: Modifier = Modifier, text: String? = null, icon: ImageVector? = null) {
    val colors = FractionsTheme.colors
    Column(modifier.fillMaxWidth().padding(Space.x24), Arrangement.spacedBy(Space.x8), Alignment.CenterHorizontally) {
        if (icon != null) Icon(icon, null, Modifier.size(Space.x32).clearAndSetSemantics {}, colors.secondary)
        Text(title, style = FractionsType.itemTitle, color = colors.title, textAlign = TextAlign.Center)
        if (text != null) Text(text, style = FractionsType.bodySmall, color = colors.description, textAlign = TextAlign.Center)
    }
}

/** Title, explanation and one or two buttons. For questions such as "Delete note?". */
@Composable
fun ColumnScope.ConfirmContent(title: String, text: String?, confirm: String, cancel: String, onConfirm: () -> Unit, onCancel: () -> Unit) {
    val colors = FractionsTheme.colors
    Text(title, style = FractionsType.sheetTitle, color = colors.title)
    if (text != null) Text(text, Modifier.padding(top = Space.x12), style = FractionsType.bodySmall, color = colors.description)
    Row(Modifier.padding(top = Space.x24).fillMaxWidth(), Arrangement.spacedBy(Space.x12)) {
        FractionsButton(cancel, onCancel, Modifier.weight(1f), filled = false)
        FractionsButton(confirm, onConfirm, Modifier.weight(1f))
    }
}
