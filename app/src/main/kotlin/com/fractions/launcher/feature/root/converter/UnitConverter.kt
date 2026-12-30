package com.fractions.launcher.feature.root.converter

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

enum class UnitType { AREA, LENGTH, MASS, PRESSURE, SPEED, TEMPERATURE, TIME, VOLUME }

/**
 * One unit of a [UnitType]. A value in this unit equals `(value + offset) * factor` in the base unit
 * of its type. [id] is stable and safe to store; [symbol] is the text to show.
 */
data class ConvUnit(
  val id: String,
  val symbol: String,
  val factor: Double,
  val offset: Double = 0.0,
)

object UnitConverter {
  private const val SIGNIFICANT_DIGITS = 12
  private const val MIN_PLAIN_EXPONENT = -6L
  private const val MAX_PLAIN_EXPONENT = 11L

  private val calculation: MathContext = MathContext.DECIMAL128
  private val display = MathContext(SIGNIFICANT_DIGITS, RoundingMode.HALF_UP)

  // Base unit: square metre. The acre is the international one, 4840 square yards.
  private val area = listOf(
    ConvUnit("mm2", "mm²", 0.000001),
    ConvUnit("cm2", "cm²", 0.0001),
    ConvUnit("dm2", "dm²", 0.01),
    ConvUnit("m2", "m²", 1.0),
    ConvUnit("dam2", "dam²", 100.0),
    ConvUnit("hm2", "hm²", 10_000.0),
    ConvUnit("ha", "ha", 10_000.0),
    ConvUnit("km2", "km²", 1_000_000.0),
    ConvUnit("yd2", "yd²", 0.83612736),
    ConvUnit("ft2", "ft²", 0.09290304),
    ConvUnit("in2", "in²", 0.00064516),
    ConvUnit("ac", "ac", 4046.8564224),
  )

  // Base unit: metre.
  private val length = listOf(
    ConvUnit("nm", "nm", 0.000000001),
    ConvUnit("um", "μm", 0.000001),
    ConvUnit("mm", "mm", 0.001),
    ConvUnit("cm", "cm", 0.01),
    ConvUnit("dm", "dm", 0.1),
    ConvUnit("m", "m", 1.0),
    ConvUnit("dam", "dam", 10.0),
    ConvUnit("hm", "hm", 100.0),
    ConvUnit("km", "km", 1000.0),
    ConvUnit("yd", "yd", 0.9144),
    ConvUnit("ft", "ft", 0.3048),
    ConvUnit("in", "in", 0.0254),
    ConvUnit("mi", "mi", 1609.344),
    ConvUnit("nmi", "nmi", 1852.0),
    ConvUnit("au", "au", 149_597_870_700.0),
    ConvUnit("ly", "ly", 9_460_730_472_580_800.0),
    ConvUnit("pc", "pc", 3.085677581491367e16),
  )

  // Base unit: gram.
  private val mass = listOf(
    ConvUnit("ng", "ng", 0.000000001),
    ConvUnit("ug", "μg", 0.000001),
    ConvUnit("mg", "mg", 0.001),
    ConvUnit("cg", "cg", 0.01),
    ConvUnit("dg", "dg", 0.1),
    ConvUnit("g", "g", 1.0),
    ConvUnit("dag", "dag", 10.0),
    ConvUnit("hg", "hg", 100.0),
    ConvUnit("kg", "kg", 1000.0),
    ConvUnit("t", "T", 1_000_000.0),
    ConvUnit("oz", "oz", 28.349523125),
    ConvUnit("lb", "lb", 453.59237),
    ConvUnit("st", "st", 6350.29318),
    ConvUnit("t_us", "T (US)", 907_184.74),
    ConvUnit("t_uk", "T (UK)", 1_016_046.9088),
  )

  // Base unit: pascal. The torr is 1/760 atm, mmHg uses the conventional value.
  private val pressure = listOf(
    ConvUnit("pa", "Pa", 1.0),
    ConvUnit("kpa", "kPa", 1000.0),
    ConvUnit("mbar", "mbar", 100.0),
    ConvUnit("bar", "bar", 100_000.0),
    ConvUnit("mpa", "MPa", 1_000_000.0),
    ConvUnit("psi", "psi", 6894.757293168361),
    ConvUnit("atm", "atm", 101_325.0),
    ConvUnit("torr", "Torr", 133.32236842105263),
    ConvUnit("mmhg", "mmHg", 133.322387415),
  )

  // Base unit: metre per hour, because every factor is then an exact decimal.
  // Mach 1 is the speed of sound at sea level in the standard atmosphere, 340.294 m/s.
  private val speed = listOf(
    ConvUnit("m_s", "m/s", 3600.0),
    ConvUnit("m_h", "m/h", 1.0),
    ConvUnit("km_s", "km/s", 3_600_000.0),
    ConvUnit("km_h", "km/h", 1000.0),
    ConvUnit("ft_s", "f/s", 1097.28),
    ConvUnit("mph", "mph", 1609.344),
    ConvUnit("kt", "kt", 1852.0),
    ConvUnit("mach", "mach", 1_225_058.4),
    ConvUnit("c", "c", 1_079_252_848_800.0),
  )

