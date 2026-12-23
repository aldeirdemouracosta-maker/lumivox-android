package br.com.lumivox.app.core.accessibility

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.UUID

class TextToSpeechController(
    context: Context,
    private val listener: Listener
) : TextToSpeech.OnInitListener {

    interface Listener {
        fun onUnavailable()

        /** Informa se um texto pedido com [read] está sendo lido. */
        fun onReadingChanged(reading: Boolean)
        fun onReadingFinished()
    }

    private data class Request(val text: String, val reading: Boolean)

    private val mainHandler = Handler(Looper.getMainLooper())
    private var ready = false
    private var failed = false
    private var pending: Request? = null
    private var reading = false
    private var lastUtteranceId: String? = null

    private val progressListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) = Unit
        override fun onDone(utteranceId: String?) = finish(utteranceId, completed = true)

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) = finish(utteranceId, completed = false)
    }

    // Declarado por último: sem mecanismo de voz, onInit pode rodar dentro do construtor.
    private var textToSpeech: TextToSpeech? = TextToSpeech(context.applicationContext, this)

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            fail()
            return
        }

        val engine = textToSpeech ?: return
        val result = engine.setLanguage(Locale("pt", "BR"))
        ready = result != TextToSpeech.LANG_MISSING_DATA &&
            result != TextToSpeech.LANG_NOT_SUPPORTED
        engine.setSpeechRate(0.92f)
        engine.setOnUtteranceProgressListener(progressListener)
        if (!ready) {
            fail()
            return
        }

        pending?.let(::submit)
        pending = null
    }

    private fun fail() {
        failed = true
        pending = null
        updateReading(false)
        listener.onUnavailable()
    }

    /** Fala um aviso curto. Retorna false quando não há voz em português disponível. */
    fun speak(text: String): Boolean = request(Request(text.trim(), reading = false))

    /** Lê um texto do usuário, de qualquer tamanho, informando início e fim. */
    fun read(text: String): Boolean = request(Request(text.trim(), reading = true))

    private fun request(request: Request): Boolean {
        if (failed) return false
        if (request.text.isEmpty()) return true
        if (ready) {
            submit(request)
        } else {
            pending = request
            updateReading(request.reading)
        }
        return true
    }

    private fun submit(request: Request) {
        val engine = textToSpeech ?: return
        val session = UUID.randomUUID().toString()
        val chunks = splitForSpeech(request.text)
        lastUtteranceId = "$session-${chunks.lastIndex}"
        updateReading(request.reading)

        chunks.forEachIndexed { index, chunk ->
            val mode = if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            if (engine.speak(chunk, mode, null, "$session-$index") == TextToSpeech.ERROR) {
                stop()
                return
            }
        }
    }

    // O Android chama o UtteranceProgressListener fora da thread principal.
    private fun finish(utteranceId: String?, completed: Boolean) {
        mainHandler.post {
            if (utteranceId == null || utteranceId != lastUtteranceId || !reading) return@post
            updateReading(false)
            if (completed) listener.onReadingFinished()
        }
    }

    private fun updateReading(value: Boolean) {
        if (reading == value) return
        reading = value
        listener.onReadingChanged(value)
    }

    fun stop() {
        pending = null
        lastUtteranceId = null
        textToSpeech?.stop()
        updateReading(false)
    }

    fun shutdown() {
        stop()
        textToSpeech?.shutdown()
        textToSpeech = null
        ready = false
    }
}
