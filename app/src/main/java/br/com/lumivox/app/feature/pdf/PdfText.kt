package br.com.lumivox.app.feature.pdf

import br.com.lumivox.app.feature.calculator.SpokenMath

private val lineBreaks = Regex("""\r\n?|\u2028|\u2029""")
private val spaces = Regex("""[ \t\u00A0]+""")

/**
 * O PDF quebra a linha onde a página acaba, não onde a frase acaba. Junta essas linhas
 * para a voz não pausar no meio da frase nem separar palavras hifenizadas.
 */
internal fun cleanPageText(raw: String): String {
    val result = StringBuilder()
    raw.replace("\u00AD", "").replace(lineBreaks, "\n").lines().forEach { rawLine ->
        val line = rawLine.replace(spaces, " ").trim()
        val previous = result.lastOrNull()
        when {
            line.isEmpty() -> if (previous != null && previous != '\n') result.append('\n')
            previous == null || previous == '\n' -> result.append(line)
            previous == '-' && result.getOrNull(result.length - 2)?.isLetter() == true &&
                line.first().isLowerCase() -> {
                result.setLength(result.length - 1)
                result.append(line)
            }
            previous in ".!?:;" -> result.append('\n').append(line)
            else -> result.append(' ').append(line)
        }
    }
    return result.toString().trim()
}

internal sealed interface PdfCommand {
    data object Listen : PdfCommand
    data object Next : PdfCommand
    data object Previous : PdfCommand
    data object Choose : PdfCommand
    data object Close : PdfCommand
    data class GoTo(val page: Int) : PdfCommand
}

internal fun parsePdfCommand(text: String): PdfCommand? {
    val command = text.trim().trimEnd('.', '!', '?').lowercase()
    return when (command) {
        "ouvir", "ler", "ler página", "continuar" -> PdfCommand.Listen
        "próxima", "próxima página", "avançar" -> PdfCommand.Next
        "anterior", "página anterior" -> PdfCommand.Previous
        "escolher", "escolher pdf", "abrir pdf", "trocar pdf", "outro pdf" -> PdfCommand.Choose
        "voltar", "fechar", "sair" -> PdfCommand.Close
        else -> {
            val number = command.substringAfter("página ", missingDelimiterValue = "")
            SpokenMath.parseNumber(number)?.toIntOrNull()?.let(PdfCommand::GoTo)
        }
    }
}
