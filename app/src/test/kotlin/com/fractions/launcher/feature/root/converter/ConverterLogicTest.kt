package com.fractions.launcher.feature.root.converter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConverterLogicTest {

    @Test
    fun `typed text is reduced to a number`() {
        assertEquals("12.34", ConverterLogic.cleaned("12,3.4"))
        assertEquals("-5", ConverterLogic.cleaned("-5-"))
        assertEquals("100", ConverterLogic.cleaned(" 1 00 kg"))
    }

    @Test
    fun `thousands separators of a pasted number are removed`() {
        assertEquals("1234.56", ConverterLogic.cleaned("1,234.56"))
        assertEquals("1234.56", ConverterLogic.cleaned(" 1.234,56 "))
        assertEquals("1234567", ConverterLogic.cleaned("1,234,567"))
        assertEquals("-1234567", ConverterLogic.cleaned("-1.234.567"))
        assertEquals("1.234", ConverterLogic.cleaned("1,234"))
    }

    @Test
    fun `changing the sign keeps every digit`() {
        assertEquals("-10", ConverterLogic.negated("10"))
        assertEquals("10", ConverterLogic.negated("-10"))
        assertEquals("-", ConverterLogic.negated(""))
        assertEquals("-123456789012345", ConverterLogic.cleaned(ConverterLogic.negated("123456789012345")))
    }

    @Test
    fun `picking the unit of the other side swaps both`() {
        val start = ConverterChoice(UnitType.LENGTH)
        assertEquals(UnitChoice("ft", "m"), ConverterLogic.select(start, Side.FROM, "ft").pair)
        assertEquals(UnitChoice("ft", "m"), ConverterLogic.select(start, Side.TO, "m").pair)
        assertEquals(UnitChoice("m", "km"), ConverterLogic.select(start, Side.TO, "km").pair)
    }

    @Test
    fun `each type remembers its units`() {
        val length = ConverterLogic.select(ConverterChoice(UnitType.LENGTH), Side.FROM, "km")
        val back = length.copy(type = UnitType.MASS).copy(type = UnitType.LENGTH)
        assertEquals("km", back.pair.from)
    }

    @Test
    fun `an unfinished number has no result`() {
        assertNull(ConverterLogic.result(ConverterChoice(value = "-")))
        assertNull(ConverterLogic.result(ConverterChoice(value = "")))
        assertEquals("0.3048", ConverterLogic.result(ConverterChoice(value = "1", units = mapOf(UnitType.LENGTH to UnitChoice("ft", "m")))))
    }
}
