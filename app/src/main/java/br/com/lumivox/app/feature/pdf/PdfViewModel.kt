package br.com.lumivox.app.feature.pdf

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PdfUiState(
    val name: String? = null,
    val pageCount: Int = 0,
    val pageIndex: Int = 0,
    val text: String = "",
    val isLoading: Boolean = false,
    val isReading: Boolean = false,
    /** Buscando a próxima página para continuar a leitura. */
    val isAdvancing: Boolean = false
) {
    val isActive: Boolean get() = isReading || isAdvancing
}

sealed interface PdfEvent {
    data class Announce(val message: String, val isError: Boolean = false) : PdfEvent
    data class ReadPage(val text: String) : PdfEvent
}

class PdfViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(PdfUiState())
    val uiState: StateFlow<PdfUiState> = _uiState.asStateFlow()

    private val _events = Channel<PdfEvent>(Channel.UNLIMITED)
    val events = _events.receiveAsFlow()

    private var document: PdfDocument? = null
    private var job: Job? = null

    fun open(uri: Uri) {
        job?.cancel()
        _uiState.update { it.copy(isLoading = true, isAdvancing = false) }
        job = viewModelScope.launch {
            var opened: PdfDocument? = null
            try {
                val (pageIndex, text) = withContext(Dispatchers.IO) {
                    val pdf = PdfDocument.open(getApplication<Application>(), uri).also { opened = it }
                    findText(pdf, 0) ?: throw NoTextException()
                }
                val pdf = checkNotNull(opened)
                closeInBackground(document)
                document = pdf
                opened = null
                _uiState.value = PdfUiState(pdf.name, pdf.pageCount, pageIndex, text)
                val pages = if (pdf.pageCount == 1) "1 página" else "${pdf.pageCount} páginas"
                announce("PDF aberto: ${pdf.name}, $pages. Toque em ouvir.")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                // Um PDF malformado pode causar qualquer falha na biblioteca, até falta de memória.
                _uiState.update { it.copy(isLoading = false) }
                announce(messageFor(error), isError = true)
            } finally {
                closeInBackground(opened)
            }
        }
    }

    /** Vai para outra página; com [read], já começa a ler. */
    fun goTo(index: Int, read: Boolean) {
        val pdf = document ?: return announce(NO_DOCUMENT, isError = true)
        when {
            index < 0 -> return announce("Esta já é a primeira página.")
            index >= pdf.pageCount && index == _uiState.value.pageIndex + 1 ->
                return announce("Esta já é a última página.")
            index >= pdf.pageCount ->
                return announce("O documento só tem ${pdf.pageCount} páginas.", isError = true)
        }
        loadPage(read) {
            val text = withContext(Dispatchers.IO) { pdf.pageText(index) }
            showPage(index, text)
            when {
                text.isBlank() -> {
                    stopAdvancing()
                    announce("Página ${index + 1}. Esta página não tem texto para ler.")
                }
                read -> _events.trySend(PdfEvent.ReadPage(text))
                else -> announce("Página ${index + 1} de ${pdf.pageCount}.")
            }
        }
    }

    /** Ao terminar uma página, segue para a próxima que tiver texto. */
    fun continueReading() {
        val pdf = document ?: return
        val from = _uiState.value.pageIndex + 1
        loadPage(read = true) {
            val next = withContext(Dispatchers.IO) { findText(pdf, from) }
            if (next == null) {
                stopAdvancing()
                announce("Fim do documento.")
            } else {
                showPage(next.first, next.second)
                _events.trySend(PdfEvent.ReadPage(next.second))
            }
        }
    }

    fun onReadingChanged(reading: Boolean) {
        _uiState.update {
            it.copy(isReading = reading, isAdvancing = it.isAdvancing && !reading)
        }
    }

    /** Desiste da página que estava sendo carregada para leitura. */
    fun cancelAdvance() {
        if (!_uiState.value.isAdvancing) return
        job?.cancel()
        stopAdvancing()
    }

    private fun loadPage(read: Boolean, block: suspend CoroutineScope.() -> Unit) {
        // Não interrompe a abertura de outro arquivo.
        if (_uiState.value.isLoading) return
        job?.cancel()
        _uiState.update { it.copy(isAdvancing = read) }
        job = viewModelScope.launch {
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                stopAdvancing()
                announce("Não consegui ler esta página.", isError = true)
            }
        }
    }

    private suspend fun findText(pdf: PdfDocument, from: Int): Pair<Int, String>? {
        for (index in from until pdf.pageCount) {
            currentCoroutineContext().ensureActive()
            val text = pdf.pageText(index)
            if (text.isNotBlank()) return index to text
        }
        return null
    }

    private fun showPage(index: Int, text: String) {
        _uiState.update { it.copy(pageIndex = index, text = text) }
    }

    private fun stopAdvancing() {
        _uiState.update { it.copy(isAdvancing = false) }
    }

    private fun announce(message: String, isError: Boolean = false) {
        _events.trySend(PdfEvent.Announce(message, isError))
    }

    private fun messageFor(error: Throwable): String = when (error) {
        is NoTextException ->
            "Este PDF não tem texto. Ele parece ser digitalizado, só com imagens, e ainda não consigo ler."
        is InvalidPasswordException -> "Este PDF é protegido por senha e não pode ser aberto."
        is OutOfMemoryError -> "Este PDF é grande demais para a memória do aparelho."
        else -> "Não consegui abrir este PDF. O arquivo pode estar danificado ou indisponível."
    }

    private fun closeInBackground(pdf: PdfDocument?) {
        if (pdf == null) return
        // Fora do viewModelScope, para fechar mesmo quando a tela já foi encerrada.
        CoroutineScope(Dispatchers.IO).launch { runCatching { pdf.close() } }
    }

    override fun onCleared() {
        closeInBackground(document)
        document = null
    }

    private class NoTextException : Exception()

    private companion object {
        const val NO_DOCUMENT = "Escolha um PDF primeiro."
    }
}
