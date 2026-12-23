package br.com.lumivox.app.core.accessibility

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale
import java.util.UUID

class TextToSpeechController(
    context: Context,
    private val onUnavailable: () -> Unit
) : TextToSpeech.OnInitListener {

    private var ready = false
    private var failed = false
    private var pendingText: String? = null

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
        if (!ready) fail()

        if (ready) {
            pendingText?.let { speak(it) }
            pendingText = null
        }
    }

    private fun fail() {
        failed = true
        pendingText = null
        onUnavailable()
    }

    /** Retorna false quando o aparelho não tem voz em português disponível. */
    fun speak(text: String): Boolean {
        if (failed) return false
        val message = text.trim()
        if (message.isEmpty()) return true

        if (!ready) {
            pendingText = message
            return true
        }

        textToSpeech?.speak(
            message,
            TextToSpeech.QUEUE_FLUSH,
            null,
            UUID.randomUUID().toString()
        )
        return true
    }

    fun stop() {
        pendingText = null
        textToSpeech?.stop()
    }

    fun shutdown() {
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        textToSpeech = null
        ready = false
    }
}

