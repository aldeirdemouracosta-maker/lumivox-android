package br.com.lumivox.app.feature.braille

import java.text.Normalizer

/** Um caractere do texto, ou um sinal exigido pela escrita Braille, e as celas dele. */
data class BrailleToken(val name: String, val cells: String)

data class BrailleText(val tokens: List<BrailleToken>, val unsupported: List<String>) {
    val cells: String = tokens.joinToString("") { it.cells }
    val cellCount: Int = cells.count { !it.isWhitespace() }

    /** Descreve os pontos de cada cela, para quem está aprendendo ou não vê a tela. */
    fun describe(): String = tokens
        .filter { it.cells != "\n" }
        .joinToString(" ") { token ->
            if (token.cells == " ") "Espaço." else "${token.name}: ${describeCells(token.cells)}."
        }

    private fun describeCells(cells: String): String = cells.toList().joinToString(", depois ") { cell ->
        val dots = (1..6).filter { dot -> (cell.code - BLANK_CELL) and (1 shl (dot - 1)) != 0 }
        val prefix = if (dots.size == 1) "ponto " else "pontos "
        prefix + dots.joinToString(", ")
    }
}

private const val BLANK_CELL = 0x2800

/**
 * Converte texto em Braille de seis pontos, sem abreviaturas, conforme a
 * "Grafia Braille para a Língua Portuguesa" (Comissão Brasileira do Braille, MEC).
 */
object BrailleTranslator {

    private const val MIN_ALL_CAPS = 2

    private val letters = mapOf(
        'a' to cells("1"), 'b' to cells("12"), 'c' to cells("14"), 'd' to cells("145"),
        'e' to cells("15"), 'f' to cells("124"), 'g' to cells("1245"), 'h' to cells("125"),
        'i' to cells("24"), 'j' to cells("245"), 'k' to cells("13"), 'l' to cells("123"),
        'm' to cells("134"), 'n' to cells("1345"), 'o' to cells("135"), 'p' to cells("1234"),
        'q' to cells("12345"), 'r' to cells("1235"), 's' to cells("234"), 't' to cells("2345"),
        'u' to cells("136"), 'v' to cells("1236"), 'w' to cells("2456"), 'x' to cells("1346"),
        'y' to cells("13456"), 'z' to cells("1356"),
        'á' to cells("12356"), 'à' to cells("1246"), 'â' to cells("16"), 'ã' to cells("345"),
        'é' to cells("123456"), 'ê' to cells("126"), 'í' to cells("34"), 'ó' to cells("346"),
        'ô' to cells("1456"), 'õ' to cells("246"), 'ú' to cells("23456"), 'ü' to cells("1256"),
        'ç' to cells("12346"), 'è' to cells("2346"), 'ñ' to cells("12456")
    )

    private val accentNames = mapOf(
        'á' to "a agudo", 'à' to "a com crase", 'â' to "a circunflexo", 'ã' to "a com til",
        'é' to "e agudo", 'ê' to "e circunflexo", 'í' to "i agudo", 'ó' to "o agudo",
        'ô' to "o circunflexo", 'õ' to "o com til", 'ú' to "u agudo", 'ü' to "u com trema",
        'ç' to "c cedilha", 'è' to "e grave", 'ñ' to "n com til"
    )

    // As letras de "a" a "j" também representam os algarismos.
    private const val DIGIT_LETTERS = "jabcdefghi"

    private val quote = BrailleToken("aspas", cells("236"))
    private val singleQuote = BrailleToken("aspas simples", cells("56", "236"))
    private val hyphen = BrailleToken("hífen", cells("36"))
    private val apostrophe = BrailleToken("apóstrofo", cells("3"))
    private val space = BrailleToken("espaço", " ")
    private val newLine = BrailleToken("nova linha", "\n")
    private val capital = BrailleToken("sinal de maiúscula", cells("46"))
    private val allCaps = BrailleToken("sinal de palavra em maiúsculas", cells("46", "46"))
    private val endCaps = BrailleToken("fim das maiúsculas", cells("5"))
    private val number = BrailleToken("sinal de número", cells("3456"))
    private val letterAfterNumber = BrailleToken("sinal de letra", cells("5"))

