package br.com.lumivox.app.feature.calculator

import java.math.BigDecimal

/** Converte contas entre fala em português e a notação usada por [CalculatorEngine]. */
object SpokenMath {

    private val tokenPattern = Regex("""\d+(?:[.,]\d+)*|\p{L}+|[-+−–×*/÷]""")
    private val thousandsPattern = Regex("""\d{1,3}(\.\d{3})+(,\d+)?""")

    private val smallNumbers = mapOf(
        "zero" to 0, "um" to 1, "uma" to 1, "dois" to 2, "duas" to 2, "três" to 3, "tres" to 3,
        "quatro" to 4, "cinco" to 5, "seis" to 6, "sete" to 7, "oito" to 8, "nove" to 9,
        "dez" to 10, "onze" to 11, "doze" to 12, "treze" to 13, "quatorze" to 14, "catorze" to 14,
        "quinze" to 15, "dezesseis" to 16, "dezessete" to 17, "dezoito" to 18, "dezenove" to 19,
        "vinte" to 20, "trinta" to 30, "quarenta" to 40, "cinquenta" to 50, "sessenta" to 60,
        "setenta" to 70, "oitenta" to 80, "noventa" to 90, "cem" to 100, "cento" to 100,
        "duzentos" to 200, "duzentas" to 200, "trezentos" to 300, "trezentas" to 300,
        "quatrocentos" to 400, "quatrocentas" to 400, "quinhentos" to 500, "quinhentas" to 500,
        "seiscentos" to 600, "seiscentas" to 600, "setecentos" to 700, "setecentas" to 700,
        "oitocentos" to 800, "oitocentas" to 800, "novecentos" to 900, "novecentas" to 900
    )
    private val scales = mapOf("mil" to 1_000L, "milhão" to 1_000_000L, "milhões" to 1_000_000L)
    private val operatorWords = mapOf(
        "+" to PLUS, "mais" to PLUS,
        "-" to MINUS, "−" to MINUS, "–" to MINUS, "menos" to MINUS,
        "×" to TIMES, "*" to TIMES, "x" to TIMES, "vezes" to TIMES, "multiplicado" to TIMES,
        "/" to DIVIDE, "÷" to DIVIDE, "dividido" to DIVIDE
    )
    private val openingWords = setOf(
        "abrir", "abra", "calculadora", "calcular", "calcule", "calcula", "cálculo", "conta",
        "quanto", "quantos", "é", "são", "dá", "a", "o", "na", "faça", "resultado", "de"
    )
    private val closingWords = setOf("é", "dá", "igual", "a", "quanto")

    /**
     * Devolve a expressão ou null se a fala não for uma conta. Com [previousResult],
     * "mais cinco" continua a partir do último resultado.
     */
    fun parse(text: String, previousResult: String? = null): String? {
        val source = text.lowercase()
        // Símbolos desconhecidos (como %) mudariam a conta se fossem ignorados.
        val leftovers = tokenPattern.replace(source, "")
        if (leftovers.any { !it.isWhitespace() && it !in ".,?!=" }) return null

        val tokens = tokenPattern.findAll(source).map { it.value }
            .dropWhile { it in openingWords }
            .toList()
            .dropLastWhile { it in closingWords }
        val reader = Reader(tokens)
        val expression = StringBuilder()
        var operations = 0

        if (previousResult != null && reader.peek() in operatorWords) {
            expression.append(previousResult)
        } else {
            expression.append(reader.signedNumber() ?: return null)
        }
        while (!reader.finished) {
            expression.append(reader.operator() ?: return null)
            expression.append(reader.signedNumber() ?: return null)
            operations++
        }
        return expression.toString().takeIf { operations > 0 }
    }

    /** Lê um número sozinho, como "doze" ou "12". */
    fun parseNumber(text: String): String? {
        val reader = Reader(tokenPattern.findAll(text.lowercase()).map { it.value }.toList())
        return reader.signedNumber()?.takeIf { reader.finished }
    }

