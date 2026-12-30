package com.fractions.launcher.feature.root.converter

import kotlinx.serialization.Serializable

@Serializable
data class UnitChoice(val from: String, val to: String)

/** Everything the converter remembers. Each type keeps its own pair of units. */
@Serializable
data class ConverterChoice(
    val type: UnitType = UnitType.LENGTH,
    val value: String = "1",
    val units: Map<UnitType, UnitChoice> = emptyMap(),
) {
    val pair: UnitChoice get() = units[type] ?: UnitConverter.defaults(type).let { UnitChoice(it.first, it.second) }
}

enum class Side { FROM, TO }

object ConverterLogic {
    private const val MAX_LENGTH = 15
    private val COMMA_GROUPS = Regex("""-?\d{1,3}(,\d{3})+\.\d+""")
    private val POINT_GROUPS = Regex("""-?\d{1,3}(\.\d{3})+,\d+""")
    private val ONLY_GROUPS = Regex("""-?\d{1,3}([.,])\d{3}(\1\d{3})+""")

    /** Removes the thousands separators of a pasted number. "1,234" stays, because its comma can also be a decimal comma. */
    private fun ungrouped(text: String): String = when {
        COMMA_GROUPS.matches(text) -> text.replace(",", "")
        POINT_GROUPS.matches(text) -> text.replace(".", "")
        ONLY_GROUPS.matches(text) -> text.replace(",", "").replace(".", "")
        else -> text
    }

    /** Keeps what a number can consist of: digits, one point and a minus at the start. */
    fun cleaned(text: String): String {
        val result = StringBuilder()
        for (char in ungrouped(text.trim()).replace(',', '.')) {
            val fits = when (char) {
                in '0'..'9' -> true
                '.' -> '.' !in result
                '-' -> result.isEmpty()
                else -> false
            }
            if (fits) result.append(char)
        }
        // The minus does not count, so that changing the sign never cuts off a digit.
        return result.take(if (result.startsWith("-")) MAX_LENGTH + 1 else MAX_LENGTH).toString()
    }

    fun negated(value: String): String = if (value.startsWith('-')) value.drop(1) else "-$value"

    /** Picking the unit of the other side swaps the two. */
    fun select(choice: ConverterChoice, side: Side, id: String): ConverterChoice {
        val old = choice.pair
        val new = when (side) {
            Side.FROM -> UnitChoice(id, if (id == old.to) old.from else old.to)
            Side.TO -> UnitChoice(if (id == old.from) old.to else old.from, id)
        }
        return choice.copy(units = choice.units + (choice.type to new))
    }

    /** Null while the value is not a number. */
    fun result(choice: ConverterChoice): String? {
        val value = choice.value.toBigDecimalOrNull() ?: return null
        val pair = choice.pair
        val units = UnitConverter.units(choice.type)
        val from = units.firstOrNull { it.id == pair.from } ?: return null
        val to = units.firstOrNull { it.id == pair.to } ?: return null
        return UnitConverter.format(UnitConverter.convert(value, from, to))
    }
}
