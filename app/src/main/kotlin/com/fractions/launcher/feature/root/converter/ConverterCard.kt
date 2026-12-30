package com.fractions.launcher.feature.root.converter

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.fractions.launcher.R
import com.fractions.launcher.core.theme.Dimens
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Motion
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.icons.FractionsIcons

private object ConverterSize {
    val type = 49.dp
    val row = 65.dp
    val unitWidth = 72.dp
    val unitHeight = 41.dp
    val list = 200.dp
    const val COLUMNS = 4
}

/** Which list is open. Only one is, and it opens in place. */
private enum class OpenList { TYPES, FROM, TO }

private val UnitType.title: Int
    get() = when (this) {
        UnitType.AREA -> R.string.root_unit_area
        UnitType.LENGTH -> R.string.root_unit_length
        UnitType.MASS -> R.string.root_unit_mass
        UnitType.PRESSURE -> R.string.root_unit_pressure
        UnitType.SPEED -> R.string.root_unit_speed
        UnitType.TEMPERATURE -> R.string.root_unit_temperature
        UnitType.TIME -> R.string.root_unit_time
        UnitType.VOLUME -> R.string.root_unit_volume
    }

class ConverterActions(
    val setType: (UnitType) -> Unit = {},
    val setValue: (String) -> Unit = {},
    val setUnit: (Side, String) -> Unit = { _, _ -> },
)

@Composable
fun ConverterContent(model: ConverterViewModel = hiltViewModel()) {
    val actions = remember(model) { ConverterActions(model::chooseType, model::enter, model::chooseUnit) }
    ConverterCard(model.choice, actions)
}

@Composable
fun ConverterCard(choice: ConverterChoice, actions: ConverterActions) {
    var open by remember { mutableStateOf<OpenList?>(null) }
    val toggle = { list: OpenList -> open = if (open == list) null else list }
    val units = UnitConverter.units(choice.type)
    val result = remember(choice) { ConverterLogic.result(choice) }
    val pair = choice.pair

    Column(Modifier.fillMaxWidth()) {
        TypeSelector(choice.type, open == OpenList.TYPES) { toggle(OpenList.TYPES) }
        if (open == OpenList.TYPES) {
            ChoiceGrid(UnitType.entries, 3, { stringResource(it.title) }, { it == choice.type }) {
                actions.setType(it)
                open = null
            }
        }
        ValueRow(symbol(units, pair.from), Side.FROM, open == OpenList.FROM, { toggle(OpenList.FROM) }) { style ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Space.x12), Alignment.CenterVertically) {
                // Many number keyboards have no minus key.
                if (choice.type == UnitType.TEMPERATURE) SignButton { actions.setValue(ConverterLogic.negated(choice.value)) }
                ValueField(choice.value, style, actions.setValue)
            }
        }
        if (open == OpenList.FROM) {
            UnitGrid(units, pair.from) {
                actions.setUnit(Side.FROM, it)
                open = null
            }
        }
        ValueRow(symbol(units, pair.to), Side.TO, open == OpenList.TO, { toggle(OpenList.TO) }, result) { style ->
            Text(result ?: stringResource(R.string.root_unit_no_result), Modifier.fillMaxWidth(), style = style, maxLines = 1, softWrap = false)
        }
        if (open == OpenList.TO) {
            UnitGrid(units, pair.to) {
                actions.setUnit(Side.TO, it)
                open = null
            }
        }
    }
}

private fun symbol(units: List<ConvUnit>, id: String): String = units.firstOrNull { it.id == id }?.symbol ?: id

@Composable
private fun TypeSelector(type: UnitType, open: Boolean, onClick: () -> Unit) {
    val colors = FractionsTheme.colors
    val turn by animateFloatAsState(if (open) 90f else 0f, Motion.arrow(), label = "chevron")
    Row(
        Modifier.padding(bottom = Space.x8).fillMaxWidth().height(ConverterSize.type).clip(Shapes.inner).background(colors.panel)
            .clickable(onClickLabel = stringResource(R.string.root_unit_change_type), role = Role.Button, onClick = onClick)
            .padding(horizontal = Space.x16),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(type.title), Modifier.weight(1f), style = FractionsType.labelStrong, color = colors.title)
        Icon(FractionsIcons.ChevronRight, null, Modifier.size(Dimens.iconTiny).graphicsLayer { rotationZ = turn }, colors.icon)
    }
}

