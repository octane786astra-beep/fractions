package com.fractions.launcher.feature.root.calculator

import com.fractions.launcher.feature.root.converter.UnitConverter
import java.math.BigDecimal
import java.math.MathContext
import kotlinx.serialization.Serializable

enum class CalcKey {
  D0, D1, D2, D3, D4, D5, D6, D7, D8, D9,
  DOT, ANS,
  ADD, SUBTRACT, MULTIPLY, DIVIDE, PERCENT,
  BACKSPACE, EQUALS, CLEAR,
}

/**
 * What the calculator shows and remembers.
 *
 * [expression] and [result] are ready to show. [lastAnswer] is the unrounded value behind "Ans", as
 * text BigDecimal can read. [finished] is true after "=". [error] is true when "=" could not give a
 * number, for example after a division by zero; [result] is then empty and the expression can be edited.
 */
@Serializable
data class CalcState(
  val expression: String = "",
  val result: String = "",
  val lastAnswer: String = "0",
  val finished: Boolean = false,
  val error: Boolean = false,
)

object CalculatorEngine {
  private const val PLUS = '+'
  private const val MINUS = '\u2212'
  private const val TIMES = '\u00D7'
  private const val DIVIDED = '\u00F7'
  private const val PERCENT = '%'
  private const val DOT = '.'
  private const val ANSWER = "Ans"

  private const val MAX_NUMBER_DIGITS = 15
  private const val MAX_EXPRESSION_LENGTH = 200
  private const val MAX_SCALE = 1_000_000

  private val calculation: MathContext = MathContext.DECIMAL128

  fun press(state: CalcState, key: CalcKey): CalcState = when (key) {
    CalcKey.CLEAR -> cleared(state)
    CalcKey.EQUALS -> finish(state)
    CalcKey.BACKSPACE -> backspace(state)
    CalcKey.D0 -> digit(state, '0')
    CalcKey.D1 -> digit(state, '1')
    CalcKey.D2 -> digit(state, '2')
    CalcKey.D3 -> digit(state, '3')
    CalcKey.D4 -> digit(state, '4')
    CalcKey.D5 -> digit(state, '5')
    CalcKey.D6 -> digit(state, '6')
    CalcKey.D7 -> digit(state, '7')
    CalcKey.D8 -> digit(state, '8')
    CalcKey.D9 -> digit(state, '9')
    CalcKey.DOT -> dot(state)
    CalcKey.ANS -> answer(state)
    CalcKey.ADD -> appendOperator(state, PLUS)
    CalcKey.SUBTRACT -> appendOperator(state, MINUS)
    CalcKey.MULTIPLY -> appendOperator(state, TIMES)
    CalcKey.DIVIDE -> appendOperator(state, DIVIDED)
    CalcKey.PERCENT -> percent(state)
  }

  /**
   * The unrounded value of [expression], or null when it is incomplete, malformed or divides by zero.
   * Accepts the keypad signs and also `-`, `*` and `/`. "Ans" has no value here, so it gives null.
   */
  fun evaluate(expression: String): BigDecimal? = compute(expression, null)

  private fun cleared(state: CalcState): CalcState = CalcState(lastAnswer = state.lastAnswer)

  private fun finish(state: CalcState): CalcState {
    if (state.finished) return state
    val complete = withoutOpenEnd(state.expression)
    if (complete.isEmpty()) return state
    val value = compute(complete, answerValue(state))
    if (value == null) {
      return state.copy(expression = complete, result = "", error = true)
    }
    return CalcState(
      expression = complete,
      result = display(value),
      lastAnswer = stored(value),
      finished = true,
    )
  }

  private fun backspace(state: CalcState): CalcState {
    // "Ans" already has its new value, so a finished calculation cannot be edited, only cleared.
    if (state.finished) return cleared(state)
    val dropped = if (state.expression.endsWith(ANSWER)) ANSWER.length else 1
    return typed(state, state.expression.dropLast(dropped))
  }

  private fun digit(state: CalcState, digit: Char): CalcState {
    val expression = freshOrCurrent(state)
    val number = lastNumber(expression)
    val next = when {
      number == "0" -> expression.dropLast(1) + digit
      number.count { isDigit(it) } >= MAX_NUMBER_DIGITS -> expression
      number.isEmpty() -> beforeOperand(expression) + digit
      else -> expression + digit
    }
    return typed(state, next)
  }

  private fun dot(state: CalcState): CalcState {
    val expression = freshOrCurrent(state)
    val number = lastNumber(expression)
    val next = when {
      number.isEmpty() -> beforeOperand(expression) + "0" + DOT
      number.indexOf(DOT) >= 0 -> expression
      else -> expression + DOT
    }
    return typed(state, next)
  }

  private fun answer(state: CalcState): CalcState {
    val expression = withoutDot(freshOrCurrent(state))
    return typed(state, beforeOperand(expression) + ANSWER)
  }

