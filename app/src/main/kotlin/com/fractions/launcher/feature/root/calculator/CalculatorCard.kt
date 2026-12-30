package com.fractions.launcher.feature.root.calculator

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fractions.launcher.R
import com.fractions.launcher.core.theme.Dimens
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Motion
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.icons.FractionsIcons
import com.fractions.launcher.feature.root.RootMemory
import com.fractions.launcher.feature.root.ownLongPress
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

private object CalculatorSize {
    val display = 62.dp
    val key = 40.dp
    val gap = 16.dp
    val rowPadding = 12.dp
    const val COLUMNS = 5
    const val ROWS = 4
}

/** One key of the pad. A key without an icon shows its [label]; with one, the label is only read aloud. */
private class PadKey(val key: CalcKey, val label: Int, val column: Int, val row: Int, val icon: ImageVector? = null, val rows: Int = 1)

private val Pad = listOf(
    PadKey(CalcKey.D7, R.string.root_calc_7, 0, 0),
    PadKey(CalcKey.D8, R.string.root_calc_8, 1, 0),
    PadKey(CalcKey.D9, R.string.root_calc_9, 2, 0),
    PadKey(CalcKey.DIVIDE, R.string.root_calc_divide, 3, 0, FractionsIcons.Divide),
    PadKey(CalcKey.BACKSPACE, R.string.root_calc_backspace, 4, 0, FractionsIcons.Backspace),
    PadKey(CalcKey.D4, R.string.root_calc_4, 0, 1),
    PadKey(CalcKey.D5, R.string.root_calc_5, 1, 1),
    PadKey(CalcKey.D6, R.string.root_calc_6, 2, 1),
    PadKey(CalcKey.MULTIPLY, R.string.root_calc_multiply, 3, 1, FractionsIcons.Multiply),
    PadKey(CalcKey.PERCENT, R.string.root_calc_percent, 4, 1, FractionsIcons.Percent),
    PadKey(CalcKey.D1, R.string.root_calc_1, 0, 2),
    PadKey(CalcKey.D2, R.string.root_calc_2, 1, 2),
    PadKey(CalcKey.D3, R.string.root_calc_3, 2, 2),
    PadKey(CalcKey.SUBTRACT, R.string.root_calc_subtract, 3, 2, FractionsIcons.Subtract),
    PadKey(CalcKey.EQUALS, R.string.root_calc_equals, 4, 2, FractionsIcons.Equals, rows = 2),
    PadKey(CalcKey.D0, R.string.root_calc_0, 0, 3),
    PadKey(CalcKey.DOT, R.string.root_calc_dot, 1, 3),
    PadKey(CalcKey.ANS, R.string.root_calc_ans, 2, 3),
    PadKey(CalcKey.ADD, R.string.root_calc_add, 3, 3, FractionsIcons.Add),
)

@HiltViewModel
class CalculatorViewModel @Inject constructor(private val memory: RootMemory) : ViewModel() {
    var state by mutableStateOf(CalcState())
        private set
    private var touched = false

    init {
        viewModelScope.launch {
            val last = memory.load(KEY, CalcState.serializer())
            if (last != null && !touched) state = last
        }
    }

    fun press(key: CalcKey) {
        touched = true
        state = CalculatorEngine.press(state, key)
        memory.save(KEY, CalcState.serializer(), state)
    }

    private companion object {
        const val KEY = "calculator"
    }
}

@Composable
fun CalculatorContent(model: CalculatorViewModel = hiltViewModel()) = CalculatorCard(model.state, model::press)

@Composable
fun CalculatorCard(state: CalcState, onPress: (CalcKey) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = Space.x4)) {
        Display(state)
        KeyPad(onPress)
    }
}