  // Base unit: degree Rankine, because every factor is then an exact decimal.
  private val temperature = listOf(
    ConvUnit("c", "°C", 1.8, 273.15),
    ConvUnit("f", "°F", 1.0, 459.67),
    ConvUnit("k", "K", 1.8),
  )

  // Base unit: second.
  private val time = listOf(
    ConvUnit("ns", "ns", 0.000000001),
    ConvUnit("us", "μs", 0.000001),
    ConvUnit("ms", "ms", 0.001),
    ConvUnit("s", "sec", 1.0),
    ConvUnit("min", "min", 60.0),
    ConvUnit("h", "h", 3600.0),
    ConvUnit("d", "d", 86_400.0),
    ConvUnit("w", "w", 604_800.0),
  )

  // Base unit: millilitre. The UK spoons and cup are the imperial ones: a cup is 10 fl oz,
  // a tablespoon 5/8 fl oz and a teaspoon a third of a tablespoon.
  private val volume = listOf(
    ConvUnit("mm3", "mm³", 0.001),
    ConvUnit("cm3", "cm³", 1.0),
    ConvUnit("dm3", "dm³", 1000.0),
    ConvUnit("m3", "m³", 1_000_000.0),
    ConvUnit("km3", "km³", 1_000_000_000_000_000.0),
    ConvUnit("in3", "in³", 16.387064),
    ConvUnit("ft3", "ft³", 28_316.846592),
    ConvUnit("ml", "mL", 1.0),
    ConvUnit("cl", "cL", 10.0),
    ConvUnit("l", "L", 1000.0),
    ConvUnit("tsp", "tsp", 5.0),
    ConvUnit("tbsp", "tbsp", 15.0),
    ConvUnit("cup", "cup", 250.0),
    ConvUnit("tsp_us", "tsp (US)", 4.92892159375),
    ConvUnit("tbsp_us", "tbsp (US)", 14.78676478125),
    ConvUnit("cup_us", "cup (US)", 236.5882365),
    ConvUnit("fl_oz_us", "fl oz (US)", 29.5735295625),
    ConvUnit("pt_us", "pt (US)", 473.176473),
    ConvUnit("qt_us", "qt (US)", 946.352946),
    ConvUnit("gal_us", "gal (US)", 3785.411784),
    ConvUnit("tsp_uk", "tsp (UK)", 5.919388020833333),
    ConvUnit("tbsp_uk", "tbsp (UK)", 17.7581640625),
    ConvUnit("cup_uk", "cup (UK)", 284.130625),
    ConvUnit("fl_oz_uk", "fl oz (UK)", 28.4130625),
    ConvUnit("pt_uk", "pt (UK)", 568.26125),
    ConvUnit("qt_uk", "qt (UK)", 1136.5225),
    ConvUnit("gal_uk", "gal (UK)", 4546.09),
  )

  /** The units of [type] in display order. */
  fun units(type: UnitType): List<ConvUnit> = when (type) {
    UnitType.AREA -> area
    UnitType.LENGTH -> length
    UnitType.MASS -> mass
    UnitType.PRESSURE -> pressure
    UnitType.SPEED -> speed
    UnitType.TEMPERATURE -> temperature
    UnitType.TIME -> time
    UnitType.VOLUME -> volume
  }

  /** Converts between two units of the same type. The result is not rounded for display: see [format]. */
  fun convert(value: BigDecimal, from: ConvUnit, to: ConvUnit): BigDecimal {
    if (from == to) return value
    val inBase = value
      .add(BigDecimal.valueOf(from.offset), calculation)
      .multiply(BigDecimal.valueOf(from.factor), calculation)
    return inBase
      .divide(BigDecimal.valueOf(to.factor), calculation)
      .subtract(BigDecimal.valueOf(to.offset), calculation)
      .stripTrailingZeros()
  }

  /**
   * Text for a value: at most 12 significant digits, no trailing zeros, "." as the decimal separator
   * and an ASCII minus. Very large and very small values use the form 1.5E15.
   */
  fun format(value: BigDecimal): String {
    val rounded = value.round(display).stripTrailingZeros()
    if (rounded.signum() == 0) return "0"
    val exponent = rounded.precision().toLong() - rounded.scale().toLong() - 1L
    if (exponent in MIN_PLAIN_EXPONENT..MAX_PLAIN_EXPONENT) return rounded.toPlainString()
    val digits = rounded.unscaledValue().abs().toString()
    val sign = if (rounded.signum() < 0) "-" else ""
    val fraction = if (digits.length > 1) "." + digits.substring(1) else ""
    return sign + digits.substring(0, 1) + fraction + "E" + exponent
  }

  /** The ids a new converter starts with: from, then to. */
  fun defaults(type: UnitType): Pair<String, String> = when (type) {
    UnitType.AREA -> Pair("m2", "ft2")
    UnitType.LENGTH -> Pair("m", "ft")
    UnitType.MASS -> Pair("kg", "lb")
    UnitType.PRESSURE -> Pair("bar", "psi")
    UnitType.SPEED -> Pair("km_h", "mph")
    UnitType.TEMPERATURE -> Pair("c", "f")
    UnitType.TIME -> Pair("h", "min")
    UnitType.VOLUME -> Pair("l", "gal_us")
  }
}