    /** "12+8" vira "12 mais 8", que o sintetizador lê corretamente. */
    fun toWords(expression: String): String = render(expression) { operator, unary ->
        when {
            unary -> "menos "
            operator == PLUS -> " mais "
            operator == MINUS -> " menos "
            operator == TIMES -> " vezes "
            else -> " dividido por "
        }
    }

    fun toDisplay(expression: String): String = render(expression) { operator, unary ->
        if (unary) operator.toString() else " $operator "
    }

    private fun render(expression: String, operatorText: (Char, Boolean) -> String): String =
        buildString {
            expression.forEachIndexed { index, char ->
                if (char.isOperator()) {
                    val unary = index == 0 || expression[index - 1].isOperator()
                    append(operatorText(char, unary))
                } else {
                    append(char)
                }
            }
        }

    private class Reader(private val tokens: List<String>) {
        private var position = 0
        val finished get() = position >= tokens.size

        fun peek(): String? = tokens.getOrNull(position)

        fun operator(): Char? {
            val word = peek()
            val operator = operatorWords[word] ?: return null
            position++
            if ((word == "dividido" || word == "multiplicado") && peek() == "por") position++
            return operator
        }

        fun signedNumber(): String? {
            val negative = operatorWords[peek()] == MINUS
            if (negative) position++
            val number = number() ?: return null
            return if (negative) "$MINUS$number" else number
        }

        private fun number(): String? {
            val first = peek() ?: return null
            if (first[0].isDigit() && (',' in first || '.' in first)) {
                position++
                val decimal = decimalFromDigits(first) ?: return null
                val scale = scales[peek()] ?: return decimal
                position++
                return BigDecimal(decimal.replace(COMMA, '.')).multiply(BigDecimal(scale))
                    .stripTrailingZeros().toPlainString().replace('.', COMMA)
            }

            val whole = integer() ?: return null
            if (peek() != "vírgula" && peek() != "ponto") return whole.toString()
            position++

            val decimals = StringBuilder()
            while (true) {
                val token = peek() ?: break
                if (token.all { it.isDigit() }) {
                    decimals.append(token)
                    position++
                } else {
                    decimals.append(integer() ?: break)
                }
            }
            return if (decimals.isEmpty()) null else "$whole$COMMA$decimals"
        }

        private fun decimalFromDigits(token: String): String? {
            val plain = if (thousandsPattern.matches(token)) token.replace(".", "") else token
            val normalized = plain.replace('.', COMMA)
            return normalized.takeIf { it.count { char -> char == COMMA } <= 1 }
        }

        /** Lê "duzentos e trinta e cinco mil e dez" e também "12 mil". */
        private fun integer(): Long? {
            var total = 0L
            var group: Long? = null
            // Só aceita partes cada vez menores: "vinte e cinco" sim, "cinco três" não.
            var available = 1_000
            var scaleLimit = Long.MAX_VALUE
            var started = false

            while (true) {
                val joined = started && peek() == "e"
                val token = tokens.getOrNull(if (joined) position + 1 else position) ?: break
                val small = smallNumbers[token]
                val digits = token.takeIf { it.all(Char::isDigit) }?.toLongOrNull()
                val scale = scales[token]

                when {
                    small != null && small < available && (small > 0 || !started) -> {
                        group = (group ?: 0L) + small
                        available = when {
                            token == "cem" || small < 20 -> 0
                            small < 100 -> 10
                            else -> 100
                        }
                    }
                    digits != null && (!started || (group == null && digits < 1_000)) -> {
                        group = digits
                        available = 0
                    }
                    scale != null && !joined && scale < scaleLimit &&
                        (group ?: 1L) < 1_000_000L -> {
                        total += (group ?: 1L) * scale
                        group = null
                        available = 1_000
                        scaleLimit = scale
                    }
                    else -> break
                }
                started = true
                position += if (joined) 2 else 1
            }
            return if (started) total + (group ?: 0L) else null
        }
    }
}