@Composable
private fun Display(state: CalcState) {
    val colors = FractionsTheme.colors
    val scroll = rememberScrollState()
    // The end of a long expression stays visible while typing.
    LaunchedEffect(scroll) { snapshotFlow { scroll.maxValue }.collect { if (it != Int.MAX_VALUE) scroll.scrollTo(it) } }
    val result = if (state.error) stringResource(R.string.root_calc_error) else state.result.ifEmpty { if (state.expression.isEmpty()) "0" else "" }
    Row(
        Modifier.fillMaxWidth().height(CalculatorSize.display).clip(Shapes.inner).background(colors.panelActive).padding(horizontal = Space.x16),
        Arrangement.spacedBy(Space.x12),
        Alignment.CenterVertically,
    ) {
        Text(
            state.expression, Modifier.weight(1f).horizontalScroll(scroll),
            style = FractionsType.itemTitle, color = colors.secondary, maxLines = 1, softWrap = false,
        )
        AnimatedContent(
            targetState = result,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            transitionSpec = { fadeIn(Motion.quickSelect()) togetherWith fadeOut(Motion.quickSelect()) },
            contentAlignment = Alignment.CenterEnd,
            label = "result",
        ) { text ->
            Text(text, style = resultStyle(text), color = colors.title, maxLines = 1, softWrap = false)
        }
    }
}

/** Long results get smaller letters, so that no digit is cut off. */
private fun resultStyle(result: String): TextStyle = when {
    result.length <= 8 -> FractionsType.display
    result.length <= 12 -> FractionsType.cardTitle
    else -> FractionsType.itemTitle
}

/** Five equal columns. Only "=" is two rows high, which is why this is not a set of rows. */
@Composable
private fun KeyPad(onPress: (CalcKey) -> Unit) {
    Layout(
        content = { Pad.forEach { pad -> Key(pad, onPress) } },
        modifier = Modifier.fillMaxWidth().padding(top = Space.x8).padding(horizontal = CalculatorSize.rowPadding),
    ) { keys, constraints ->
        val gap = CalculatorSize.gap.roundToPx()
        val width = (constraints.maxWidth - gap * (CalculatorSize.COLUMNS - 1)) / CalculatorSize.COLUMNS
        val height = CalculatorSize.key.roundToPx()
        val padding = CalculatorSize.rowPadding.roundToPx()
        val pitch = height + 2 * padding
        val placeables = keys.mapIndexed { index, key -> key.measure(Constraints.fixed(width, height + (Pad[index].rows - 1) * pitch)) }
        layout(constraints.maxWidth, pitch * CalculatorSize.ROWS) {
            placeables.forEachIndexed { index, placeable ->
                val pad = Pad[index]
                placeable.place(pad.column * (width + gap), pad.row * pitch + padding)
            }
        }
    }
}

@Composable
private fun Key(pad: PadKey, onPress: (CalcKey) -> Unit) {
    val colors = FractionsTheme.colors
    val label = stringResource(pad.label)
    val equals = pad.key == CalcKey.EQUALS
    Box(
        Modifier.clip(if (equals) Shapes.inner else Shapes.tile)
            .then(if (equals) Modifier.background(colors.panelActive) else Modifier)
            .then(
                if (pad.key == CalcKey.BACKSPACE) {
                    // Without its own long press the card would open its menu, where "Delete" removes the whole card.
                    Modifier.ownLongPress().combinedClickable(
                        role = Role.Button, onLongClickLabel = stringResource(R.string.root_calc_clear),
                        onLongClick = { onPress(CalcKey.CLEAR) }, onClick = { onPress(CalcKey.BACKSPACE) },
                    )
                } else {
                    Modifier.clickable(role = Role.Button) { onPress(pad.key) }
                },
            )
            .semantics { if (pad.icon != null) contentDescription = label },
        Alignment.Center,
    ) {
        if (pad.icon != null) {
            Icon(pad.icon, null, Modifier.size(Dimens.iconSmall), colors.title)
        } else {
            Text(label, style = FractionsType.labelStrong, color = colors.title)
        }
    }
}
