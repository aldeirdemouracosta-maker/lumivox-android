package br.com.lumivox.app.feature.reader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

open class ReaderViewModel(private val maxLength: Int = MAX_LENGTH) : ViewModel() {

    val cutMessage: String =
        "O texto passou do limite de ${maxLength / 1_000} mil caracteres e foi cortado."

    // Estado do Compose, e não StateFlow, para o cursor não pular durante a digitação.
    var text by mutableStateOf("")
        private set
    var isReading by mutableStateOf(false)
        private set
    private var clearedText by mutableStateOf<String?>(null)

    val canUndoClear: Boolean get() = text.isEmpty() && clearedText != null

    /** Retorna false quando o texto passou do limite e foi cortado. */
    fun updateText(value: String): Boolean {
        text = value.take(maxLength)
        if (text.isNotEmpty()) clearedText = null
        return value.length <= maxLength
    }

    /** Acrescenta ao fim do texto uma fala ditada ou um conteúdo colado. */
    fun append(addition: String, separator: String = " "): Boolean {
        val current = text.trimEnd()
        val joined = if (current.isEmpty()) addition.trim() else current + separator + addition.trim()
        return updateText(joined)
    }

    fun clearOrUndo(): String {
        val previous = clearedText
        return when {
            text.isNotEmpty() -> {
                clearedText = text
                text = ""
                "Texto apagado. Para recuperar, toque em desfazer."
            }
            previous != null -> {
                updateText(previous)
                "Texto recuperado."
            }
            else -> "Não há texto para limpar."
        }
    }

    fun onReadingChanged(value: Boolean) {
        isReading = value
    }

    companion object {
        const val MAX_LENGTH = 50_000
    }
}