  private fun appendOperator(state: CalcState, sign: Char): CalcState {
    val expression = withoutDot(continued(state))
    val last = expression.lastOrNull()
    val next = when {
      last == null -> if (sign == MINUS) MINUS.toString() else expression
      !isOperator(last) -> expression + sign
      sign == MINUS && last == MINUS -> expression
      // A minus after "×" or "÷" belongs to the number that follows.
      sign == MINUS && (last == TIMES || last == DIVIDED) -> expression + sign
      else -> {
        val operand = expression.dropLastWhile { isOperator(it) }
        if (operand.isEmpty()) expression else operand + sign
      }
    }
    return typed(state, next)
  }

  private fun percent(state: CalcState): CalcState {
    val expression = withoutDot(continued(state))
    val last = expression.lastOrNull()
    val allowed = last != null && !isOperator(last) && last != PERCENT
    return typed(state, if (allowed) expression + PERCENT else expression)
  }

  /** A state being edited: [expression] with its live result. */
  private fun typed(state: CalcState, expression: String): CalcState {
    if (expression.length > MAX_EXPRESSION_LENGTH) return state
    val value = compute(withoutOpenEnd(expression), answerValue(state))
    return CalcState(
      expression = expression,
      result = if (value == null) "" else display(value),
      lastAnswer = state.lastAnswer,
    )
  }

  private fun freshOrCurrent(state: CalcState): String = if (state.finished) "" else state.expression

  private fun continued(state: CalcState): String = if (state.finished) ANSWER else state.expression

  /** Adds the "×" that is implied when an operand follows a number, a percentage or "Ans". */
  private fun beforeOperand(expression: String): String {
    val last = expression.lastOrNull() ?: return expression
    return if (isOperator(last)) expression else expression + TIMES
  }

  private fun lastNumber(expression: String): String =
    expression.takeLastWhile { isDigit(it) || it == DOT }

  private fun withoutDot(expression: String): String = expression.removeSuffix(DOT.toString())

  private fun withoutOpenEnd(expression: String): String =
    withoutDot(expression.dropLastWhile { isOperator(it) })

  private fun isDigit(char: Char): Boolean = char in '0'..'9'

  private fun isOperator(char: Char): Boolean =
    char == PLUS || char == MINUS || char == TIMES || char == DIVIDED

  private fun answerValue(state: CalcState): BigDecimal =
    state.lastAnswer.toBigDecimalOrNull() ?: BigDecimal.ZERO

  /** Text for [CalcState.lastAnswer]. Extreme values keep an exponent, so the text stays short. */
  private fun stored(value: BigDecimal): String =
    if (value.scale() in -40..80) value.toPlainString() else value.toString()

  private fun display(value: BigDecimal): String {
    val text = UnitConverter.format(value)
    return if (text.startsWith("-")) MINUS.toString() + text.substring(1) else text
  }

  private fun compute(expression: String, answer: BigDecimal?): BigDecimal? {
    val normalized = expression
      .filterNot { it.isWhitespace() }
      .replace('-', MINUS)
      .replace('*', TIMES)
      .replace('/', DIVIDED)
    if (normalized.isEmpty()) return null
    return try {
      val value = Parser(normalized, answer).parse()?.stripTrailingZeros()
      if (value != null && value.scale() in -MAX_SCALE..MAX_SCALE) value else null
    } catch (e: ArithmeticException) {
      // The exponent grew past what BigDecimal can hold.
      null
    }
  }

  private class Operand(val value: BigDecimal, val isPercentage: Boolean)

  /** Reads sums of products. Every function returns null when the text is not valid at that point. */
  private class Parser(private val text: String, private val answer: BigDecimal?) {
    private var position = 0

    fun parse(): BigDecimal? {
      val first = product() ?: return null
      var total = first.value
      while (position < text.length) {
        val sign = text[position]
        if (sign != PLUS && sign != MINUS) return null
        position++
        val next = product() ?: return null
        val amount = if (next.isPercentage) total.multiply(next.value, calculation) else next.value
        total = if (sign == PLUS) total.add(amount, calculation) else total.subtract(amount, calculation)
      }
      return total
    }

    private fun product(): Operand? {
      val first = factor() ?: return null
      var value = first.value
      var isPercentage = first.isPercentage
      while (position < text.length && (text[position] == TIMES || text[position] == DIVIDED)) {
        val sign = text[position]
        position++
        val next = factor() ?: return null
        isPercentage = false
        if (sign == TIMES) {
          value = value.multiply(next.value, calculation)
        } else {
          if (next.value.signum() == 0) return null
          value = value.divide(next.value, calculation)
        }
      }
      return Operand(value, isPercentage)
    }

    private fun factor(): Operand? {
      var negative = false
      while (position < text.length && text[position] == MINUS) {
        negative = !negative
        position++
      }
      var value = operand() ?: return null
      var isPercentage = false
      while (position < text.length && text[position] == PERCENT) {
        value = value.movePointLeft(2)
        isPercentage = true
        position++
      }
      return Operand(if (negative) value.negate() else value, isPercentage)
    }

    private fun operand(): BigDecimal? {
      if (text.startsWith(ANSWER, position)) {
        position += ANSWER.length
        return answer
      }
      val start = position
      while (position < text.length && (isDigit(text[position]) || text[position] == DOT)) {
        position++
      }
      return text.substring(start, position).toBigDecimalOrNull()
    }
  }
}
