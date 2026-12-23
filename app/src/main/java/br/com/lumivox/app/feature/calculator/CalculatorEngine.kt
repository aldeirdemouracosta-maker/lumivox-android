package br.com.lumivox.app.feature.calculator

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

internal const val PLUS = '+'
internal const val MINUS = '−'
internal const val TIMES = '×'
internal const val DIVIDE = '÷'
internal const val COMMA = ','

internal fun Char.isOperator() = this == PLUS || this == MINUS || this == TIMES || this == DIVIDE

sealed interface CalculationResult {
    data class Success(val text: String, val approximate: Boolean) : CalculationResult
    data class Failure(val message: String) : CalculationResult
}

/** Resolve expressões como "12+8×2", com vírgula decimal e precedência usual. */
object CalculatorEngine {

    private const val DECIMALS = 6
    private val context = MathContext.DECIMAL128
    private val roundingNoise = BigDecimal("1E-20")
    private val limit = BigDecimal("1E15")

    fun evaluate(expression: String): CalculationResult {
        val numbers = mutableListOf<BigDecimal>()
        val operators = mutableListOf<Char>()
        var index = 0

        while (true) {
            val negative = index < expression.length && expression[index] == MINUS
            if (negative) index++

            val start = index
            while (index < expression.length &&
                (expression[index] in '0'..'9' || expression[index] == COMMA)
            ) {
                index++
            }
            val number = expression.substring(start, index)
                .replace(COMMA, '.')
                .toBigDecimalOrNull()
                ?: return CalculationResult.Failure("Conta incompleta.")
            val value = if (negative) number.negate() else number

            when (operators.lastOrNull()) {
                TIMES -> {
                    operators.removeAt(operators.lastIndex)
                    numbers[numbers.lastIndex] = numbers.last().multiply(value, context)
                }
                DIVIDE -> {
                    if (value.signum() == 0) {
                        return CalculationResult.Failure("Não é possível dividir por zero.")
                    }
                    operators.removeAt(operators.lastIndex)
                    numbers[numbers.lastIndex] = numbers.last().divide(value, context)
                }
                else -> numbers += value
            }

            if (index == expression.length) break
            if (!expression[index].isOperator()) {
                return CalculationResult.Failure("Conta inválida.")
            }
            operators += expression[index]
            index++
        }

        var total = numbers.first()
        operators.forEachIndexed { position, operator ->
            val next = numbers[position + 1]
            total = if (operator == PLUS) total.add(next, context) else total.subtract(next, context)
        }
        return format(total)
    }

    private fun format(value: BigDecimal): CalculationResult {
        if (value.abs() >= limit) {
            return CalculationResult.Failure("O resultado é grande demais.")
        }
        val rounded = value.setScale(DECIMALS, RoundingMode.HALF_UP)
        val text = if (rounded.signum() == 0) {
            "0"
        } else {
            rounded.stripTrailingZeros().toPlainString().replace('.', COMMA).replace('-', MINUS)
        }
        return CalculationResult.Success(
            text = text,
            approximate = value.subtract(rounded).abs() > roundingNoise
        )
    }
}
