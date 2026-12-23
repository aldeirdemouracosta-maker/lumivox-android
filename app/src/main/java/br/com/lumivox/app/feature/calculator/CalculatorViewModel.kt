package br.com.lumivox.app.feature.calculator

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class CalculatorKey(val label: String, val spoken: String) {
    CLEAR("C", "Limpar"),
    BACKSPACE("⌫", "Apagar"),
    LISTEN("", "Ouvir conta"),
    DIVIDE_KEY("÷", "dividido por"),
    SEVEN("7", "7"), EIGHT("8", "8"), NINE("9", "9"),
    TIMES_KEY("×", "vezes"),
    FOUR("4", "4"), FIVE("5", "5"), SIX("6", "6"),
    MINUS_KEY("−", "menos"),
    ONE("1", "1"), TWO("2", "2"), THREE("3", "3"),
    PLUS_KEY("+", "mais"),
    ZERO("0", "0"),
    COMMA_KEY(",", "vírgula"),
    EQUALS("=", "igual")
}

data class CalculatorUiState(
    val expression: String = "",
    val result: String? = null,
    val approximate: Boolean = false
)

/** [important] indica mensagens que também devem aparecer na faixa de status. */
data class CalculatorFeedback(
    val message: String,
    val important: Boolean = false,
    val isError: Boolean = false
)

class CalculatorViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(CalculatorUiState())
    val uiState: StateFlow<CalculatorUiState> = _uiState.asStateFlow()

    fun press(key: CalculatorKey): CalculatorFeedback = when (key) {
        CalculatorKey.CLEAR -> clear()
        CalculatorKey.BACKSPACE -> backspace()
        CalculatorKey.LISTEN -> CalculatorFeedback(describe(), important = true)
        CalculatorKey.EQUALS -> calculate()
        CalculatorKey.COMMA_KEY -> comma()
        CalculatorKey.DIVIDE_KEY,
        CalculatorKey.TIMES_KEY,
        CalculatorKey.MINUS_KEY,
        CalculatorKey.PLUS_KEY -> pressOperator(key)
        else -> digit(key)
    }

    /** Retorna null quando a fala não é uma conta. */
    fun calculateSpoken(text: String, continueResult: Boolean = true): CalculatorFeedback? {
        val previous = _uiState.value.result.takeIf { continueResult }
        val expression = SpokenMath.parse(text, previous) ?: return null
        _uiState.value = CalculatorUiState(expression)
        return calculate()
    }

    fun clear(): CalculatorFeedback {
        _uiState.value = CalculatorUiState()
        return CalculatorFeedback("Conta limpa.", important = true)
    }

    fun describe(): String {
        val state = _uiState.value
        if (state.expression.isEmpty()) return "Nenhuma conta digitada."
        val words = SpokenMath.toWords(state.expression)
        val result = state.result ?: return words
        val equals = if (state.approximate) "é aproximadamente" else "é igual a"
        return "$words $equals ${SpokenMath.toWords(result)}"
    }

    private fun digit(key: CalculatorKey): CalculatorFeedback {
        val expression = editableExpression()
        val number = expression.takeLastWhile { !it.isOperator() }
        if (number.count { it != COMMA } >= MAX_DIGITS) {
            return error("Limite de $MAX_DIGITS dígitos por número.")
        }
        val base = if (number == "0") expression.dropLast(1) else expression
        return append(base, key.label, key)
    }

    private fun comma(): CalculatorFeedback {
        val expression = editableExpression()
        val number = expression.takeLastWhile { !it.isOperator() }
        if (COMMA in number) return error("Este número já tem vírgula.")
        return append(expression, if (number.isEmpty()) "0$COMMA" else COMMA.toString(), key = CalculatorKey.COMMA_KEY)
    }

    private fun pressOperator(key: CalculatorKey): CalculatorFeedback {
        val state = _uiState.value
        val current = (state.result ?: state.expression).trimEnd(COMMA)
        val base = current.trimEnd { it.isOperator() }
        // No começo, o menos indica número negativo.
        if (base.isEmpty() && key != CalculatorKey.MINUS_KEY) {
            return error("Digite um número primeiro.")
        }
        return append(base, key.label, key)
    }

    private fun append(base: String, text: String, key: CalculatorKey): CalculatorFeedback {
        if (base.length >= MAX_LENGTH) return error("A conta está longa demais.")
        _uiState.value = CalculatorUiState(base + text)
        return CalculatorFeedback(key.spoken)
    }

    private fun backspace(): CalculatorFeedback {
        val expression = _uiState.value.expression
        if (expression.isEmpty()) return error("Nada para apagar.")
        _uiState.value = CalculatorUiState(expression.dropLast(1))
        val removed = CalculatorKey.entries.first { it.label == expression.last().toString() }
        return CalculatorFeedback("Apagado: ${removed.spoken}")
    }

    private fun calculate(): CalculatorFeedback {
        val expression = _uiState.value.expression
        if (expression.isEmpty()) return error("Nenhuma conta digitada.")
        return when (val result = CalculatorEngine.evaluate(expression)) {
            is CalculationResult.Failure -> error(result.message)
            is CalculationResult.Success -> {
                _uiState.value = CalculatorUiState(expression, result.text, result.approximate)
                CalculatorFeedback(describe(), important = true)
            }
        }
    }

    /** Depois de um resultado, digitar um número começa outra conta. */
    private fun editableExpression(): String {
        val state = _uiState.value
        return if (state.result == null) state.expression else ""
    }

    private fun error(message: String) =
        CalculatorFeedback(message, important = true, isError = true)

    private companion object {
        const val MAX_DIGITS = 15
        const val MAX_LENGTH = 60
    }
}
