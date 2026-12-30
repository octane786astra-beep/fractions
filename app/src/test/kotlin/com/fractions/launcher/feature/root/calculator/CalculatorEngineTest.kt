package com.fractions.launcher.feature.root.calculator

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorEngineTest {
  private val keys: Map<Char, CalcKey> = mapOf(
    '0' to CalcKey.D0,
    '1' to CalcKey.D1,
    '2' to CalcKey.D2,
    '3' to CalcKey.D3,
    '4' to CalcKey.D4,
    '5' to CalcKey.D5,
    '6' to CalcKey.D6,
    '7' to CalcKey.D7,
    '8' to CalcKey.D8,
    '9' to CalcKey.D9,
    '.' to CalcKey.DOT,
    'A' to CalcKey.ANS,
    '+' to CalcKey.ADD,
    '-' to CalcKey.SUBTRACT,
    '*' to CalcKey.MULTIPLY,
    '/' to CalcKey.DIVIDE,
    '%' to CalcKey.PERCENT,
    '<' to CalcKey.BACKSPACE,
    '=' to CalcKey.EQUALS,
    'C' to CalcKey.CLEAR,
  )

  private fun type(text: String, start: CalcState = CalcState()): CalcState =
    text.fold(start) { state, char -> CalculatorEngine.press(state, keys.getValue(char)) }

  private fun assertValue(expected: String, expression: String) {
    val actual = CalculatorEngine.evaluate(expression) ?: throw AssertionError("No value: $expression")
    assertEquals(expression, 0, BigDecimal(expected).compareTo(actual))
  }

  @Test
  fun multiplicationComesBeforeAddition() {
    assertValue("14", "2+3×4")
    assertValue("7", "10-6÷2")
    assertValue("1", "10-6-3")
    assertValue("4", "8/4*2")
  }

  @Test
  fun decimalsAreExact() {
    assertValue("0.3", "0.1+0.2")
    assertEquals("0.3", type("0.1+0.2=").result)
  }

  @Test
  fun unaryMinus() {
    assertValue("-2", "−5+3")
    assertValue("-15", "5×−3")
    assertEquals("−15", type("5*-3=").result)
    assertEquals("−5", type("-5=").result)
  }

  @Test
  fun percentDividesByHundred() {
    assertValue("0.5", "50%")
    assertValue("20", "200×10%")
    assertValue("2000", "200÷10%")
  }

  @Test
  fun percentAfterPlusOrMinusIsTakenOfTheLeftSide() {
    assertValue("220", "200+10%")
    assertValue("180", "200−10%")
    assertValue("165", "100+50+10%")
    assertValue("200.2", "200+10%×2")
  }

  @Test
  fun malformedExpressionsHaveNoValue() {
    listOf("", " ", "+", "5+", "×5", "1.2.3", "5 apples", "Ans", ".", "%").forEach {
      assertNull(it, CalculatorEngine.evaluate(it))
    }
  }

  @Test
  fun resultIsLiveWhileTyping() {
    assertEquals("12", type("12").result)
    assertEquals("12", type("12+").result)
    assertEquals("15", type("12+3").result)
    assertFalse(type("12+3").finished)
    assertEquals("", type("-").result)
  }

  @Test
  fun divisionByZeroIsAnErrorOnEquals() {
    val typed = type("5/0")
    assertEquals("", typed.result)
    assertFalse(typed.error)

    val state = type("5/0=")
    assertTrue(state.error)
    assertFalse(state.finished)
    assertEquals("", state.result)
    assertEquals("0", state.lastAnswer)
    assertNull(CalculatorEngine.evaluate("5÷0"))
  }

  @Test
  fun anErrorCanBeCorrected() {
    val state = type("5/0=<2")
    assertFalse(state.error)
    assertEquals("5÷2", state.expression)
    assertEquals("2.5", state.result)
  }

  @Test
  fun resultsHaveAtMostTwelveDigits() {
    assertEquals("0.333333333333", type("1/3=").result)
    assertEquals("0.666666666667", type("2/3=").result)
    assertEquals("123456789012", type("123456789012=").result)
    assertEquals("1E12", type("999999999999+1=").result)
  }

  @Test
  fun digitAfterEqualsStartsAnew() {
    val state = type("2+3=7")
    assertEquals("7", state.expression)
    assertEquals("5", state.lastAnswer)
    assertFalse(state.finished)
    assertEquals("0.", type("2+3=.").expression)
  }

  @Test
  fun operatorAfterEqualsContinuesFromTheAnswer() {
    val state = type("2+3=*4")
    assertEquals("Ans×4", state.expression)
    assertEquals("20", state.result)
    assertEquals("1", type("1/3=*3=").result)
    assertEquals("0.05", type("2+3=%").result)
  }

  @Test
  fun answerKeyInsertsTheLastAnswer() {
    val state = type("2+3=10-A=")
    assertEquals("10−Ans", state.expression)
    assertEquals("5", state.result)
    assertEquals("0", type("A").result)
    assertEquals("2×Ans", type("2A").expression)
    assertEquals("Ans×2", type("A2").expression)
  }

  @Test
  fun operatorsReplaceEachOther() {
    assertEquals("5×", type("5+*").expression)
    assertEquals("5−", type("5+-").expression)
    assertEquals("5−", type("5--").expression)
    assertEquals("5×−", type("5*-").expression)
    assertEquals("5×−", type("5*--").expression)
    assertEquals("5+", type("5*-+").expression)
    assertEquals("", type("+").expression)
    assertEquals("−", type("-+").expression)
  }

  @Test
  fun numbersStayWellFormed() {
    assertEquals("0", type("000").expression)
    assertEquals("7", type("07").expression)
    assertEquals("0.5", type(".5").expression)
    assertEquals("1.25", type("1.2.5").expression)
    assertEquals("5+", type("5.+").expression)
    assertEquals("5+0.", type("5+.").expression)
    assertEquals("5%×2", type("5%2").expression)
    assertEquals("5%", type("5%%").expression)
    assertEquals("5+", type("5+%").expression)
    assertEquals("123456789012345", type("12345678901234567").expression)
  }

  @Test
  fun backspace() {
    assertEquals("1", type("12<").expression)
    assertEquals("5+", type("5+A<").expression)
    assertEquals("", type("<").expression)
    val afterEquals = type("2+3=<")
    assertEquals("", afterEquals.expression)
    assertEquals("5", afterEquals.lastAnswer)
  }

  @Test
  fun clearKeepsTheLastAnswer() {
    assertEquals(CalcState(lastAnswer = "5"), type("2+3=C"))
  }

  @Test
  fun equalsIgnoresAnUnfinishedEnd() {
    val state = type("5+=")
    assertEquals("5", state.expression)
    assertEquals("5", state.result)
    assertTrue(state.finished)
    assertEquals(CalcState(), type("="))
    assertEquals(state, type("=", state))
  }

  @Test
  fun hugeAnswersEndInAnErrorInsteadOfACrash() {
    var state = type("999999999999999*999999999999999=")
    repeat(40) { state = type("*A=", state) }
    assertTrue(state.error)
  }

  @Test
  fun unreadableStoredAnswerCountsAsZero() {
    assertEquals("5", type("A+5", CalcState(lastAnswer = "broken")).result)
  }
}