/** A unit button and the value beside it. */
@Composable
private fun ValueRow(
    symbol: String,
    side: Side,
    open: Boolean,
    onUnit: () -> Unit,
    text: String? = null,
    value: @Composable (TextStyle) -> Unit,
) {
    val colors = FractionsTheme.colors
    val description = stringResource(if (side == Side.FROM) R.string.root_unit_from else R.string.root_unit_to, symbol)
    val turn by animateFloatAsState(if (open) 90f else 0f, Motion.arrow(), label = "chevron")
    Row(
        Modifier.padding(bottom = if (side == Side.FROM) Space.x4 else 0.dp).fillMaxWidth().height(ConverterSize.row)
            .clip(Shapes.inner).background(colors.panel).padding(horizontal = Space.x12),
        Arrangement.spacedBy(Space.x12),
        Alignment.CenterVertically,
    ) {
        Row(
            Modifier.size(ConverterSize.unitWidth, ConverterSize.unitHeight).clip(Shapes.tile)
                .background(if (side == Side.FROM) colors.panelActive else colors.panel)
                .clickable(role = Role.Button, onClick = onUnit)
                .semantics { contentDescription = description }
                .padding(horizontal = Space.x6),
            Arrangement.spacedBy(Space.x4, Alignment.CenterHorizontally),
            Alignment.CenterVertically,
        ) {
            Text(symbol, Modifier.weight(1f, fill = false), style = unitStyle(symbol), color = colors.title, maxLines = 1, softWrap = false)
            Icon(FractionsIcons.ChevronRight, null, Modifier.size(Space.x10).graphicsLayer { rotationZ = turn }, colors.secondary)
        }
        val style = if ((text?.length ?: 0) <= LONG_VALUE) FractionsType.pageTitle else FractionsType.cardTitle
        Box(Modifier.weight(1f)) { value(style.copy(color = colors.title, textAlign = TextAlign.End)) }
    }
}

/** Symbols such as "fl oz (US)" are too wide for the usual size. */
private fun unitStyle(symbol: String): TextStyle = if (symbol.length <= 5) FractionsType.labelStrong else FractionsType.captionStrong

@Composable
private fun SignButton(onClick: () -> Unit) {
    val colors = FractionsTheme.colors
    val description = stringResource(R.string.root_unit_sign)
    Box(
        Modifier.size(ConverterSize.unitHeight).clip(Shapes.tile).background(colors.panelActive)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        Alignment.Center,
    ) { Text(stringResource(R.string.root_unit_sign_symbol), style = FractionsType.labelStrong, color = colors.title) }
}

@Composable
private fun ValueField(value: String, style: TextStyle, onChange: (String) -> Unit) {
    val colors = FractionsTheme.colors
    val focus = LocalFocusManager.current
    val description = stringResource(R.string.root_unit_value)
    var typed by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    // The sign button changes the text from outside. The cursor then has to stay behind the same digit.
    val cursor = (typed.selection.end + value.length - typed.text.length).coerceIn(0, value.length)
    BasicTextField(
        value = if (typed.text == value) typed else typed.copy(text = value, selection = TextRange(cursor)),
        onValueChange = {
            typed = it
            if (it.text != value) onChange(it.text)
        },
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = description },
        singleLine = true,
        textStyle = if (value.length <= LONG_VALUE) style else FractionsType.cardTitle.copy(color = colors.title, textAlign = TextAlign.End),
        cursorBrush = SolidColor(colors.title),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
    )
}

@Composable
private fun UnitGrid(units: List<ConvUnit>, selected: String, onChoose: (String) -> Unit) =
    ChoiceGrid(units, ConverterSize.COLUMNS, { it.symbol }, { it.id == selected }) { onChoose(it.id) }

@Composable
private fun <T> ChoiceGrid(entries: List<T>, columns: Int, label: @Composable (T) -> String, isSelected: (T) -> Boolean, onChoose: (T) -> Unit) {
    val colors = FractionsTheme.colors
    LazyVerticalGrid(
        GridCells.Fixed(columns),
        Modifier.padding(bottom = Space.x8, top = Space.x4).fillMaxWidth().heightIn(max = ConverterSize.list).clip(Shapes.tile),
        verticalArrangement = Arrangement.spacedBy(Space.x4),
        horizontalArrangement = Arrangement.spacedBy(Space.x4),
    ) {
        items(entries) { entry ->
            val active = isSelected(entry)
            Box(
                Modifier.height(ConverterSize.unitHeight).clip(Shapes.tile).background(if (active) colors.panelActive else Color.Transparent)
                    .clickable(role = Role.RadioButton) { onChoose(entry) }
                    .semantics { selected = active },
                Alignment.Center,
            ) { Text(label(entry), style = FractionsType.bodySmall, color = colors.title, maxLines = 1) }
        }
    }
}

private const val LONG_VALUE = 11
