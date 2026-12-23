package br.com.lumivox.app.feature.library

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import br.com.lumivox.app.feature.calculator.SpokenMath
import java.io.File
import java.io.IOException

/** O [id] é o momento em que o texto foi salvo, em milissegundos. */
data class SavedText(val id: Long, val text: String) {
    val title: String
        get() {
            val firstLine = text.lineSequence().first { it.isNotBlank() }.trim()
            if (firstLine.length <= TITLE_LENGTH) return firstLine
            return firstLine.take(TITLE_LENGTH).substringBeforeLast(' ').trimEnd() + "…"
        }

    private companion object {
        const val TITLE_LENGTH = 60
    }
}

enum class SaveResult { SAVED, ALREADY_SAVED, EMPTY, FULL, FAILED }

/** Textos salvos no aparelho, um arquivo por texto, do mais novo para o mais antigo. */
class Library(
    private val directory: File,
    private val now: () -> Long = System::currentTimeMillis
) {
    var items by mutableStateOf(load())
        private set
    private var deleted by mutableStateOf<SavedText?>(null)

    val canUndoDelete: Boolean get() = deleted != null

    /** Salva sempre como um texto novo, sem substituir os anteriores. */
    fun save(text: String): SaveResult {
        val content = text.trim()
        return when {
            content.isEmpty() -> SaveResult.EMPTY
            items.any { it.text == content } -> SaveResult.ALREADY_SAVED
            items.size >= MAX_ITEMS -> SaveResult.FULL
            else -> {
                val lastId = maxOf(items.firstOrNull()?.id ?: 0, deleted?.id ?: 0)
                val item = SavedText(maxOf(now(), lastId + 1), content)
                if (write(item)) SaveResult.SAVED else SaveResult.FAILED
            }
        }
    }

    /** Também vale para o começo de um texto salvo, que é o que o Braille abre dos longos. */
    fun keeps(text: String): Boolean = items.any { it.text.startsWith(text.trim()) }

    fun delete(item: SavedText): Boolean {
        val file = fileOf(item)
        if (file.exists() && !file.delete()) return false
        items = items - item
        deleted = item
        return true
    }

    fun undoDelete(): Boolean {
        val item = deleted ?: return false
        if (!write(item)) return false
        deleted = null
        return true
    }

    fun forgetDeleted() {
        deleted = null
    }

    fun summary(): String = when (items.size) {
        0 -> "Nenhum texto salvo. Em ouvir texto ou Braille, toque em salvar."
        1 -> "1 texto salvo."
        else -> "${items.size} textos salvos."
    }

    /** A lista numerada, para quem vai escolher o texto pela voz. */
    fun describe(): String = items.withIndex().joinToString("\n") { (index, item) ->
        "Texto ${index + 1}: ${item.title}"
    }

    private fun write(item: SavedText): Boolean {
        // Grava à parte e renomeia, para nunca deixar um texto pela metade.
        val temporary = File(directory, "${item.id}.tmp")
        val written = try {
            directory.mkdirs()
            temporary.writeText(item.text)
            temporary.renameTo(fileOf(item))
        } catch (error: IOException) {
            false
        }
        if (written) items = (items + item).sortedByDescending { it.id } else temporary.delete()
        return written
    }

    private fun load(): List<SavedText> = directory.listFiles().orEmpty()
        .filter { it.extension == EXTENSION }
        .mapNotNull { file ->
            val id = file.nameWithoutExtension.toLongOrNull() ?: return@mapNotNull null
            val text = try {
                file.readText()
            } catch (error: IOException) {
                return@mapNotNull null
            }
            if (text.isBlank()) null else SavedText(id, text)
        }
        .sortedByDescending { it.id }

    private fun fileOf(item: SavedText) = File(directory, "${item.id}.$EXTENSION")

    companion object {
        const val MAX_ITEMS = 200
        private const val EXTENSION = "txt"
    }
}

internal sealed interface LibraryCommand {
    data object List : LibraryCommand
    data object Undo : LibraryCommand
    data object Close : LibraryCommand
    data class Open(val number: Int) : LibraryCommand
    data class Listen(val number: Int) : LibraryCommand
    data class Braille(val number: Int) : LibraryCommand
    data class Delete(val number: Int) : LibraryCommand
}

internal fun parseLibraryCommand(text: String): LibraryCommand? {
    val command = text.trim().trimEnd('.', '!', '?').lowercase()
    when (command) {
        "ouvir", "ler", "listar", "ouvir lista", "ler lista" -> return LibraryCommand.List
        "desfazer" -> return LibraryCommand.Undo
        "voltar", "fechar", "sair" -> return LibraryCommand.Close
    }
    val words = command.split(' ').filter { it.isNotEmpty() }
    val verb = words.firstOrNull() ?: return null
    val rest = words.drop(1).dropWhile { it in setOf("o", "texto", "número") }
    val number = SpokenMath.parseNumber(rest.joinToString(" "))?.toIntOrNull() ?: return null
    return when (verb) {
        "abrir" -> LibraryCommand.Open(number)
        "ouvir", "ler" -> LibraryCommand.Listen(number)
        "braille" -> LibraryCommand.Braille(number)
        "apagar", "excluir" -> LibraryCommand.Delete(number)
        else -> null
    }
}
