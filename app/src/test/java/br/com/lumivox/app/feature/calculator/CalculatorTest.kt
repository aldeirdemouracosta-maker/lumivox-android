package br.com.lumivox.app.feature.calculator

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorTest {

    private fun result(expression: String): String =
        (CalculatorEngine.evaluate(expression) as CalculationResult.Success).text

    private fun CalculatorViewModel.type(keys: String): CalculatorFeedback =
        keys.map { char -> press(CalculatorKey.entries.first { it.label == char.toString() }) }.last()

    @Test
    fun `calcula com precedencia e virgula decimal`() {
        assertEquals("28", result("12+8×2"))
        assertEquals("0,3", result("0,1+0,2"))
        assertEquals("5", result("10−3−2"))
        assertEquals("20", result("100÷10×2"))
        assertEquals("−16", result("8×−2"))
        assertEquals("1000", result("500×2"))
        assertEquals("0", result("5−5"))
    }

    @Test
    fun `informa resultado aproximado`() {
        assertEquals(CalculationResult.Success("3,333333", true), CalculatorEngine.evaluate("10÷3"))
        assertEquals(CalculationResult.Success("10", false), CalculatorEngine.evaluate("10÷3×3"))
        assertEquals(CalculationResult.Success("2,5", false), CalculatorEngine.evaluate("5÷2"))
    }

    @Test
    fun `recusa divisao por zero, conta incompleta e resultado enorme`() {
        assertTrue(CalculatorEngine.evaluate("5÷0") is CalculationResult.Failure)
        assertTrue(CalculatorEngine.evaluate("5+") is CalculationResult.Failure)
        assertTrue(CalculatorEngine.evaluate("") is CalculationResult.Failure)
        assertTrue(CalculatorEngine.evaluate("999999999999999×999") is CalculationResult.Failure)
    }

    @Test
    fun `entende contas ditadas`() {
        assertEquals("12+8", SpokenMath.parse("doze mais oito"))
        assertEquals("12+8", SpokenMath.parse("Quanto é 12 + 8?"))
        assertEquals("12×8", SpokenMath.parse("12x8"))
        assertEquals("100÷4", SpokenMath.parse("cem dividido por quatro"))
        assertEquals("235×2", SpokenMath.parse("duzentos e trinta e cinco vezes dois"))
        assertEquals("2026−1", SpokenMath.parse("dois mil e vinte e seis menos um"))
        assertEquals("1500000+12000", SpokenMath.parse("um milhão e quinhentos mil mais 12 mil"))
        assertEquals("1500000+1", SpokenMath.parse("1,5 milhão mais 1"))
        assertEquals("1250,5+1", SpokenMath.parse("1.250,5 mais 1"))
        assertEquals("2,05+3,25", SpokenMath.parse("dois vírgula zero cinco mais três vírgula vinte e cinco"))
        assertEquals("−5×−2", SpokenMath.parse("menos cinco vezes menos dois"))
        assertEquals("7+1", SpokenMath.parse("calcular sete mais um é igual a"))
    }

    @Test
    fun `nao inventa conta quando a fala nao e clara`() {
        listOf("bom dia", "doze", "doze mais", "cinco três mais dois", "10% + 5", "", "abrir calculadora")
            .forEach { assertNull(it, SpokenMath.parse(it)) }
    }

    @Test
    fun `continua a partir do resultado falado`() {
        val calculator = CalculatorViewModel()

        assertEquals("12 mais 8 é igual a 20", calculator.calculateSpoken("doze mais oito")?.message)
        assertEquals("20 menos 5 é igual a 15", calculator.calculateSpoken("menos cinco")?.message)
    }

    @Test
    fun `teclas montam e resolvem a conta`() {
        val calculator = CalculatorViewModel()

        assertEquals("12 mais 8 vezes 2 é igual a 28", calculator.type("12+8×2=").message)
        calculator.type("−8=")
        assertEquals("20", calculator.uiState.value.result)
        calculator.type("7")
        assertEquals(CalculatorUiState("7"), calculator.uiState.value)
    }

    @Test
    fun `teclas corrigem entradas repetidas`() {
        val calculator = CalculatorViewModel()

        assertTrue(calculator.type("+").isError)
        calculator.type("007,")
        assertTrue(calculator.type(",").isError)
        calculator.type("+×2")
        assertEquals("7×2", calculator.uiState.value.expression)
        assertEquals("Apagado: 2", calculator.press(CalculatorKey.BACKSPACE).message)
        assertTrue(calculator.type("=").isError)
        calculator.type("C")
        assertEquals("", calculator.uiState.value.expression)
        assertTrue(calculator.press(CalculatorKey.BACKSPACE).isError)
    }

    @Test
    fun `le numeros negativos e resultado aproximado`() {
        val calculator = CalculatorViewModel()

        assertEquals("3 menos 5 é igual a menos 2", calculator.type("3−5=").message)
        assertEquals("10 dividido por 3 é aproximadamente 3,333333", calculator.type("10÷3=").message)
    }
}
