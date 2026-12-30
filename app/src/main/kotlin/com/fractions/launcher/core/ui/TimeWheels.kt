package com.fractions.launcher.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

private object WheelSize {
    val Row = 44.dp
    val Width = 128.dp
    const val SHOWN_ROWS = 3
}

/** The minutes wheel starts again after its last value. This many rounds feel endless. */
private const val ROUNDS = 200
private const val FADED = 0.4f

class WheelLabels(val hours: String, val minutes: String, val hourUnit: String, val minuteUnit: String)

/**
 * Two wheels for a length of time. [minutes] is the starting value. Every value that passes the middle is reported at once, so that a
 * button pressed while a wheel still turns gets what is shown. Wait a moment before storing them.
 */
@Composable
fun TimeWheels(
    minutes: Int,
    onChange: (Int) -> Unit,
    labels: WheelLabels,
    maxHours: Int,
    minuteChoices: List<Int>,
    modifier: Modifier = Modifier,
) {
    // Kept here, because [minutes] may follow late. Two wheels that turn together would then undo each other.
    var hours by rememberSaveable { mutableIntStateOf(minutes / 60) }
    var rest by rememberSaveable { mutableIntStateOf(minutes % 60) }
    val hourChoices = remember(maxHours) { (0..maxHours).toList() }
    Row(modifier.fillMaxWidth(), Arrangement.spacedBy(Space.x12, Alignment.CenterHorizontally), Alignment.CenterVertically) {
        Wheel(hourChoices, hours, labels.hourUnit, labels.hours, wraps = false) {
            hours = it
            onChange(hours * 60 + rest)
        }
        Wheel(minuteChoices, rest, labels.minuteUnit, labels.minutes, wraps = true) {
            rest = it
            onChange(hours * 60 + rest)
        }
    }
}

@Composable
private fun Wheel(choices: List<Int>, selected: Int, unit: String, description: String, wraps: Boolean, onSelect: (Int) -> Unit) {
    val colors = FractionsTheme.colors
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val report by rememberUpdatedState(onSelect)
    val rounds = if (wraps) ROUNDS else 1
    val nearest = choices.indices.minBy { abs(choices[it] - selected) }
    val list = rememberLazyListState(choices.size * (rounds / 2) + nearest)
    val rowPx = with(LocalDensity.current) { WheelSize.Row.toPx() }
    val centre by remember(list, choices, rowPx) {
        derivedStateOf {
            val passed = if (list.firstVisibleItemScrollOffset > rowPx / 2) 1 else 0
            (list.firstVisibleItemIndex + passed).coerceAtMost(choices.size * rounds - 1)
        }
    }
    LaunchedEffect(list, choices) {
        snapshotFlow { choices[centre % choices.size] }.drop(1).collect { report(it) }
    }
    LaunchedEffect(list) { snapshotFlow { centre }.drop(1).collect { haptics.tick() } }

    val index = centre % choices.size
    Box(
        Modifier.size(WheelSize.Width, WheelSize.Row * WheelSize.SHOWN_ROWS).semantics {
            contentDescription = description
            stateDescription = "${choices[index]} $unit"
            progressBarRangeInfo = ProgressBarRangeInfo(index.toFloat(), 0f..choices.lastIndex.toFloat(), choices.size - 2)
            setProgress { target ->
                val step = target.roundToInt().coerceIn(0, choices.lastIndex) - index
                scope.launch { list.animateScrollToItem(centre + step) }
                true
            }
        },
        Alignment.Center,
    ) {
        Box(Modifier.fillMaxWidth().height(WheelSize.Row).background(colors.sheetField, Shapes.panel))
        LazyColumn(
            Modifier.fillMaxSize().clearAndSetSemantics {},
            state = list,
            contentPadding = PaddingValues(vertical = WheelSize.Row),
            flingBehavior = rememberSnapFlingBehavior(list),
        ) {
            items(choices.size * rounds) { item ->
                Box(Modifier.fillMaxWidth().height(WheelSize.Row), Alignment.Center) {
                    Text(
                        choices[item % choices.size].toString(),
                        style = FractionsType.letter,
                        color = if (item == centre) colors.title else colors.title.copy(alpha = FADED),
                    )
                }
            }
        }
        Text(
            unit, Modifier.align(Alignment.CenterEnd).padding(end = Space.x14).clearAndSetSemantics {},
            style = FractionsType.bodySmall, color = colors.description,
        )
    }
}
