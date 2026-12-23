package br.com.lumivox.app.feature.home

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class HomeViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    fun showProcessing(message: String) {
        _uiState.update {
            it.copy(
                status = SystemStatus.PROCESSING,
                statusMessage = message,
                isListening = false
            )
        }
    }

    fun beginListening() {
        _uiState.update {
            it.copy(
                status = SystemStatus.LISTENING,
                statusMessage = "Ouvindo. Fale agora.",
                isListening = true
            )
        }
    }

    fun endListening() {
        _uiState.update {
            it.copy(
                status = SystemStatus.READY,
                statusMessage = "Sistema pronto",
                isListening = false
            )
        }
    }

    fun onSpeechResult(text: String) {
        val normalized = text.trim()
        _uiState.update {
            it.copy(
                status = SystemStatus.READY,
                statusMessage = if (normalized.isEmpty()) {
                    "Nenhuma fala reconhecida"
                } else {
                    "Comando reconhecido"
                },
                recognizedText = normalized,
                resultText = if (normalized.isEmpty()) {
                    it.resultText
                } else {
                    "Você disse: $normalized"
                },
                isListening = false
            )
        }
    }

    fun onSpeechError(message: String) {
        _uiState.update {
            it.copy(
                status = SystemStatus.ERROR,
                statusMessage = message,
                isListening = false
            )
        }
    }

    fun selectFeature(feature: FeatureAction): String {
        val message = when (feature) {
            FeatureAction.LISTEN_TEXT -> "Ouvir texto aberto. Digite, cole ou dite um texto."
            FeatureAction.READ_PDF -> "Ler PDF aberto. Toque em escolher PDF ou diga escolher PDF."
            FeatureAction.DESCRIBE_IMAGE -> "Descrição de imagem selecionada. Escolha uma foto ou abra a câmera."
            FeatureAction.CREATE_ACTIVITY -> "Criador de atividades selecionado. Informe o tema da atividade."
            FeatureAction.BRAILLE -> "Braille aberto. Digite, cole ou dite um texto para converter."
            FeatureAction.SPOKEN_CALCULATOR -> "Calculadora falada aberta. Digite ou fale uma conta."
            FeatureAction.LIBRARY -> "Biblioteca aberta."
            FeatureAction.HELP -> "Ajuda aberta. Diga o nome de um recurso ou toque em ouvir."
        }

        _uiState.update {
            it.copy(
                status = SystemStatus.READY,
                statusMessage = message,
                resultText = message,
                openTool = feature.takeIf { tool -> tool in availableTools }
            )
        }
        return message
    }

    fun resolveVoiceCommand(text: String): FeatureAction? {
        val command = text.lowercase()
        return when {
            "pdf" in command || "documento" in command -> FeatureAction.READ_PDF
            "descrever" in command || "imagem" in command || "foto" in command ->
                FeatureAction.DESCRIBE_IMAGE
            "atividade" in command || "exercício" in command -> FeatureAction.CREATE_ACTIVITY
            "braille" in command -> FeatureAction.BRAILLE
            "calculadora" in command || "calcular" in command || "cálculo" in command ->
                FeatureAction.SPOKEN_CALCULATOR
            "biblioteca" in command || "livro" in command -> FeatureAction.LIBRARY
            "ajuda" in command -> FeatureAction.HELP
            "ouvir" in command || "ler texto" in command -> FeatureAction.LISTEN_TEXT
            else -> null
        }
    }

    fun closeTool(): String {
        val message = "Menu principal."
        _uiState.update {
            it.copy(
                status = SystemStatus.READY,
                statusMessage = message,
                openTool = null
            )
        }
        return message
    }

    fun showMessage(message: String) {
        _uiState.update {
            it.copy(status = SystemStatus.READY, statusMessage = message)
        }
    }

    fun showError(message: String) {
        _uiState.update {
            it.copy(status = SystemStatus.ERROR, statusMessage = message)
        }
    }

    fun setHighContrast(enabled: Boolean) {
        _uiState.update {
            it.copy(
                highContrast = enabled,
                statusMessage = if (enabled) "Alto contraste ativado" else "Alto contraste desativado"
            )
        }
    }

    fun setLargeText(enabled: Boolean) {
        _uiState.update {
            it.copy(
                largeText = enabled,
                statusMessage = if (enabled) "Fonte ampliada ativada" else "Fonte ampliada desativada"
            )
        }
    }

    fun setAutoRead(enabled: Boolean) {
        _uiState.update {
            it.copy(
                autoRead = enabled,
                statusMessage = if (enabled) "Leitura automática ativada" else "Leitura automática desativada"
            )
        }
    }

    private companion object {
        val availableTools = setOf(
            FeatureAction.LISTEN_TEXT,
            FeatureAction.READ_PDF,
            FeatureAction.BRAILLE,
            FeatureAction.SPOKEN_CALCULATOR,
            FeatureAction.LIBRARY,
            FeatureAction.HELP
        )
    }
}
