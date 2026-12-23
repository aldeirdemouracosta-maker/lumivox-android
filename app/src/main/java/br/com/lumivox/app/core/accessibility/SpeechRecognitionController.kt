package br.com.lumivox.app.core.accessibility

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

class SpeechRecognitionController(
    context: Context,
    private val listener: Listener
) : RecognitionListener {

    interface Listener {
        fun onPreparing()
        fun onListeningStarted()
        fun onProcessing()
        fun onListeningFinished()
        fun onResult(text: String)
        fun onError(message: String)
    }

    private enum class State { IDLE, PREPARING, LISTENING, PROCESSING }

    private var state = State.IDLE

    private val appContext = context.applicationContext
    private val recognizer: SpeechRecognizer? =
        if (SpeechRecognizer.isRecognitionAvailable(appContext)) {
            SpeechRecognizer.createSpeechRecognizer(appContext).also {
                it.setRecognitionListener(this)
            }
        } else {
            null
        }

    /** Um toque sempre tem efeito: inicia, encerra a fala ou cancela a espera. */
    fun toggle() {
        when (state) {
            State.IDLE -> start()
            State.LISTENING -> {
                enterProcessing()
                recognizer?.stopListening()
            }
            State.PREPARING, State.PROCESSING -> cancel()
        }
    }

    private fun start() {
        val service = recognizer
        if (service == null) {
            listener.onError("O reconhecimento de voz não está disponível neste aparelho.")
            return
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Fale com o LUMIVOX")
        }
        state = State.PREPARING
        listener.onPreparing()
        service.startListening(intent)
    }

    fun cancel() {
        if (state == State.IDLE) return
        state = State.IDLE
        recognizer?.cancel()
        listener.onListeningFinished()
    }

    private fun enterProcessing() {
        state = State.PROCESSING
        listener.onProcessing()
    }

    fun destroy() {
        state = State.IDLE
        recognizer?.cancel()
        recognizer?.destroy()
    }

    override fun onReadyForSpeech(params: Bundle?) {
        if (state != State.PREPARING) return
        state = State.LISTENING
        listener.onListeningStarted()
    }

    override fun onResults(results: Bundle?) {
        if (state == State.IDLE) return
        state = State.IDLE
        val text = results
            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            ?.firstOrNull()
            .orEmpty()
        listener.onListeningFinished()
        listener.onResult(text)
    }

    override fun onPartialResults(partialResults: Bundle?) = Unit
    override fun onBeginningOfSpeech() = Unit
    override fun onRmsChanged(rmsdB: Float) = Unit
    override fun onBufferReceived(buffer: ByteArray?) = Unit
    override fun onEndOfSpeech() {
        if (state == State.LISTENING) enterProcessing()
    }

    override fun onEvent(eventType: Int, params: Bundle?) = Unit

    override fun onError(error: Int) {
        if (state == State.IDLE) return
        state = State.IDLE
        // Libera uma sessão presa para que o próximo toque funcione.
        if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) recognizer?.cancel()

        val message = when (error) {
            SpeechRecognizer.ERROR_AUDIO -> "Não foi possível acessar o áudio."
            SpeechRecognizer.ERROR_CLIENT -> "A escuta foi interrompida."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Permissão do microfone negada."
            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Falha de rede durante o reconhecimento de voz."
            SpeechRecognizer.ERROR_NO_MATCH -> "Não consegui compreender a fala. Tente novamente."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "O reconhecimento de voz está ocupado."
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Nenhuma fala foi detectada."
            else -> "Ocorreu um erro no reconhecimento de voz."
        }
        listener.onError(message)
    }
}

