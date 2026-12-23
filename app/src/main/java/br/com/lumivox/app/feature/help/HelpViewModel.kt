package br.com.lumivox.app.feature.help

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

class HelpViewModel : ViewModel() {

    /** Assuntos em leitura: um só, todos ou nenhum. */
    var reading by mutableStateOf(emptyList<HelpTopic>())
        private set

    fun onReadingStarted(topics: List<HelpTopic>) {
        reading = topics
    }

    fun onReadingChanged(value: Boolean) {
        if (!value) reading = emptyList()
    }
}