    private val symbols = mapOf(
        ',' to BrailleToken("vírgula", cells("2")),
        ';' to BrailleToken("ponto e vírgula", cells("23")),
        ':' to BrailleToken("dois pontos", cells("25")),
        '.' to BrailleToken("ponto final", cells("3")),
        '?' to BrailleToken("interrogação", cells("26")),
        '!' to BrailleToken("exclamação", cells("235")),
        '…' to BrailleToken("reticências", cells("3", "3", "3")),
        '-' to hyphen, '‐' to hyphen, '‑' to hyphen,
        '–' to BrailleToken("traço", cells("36")),
        '—' to BrailleToken("travessão", cells("36", "36")),
        '−' to BrailleToken("menos", cells("36")),
        '(' to BrailleToken("abre parênteses", cells("126", "3")),
        ')' to BrailleToken("fecha parênteses", cells("6", "345")),
        '[' to BrailleToken("abre colchete", cells("12356", "3")),
        ']' to BrailleToken("fecha colchete", cells("6", "23456")),
        '"' to quote, '“' to quote, '”' to quote,
        '«' to BrailleToken("aspas angulares", cells("6", "236")),
        '»' to BrailleToken("aspas angulares", cells("6", "236")),
        '\'' to singleQuote, '‘' to singleQuote, '’' to singleQuote,
        '*' to BrailleToken("asterisco", cells("35")),
        '/' to BrailleToken("barra", cells("6", "2")),
        '&' to BrailleToken("e comercial", cells("12346")),
        '@' to BrailleToken("arroba", cells("156")),
        '#' to BrailleToken("cerquilha", cells("3456", "13")),
        '_' to BrailleToken("sublinhado", cells("46", "36")),
        '%' to BrailleToken("por cento", cells("456", "356")),
        '$' to BrailleToken("cifrão", cells("56")),
        '€' to BrailleToken("euro", cells("4", "15")),
        '°' to BrailleToken("grau", cells("356")),
        'º' to BrailleToken("ordinal masculino", cells("3", "135")),
        'ª' to BrailleToken("ordinal feminino", cells("3", "1")),
        '+' to BrailleToken("mais", cells("235")),
        '×' to BrailleToken("vezes", cells("236")),
        '÷' to BrailleToken("dividido", cells("256")),
        '=' to BrailleToken("igual", cells("2356")),
        '<' to BrailleToken("menor que", cells("246")),
        '>' to BrailleToken("maior que", cells("6", "135"))
    )

    fun translate(source: String): BrailleText {
        // Une letra e acento que venham separados, como em textos copiados de alguns apps.
        val text = Normalizer.normalize(source, Normalizer.Form.NFC)
        val tokens = mutableListOf<BrailleToken>()
        val unsupported = linkedSetOf<String>()
        var inNumber = false
        var capsUntil = 0
        var index = 0

        while (index < text.length) {
            val char = text[index]
            val lower = char.lowercaseChar()
            val letter = letters[lower]
            val previousIsDigit = index > 0 && text[index - 1].isAsciiDigit()
            val nextIsDigit = index + 1 < text.length && text[index + 1].isAsciiDigit()

            if (char.isAsciiDigit()) {
                if (!inNumber) tokens += number
                inNumber = true
                tokens += BrailleToken(char.toString(), letters.getValue(DIGIT_LETTERS[char - '0']))
                index++
                continue
            }
            // Vírgula decimal e ponto de milhar não interrompem o número.
            if (inNumber && (char == ',' || char == '.') && previousIsDigit && nextIsDigit) {
                tokens += symbols.getValue(char)
                index++
                continue
            }

            when {
                letter != null -> {
                    if (char.isUpperCase()) {
                        if (index >= capsUntil) {
                            var end = index
                            while (end < text.length && text[end].isUpperCase() &&
                                text[end].lowercaseChar() in letters
                            ) {
                                end++
                            }
                            capsUntil = end
                            tokens += if (end - index >= MIN_ALL_CAPS) allCaps else capital
                        }
                    } else {
                        val afterAllCaps = index == capsUntil && index >= MIN_ALL_CAPS &&
                            text[index - 1].isUpperCase() && text[index - 2].isUpperCase()
                        when {
                            afterAllCaps -> tokens += endCaps
                            inNumber && lower in 'a'..'j' -> tokens += letterAfterNumber
                        }
                    }
                    tokens += BrailleToken(accentNames[lower] ?: lower.toString(), letter)
                }
                char == '\n' -> tokens += newLine
                char == '\r' -> Unit
                char.isWhitespace() -> tokens += space
                (char == '\'' || char == '’') && index > 0 && text[index - 1].isLetter() &&
                    index + 1 < text.length && text[index + 1].isLetter() -> tokens += apostrophe
                char in symbols -> tokens += symbols.getValue(char)
                else -> {
                    val codePoint = text.codePointAt(index)
                    val visible = when (Character.getType(codePoint).toByte()) {
                        Character.FORMAT, Character.CONTROL, Character.NON_SPACING_MARK -> false
                        else -> true
                    }
                    if (visible) unsupported += String(Character.toChars(codePoint))
                    index += Character.charCount(codePoint) - 1
                }
            }
            inNumber = false
            index++
        }
        return BrailleText(tokens, unsupported.toList())
    }

    private fun Char.isAsciiDigit() = this in '0'..'9'

    private fun cells(vararg dots: String): String = dots.map { cell ->
        (BLANK_CELL + cell.sumOf { 1 shl (it.digitToInt() - 1) }).toChar()
    }.joinToString("")
}
