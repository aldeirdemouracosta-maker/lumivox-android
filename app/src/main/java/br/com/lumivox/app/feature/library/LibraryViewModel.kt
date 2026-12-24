package br.com.lumivox.app.feature.library

import android.app.Application
import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    // Fora do backup automático do Android: os itens não saem do aparelho.
    val library = Library(File(application.noBackupFilesDir, "biblioteca")).apply { cleanUp() }

    var isReading by mutableStateOf(false)
        private set
    var isImporting by mutableStateOf(false)
        private set
    var isConfirmingClear by mutableStateOf(false)
        private set

    private val _imports = Channel<List<SaveResult>>(Channel.UNLIMITED)

    /** O resultado de cada vez que a pessoa inseriu arquivos. */
    val imports = _imports.receiveAsFlow()

    fun onReadingChanged(value: Boolean) {
        isReading = value
    }

    fun confirmClear(confirming: Boolean) {
        isConfirmingClear = confirming
    }

    fun importFiles(uris: List<Uri>) {
        if (uris.isEmpty() || isImporting) return
        isImporting = true
        viewModelScope.launch {
            val results = uris.map { uri ->
                try {
                    importOne(uri)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    // Cada aplicativo de arquivos falha do seu jeito.
                    SaveResult.FAILED
                }
            }
            isImporting = false
            _imports.trySend(results)
        }
    }

    private suspend fun importOne(uri: Uri): SaveResult {
        val resolver = getApplication<Application>().contentResolver
        val (name, type) = withContext(Dispatchers.IO) { displayName(resolver, uri) to resolver.getType(uri) }
        if (type == "text/plain") {
            // Um texto simples entra como texto, para abrir em Ouvir texto e em Braille.
            val text = withContext(Dispatchers.IO) { readText(resolver, uri) }
            if (text != null) return library.save(text)
        }
        val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(type)
        val staged = withContext(Dispatchers.IO) { library.newStagingFolder() }
        try {
            val size = withContext(Dispatchers.IO) {
                open(resolver, uri).use { input ->
                    File(staged, safeFileName(name, extension)).outputStream()
                        .use { copy(input, it, MAX_FILE_BYTES) }
                }
            }
            return when (size) {
                null -> SaveResult.TOO_BIG
                0L -> SaveResult.EMPTY
                else -> library.addFile(staged)
            }
        } finally {
            withContext(NonCancellable + Dispatchers.IO) { staged.deleteRecursively() }
        }
    }

    private fun open(resolver: ContentResolver, uri: Uri): InputStream =
        resolver.openInputStream(uri) ?: throw IOException("Arquivo indisponível")

    private fun displayName(resolver: ContentResolver, uri: Uri): String? = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    }.getOrNull()

    /** Retorna null se for grande demais para virar um texto da biblioteca. */
    private fun readText(resolver: ContentResolver, uri: Uri): String? {
        val bytes = ByteArrayOutputStream()
        open(resolver, uri).use { copy(it, bytes, MAX_TEXT_BYTES) } ?: return null
        return decodeText(bytes.toByteArray())
    }

    /** Retorna quantos bytes copiou, ou null se passou do limite. */
    private fun copy(input: InputStream, output: OutputStream, limit: Long): Long? {
        val buffer = ByteArray(64 * 1_024)
        var total = 0L
        while (true) {
            val count = input.read(buffer)
            if (count < 0) return total
            total += count
            if (total > limit) return null
            output.write(buffer, 0, count)
        }
    }

    private companion object {
        const val MAX_FILE_BYTES = 100L * 1_024 * 1_024
        const val MAX_TEXT_BYTES = 50_000L
    }
}
