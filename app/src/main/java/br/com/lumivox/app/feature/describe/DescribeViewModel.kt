package br.com.lumivox.app.feature.describe

import android.app.Application
import android.net.Uri
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface DescribeEvent {
    data object Working : DescribeEvent
    data object Ready : DescribeEvent
    data object NeedsKey : DescribeEvent
    data class Failed(val message: String) : DescribeEvent
}

class DescribeViewModel(application: Application) : AndroidViewModel(application) {

    private val keys = ApiKeyStore(application)

    var photo by mutableStateOf<Photo?>(null)
        private set
    var description by mutableStateOf("")
        private set
    /** O último erro completo, porque o aviso no rodapé corta os textos longos. */
    var error by mutableStateOf<String?>(null)
        private set
    var isWorking by mutableStateOf(false)
        private set
    var isReading by mutableStateOf(false)
        private set
    var hasKey by mutableStateOf(keys.load() != null)
        private set
    var isEditingKey by mutableStateOf(false)
        private set

    private val _events = Channel<DescribeEvent>(Channel.UNLIMITED)
    val events = _events.receiveAsFlow()

    private var job: Job? = null

    /** O que a voz lê e o que vai para a biblioteca. */
    val textWithWarning: String get() = "$description\n$AI_WARNING"

    /** Abre a foto e já pede a descrição. */
    fun open(uri: Uri, onLoaded: () -> Unit = {}) = work {
        photo = null
        description = ""
        val loaded = try {
            withContext(Dispatchers.IO) { loadPhoto(getApplication<Application>(), uri) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Throwable) {
            // Um arquivo estragado pode causar várias falhas, até falta de memória.
            fail("Não consegui abrir esta foto. O arquivo pode estar danificado.")
            return@work
        }
        onLoaded()
        photo = loaded
        requestFor(loaded)
    }

    fun describe() {
        val current = photo
        when {
            isWorking -> _events.trySend(DescribeEvent.Working)
            current == null ->
                _events.trySend(DescribeEvent.Failed("Tire ou escolha uma foto primeiro."))
            else -> work { requestFor(current) }
        }
    }

    fun cancel() {
        job?.cancel()
        isWorking = false
    }

    fun editKey(editing: Boolean) {
        isEditingKey = editing
    }

    /** Retorna a mensagem de erro, ou null se a chave foi guardada. */
    fun saveKey(value: String): String? {
        val key = cleanApiKey(value) ?: return "Isto não parece uma chave do Gemini. Copie a chave inteira."
        if (!keys.save(key)) return "Não foi possível guardar a chave neste celular."
        hasKey = true
        isEditingKey = false
        return null
    }

    fun deleteKey(): Boolean {
        if (!keys.delete()) return false
        hasKey = false
        isEditingKey = false
        return true
    }

    fun onReadingChanged(value: Boolean) {
        isReading = value
    }

    private suspend fun requestFor(photo: Photo) {
        val key = withContext(Dispatchers.IO) { keys.load() }
        hasKey = key != null
        if (key == null) {
            _events.trySend(DescribeEvent.NeedsKey)
            return
        }
        val result = withContext(Dispatchers.IO) {
            requestDescription(Base64.encodeToString(photo.jpeg, Base64.NO_WRAP), key)
        }
        when (result) {
            is DescribeResult.Success -> {
                description = result.text
                _events.trySend(DescribeEvent.Ready)
            }
            is DescribeResult.Failure -> fail(result.message)
        }
    }

    private fun fail(message: String) {
        error = message
        _events.trySend(DescribeEvent.Failed(message))
    }

    private fun work(block: suspend () -> Unit) {
        job?.cancel()
        isWorking = true
        error = null
        _events.trySend(DescribeEvent.Working)
        job = viewModelScope.launch {
            block()
            // Só chega aqui se não foi cancelado, então não apaga o aviso de um pedido mais novo.
            isWorking = false
        }
    }

    companion object {
        const val AI_WARNING = "Descrição feita por inteligência artificial. Pode ter erros."
    }
}
