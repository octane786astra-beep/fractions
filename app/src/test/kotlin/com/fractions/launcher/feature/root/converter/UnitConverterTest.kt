package com.fractions.launcher.feature.root.converter

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UnitConverterTest {

  private fun unit(type: UnitType, id: String): ConvUnit =
    UnitConverter.units(type).first { it.id == id }

  private fun assertConverts(type: UnitType, value: String, from: String, to: String, expected: String) {
    val result = UnitConverter.convert(BigDecimal(value), unit(type, from), unit(type, to))
    assertEquals("$value $from to $to", expected, UnitConverter.format(result))
  }

  @Test
  fun area() {
    assertConverts(UnitType.AREA, "1", "ac", "m2", "4046.8564224")
    assertConverts(UnitType.AREA, "1", "ft2", "in2", "144")
    assertConverts(UnitType.AREA, "1", "ac", "yd2", "4840")
    assertConverts(UnitType.AREA, "1", "km2", "ha", "100")
  }

  @Test
  fun length() {
    assertConverts(UnitType.LENGTH, "1", "ft", "m", "0.3048")
    assertConverts(UnitType.LENGTH, "1", "mi", "ft", "5280")
    assertConverts(UnitType.LENGTH, "1", "yd", "in", "36")
    assertConverts(UnitType.LENGTH, "1", "ly", "m", "9.46073047258E15")
    assertConverts(UnitType.LENGTH, "1", "pc", "au", "206264.806247")
  }

  @Test
  fun mass() {
    assertConverts(UnitType.MASS, "1", "lb", "kg", "0.45359237")
    assertConverts(UnitType.MASS, "1", "lb", "oz", "16")
    assertConverts(UnitType.MASS, "1", "st", "lb", "14")
    assertConverts(UnitType.MASS, "1", "t_us", "lb", "2000")
    assertConverts(UnitType.MASS, "1", "t_uk", "lb", "2240")
    assertConverts(UnitType.MASS, "1", "t", "kg", "1000")
  }

  @Test
  fun pressure() {
    assertConverts(UnitType.PRESSURE, "1", "atm", "pa", "101325")
    assertConverts(UnitType.PRESSURE, "1", "atm", "torr", "760")
    assertConverts(UnitType.PRESSURE, "1", "bar", "psi", "14.503773773")
    assertConverts(UnitType.PRESSURE, "1", "mmhg", "pa", "133.322387415")
  }

  @Test
  fun speed() {
    assertConverts(UnitType.SPEED, "1", "m_s", "km_h", "3.6")
    assertConverts(UnitType.SPEED, "1", "mph", "km_h", "1.609344")
    assertConverts(UnitType.SPEED, "1", "kt", "km_h", "1.852")
    assertConverts(UnitType.SPEED, "1", "ft_s", "m_s", "0.3048")
    assertConverts(UnitType.SPEED, "1", "mach", "m_s", "340.294")
    assertConverts(UnitType.SPEED, "1", "c", "m_s", "299792458")
  }

  @Test
  fun temperature() {
    assertConverts(UnitType.TEMPERATURE, "100", "c", "f", "212")
    assertConverts(UnitType.TEMPERATURE, "32", "f", "c", "0")
    assertConverts(UnitType.TEMPERATURE, "-40", "c", "f", "-40")
    assertConverts(UnitType.TEMPERATURE, "0", "c", "k", "273.15")
    assertConverts(UnitType.TEMPERATURE, "0", "k", "f", "-459.67")
  }

  @Test
  fun time() {
    assertConverts(UnitType.TIME, "1", "w", "h", "168")
    assertConverts(UnitType.TIME, "90", "min", "h", "1.5")
    assertConverts(UnitType.TIME, "1", "s", "ns", "1000000000")
  }

  @Test
  fun volume() {
    assertConverts(UnitType.VOLUME, "1", "l", "ml", "1000")
    assertConverts(UnitType.VOLUME, "1", "gal_us", "l", "3.785411784")
    assertConverts(UnitType.VOLUME, "1", "gal_uk", "l", "4.54609")
    assertConverts(UnitType.VOLUME, "1", "gal_us", "in3", "231")
    assertConverts(UnitType.VOLUME, "1", "gal_us", "fl_oz_us", "128")
    assertConverts(UnitType.VOLUME, "1", "gal_uk", "fl_oz_uk", "160")
    assertConverts(UnitType.VOLUME, "1", "cup_us", "tbsp_us", "16")
    assertConverts(UnitType.VOLUME, "1", "tbsp_us", "tsp_us", "3")
    assertConverts(UnitType.VOLUME, "1", "tbsp_uk", "tsp_uk", "3")
    assertConverts(UnitType.VOLUME, "1", "ft3", "in3", "1728")
  }

  @Test
  fun everyUnitConvertsThereAndBack() {
    for (type in UnitType.entries) {
      val units = UnitConverter.units(type)
      for (from in units) {
        for (to in units) {
          val there = UnitConverter.convert(BigDecimal("12.5"), from, to)
          val back = UnitConverter.convert(there, to, from)
          assertEquals("$type ${from.id} ${to.id}", "12.5", UnitConverter.format(back))
        }
      }
    }
  }

  @Test
  fun idsAreUniqueAndDefaultsExist() {
    for (type in UnitType.entries) {
      val ids = UnitConverter.units(type).map { it.id }
      assertEquals(type.name, ids.size, ids.toSet().size)
      val defaults = UnitConverter.defaults(type)
      assertTrue(type.name, defaults.first in ids && defaults.second in ids)
    }
  }

  @Test
  fun format() {
    assertEquals("0", UnitConverter.format(BigDecimal("0.000")))
    assertEquals("100", UnitConverter.format(BigDecimal("1E+2")))
    assertEquals("1.5", UnitConverter.format(BigDecimal("1.500")))
    assertEquals("0.333333333333", UnitConverter.format(BigDecimal("0.33333333333333333")))
    assertEquals("0.000001", UnitConverter.format(BigDecimal("0.000001")))
    assertEquals("1.5E-7", UnitConverter.format(BigDecimal("0.00000015")))
    assertEquals("-2.5E15", UnitConverter.format(BigDecimal("-2500000000000000")))
    assertEquals("999999999999", UnitConverter.format(BigDecimal("999999999999")))
    assertEquals("1E12", UnitConverter.format(BigDecimal("1000000000000")))
  }
}
