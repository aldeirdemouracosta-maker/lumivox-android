package br.com.lumivox.app.core.accessibility

private const val MAX_CHUNK = 1_000

/**
 * Divide o texto em partes que o sintetizador aceita (o limite do Android é 4.000 caracteres),
 * de preferência no fim de um parágrafo, de uma frase ou de uma palavra.
 */
internal fun splitForSpeech(text: String, maxLength: Int = MAX_CHUNK): List<String> {
    val chunks = mutableListOf<String>()
    var rest = text.trim()
    while (rest.length > maxLength) {
        val window = rest.substring(0, maxLength)
        var cut = window.lastIndexOf('\n') + 1
        if (cut == 0) {
            cut = window.indices.lastOrNull { index ->
                window[index] in ".!?;:" && rest[index + 1].isWhitespace()
            }?.plus(1) ?: 0
        }
        if (cut == 0) cut = window.indexOfLast { it.isWhitespace() } + 1
        if (cut == 0) {
            // Não separa os dois lados de um emoji.
            cut = if (window.last().isHighSurrogate() && maxLength > 1) maxLength - 1 else maxLength
        }
        rest.substring(0, cut).trim().takeIf { it.isNotEmpty() }?.let(chunks::add)
        rest = rest.substring(cut).trimStart()
    }
    if (rest.isNotEmpty()) chunks += rest
    return chunks
}
