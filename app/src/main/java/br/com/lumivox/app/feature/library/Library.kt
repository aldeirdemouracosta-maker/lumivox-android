package br.com.lumivox.app.feature.library

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import br.com.lumivox.app.feature.calculator.SpokenMath
import java.io.File
import java.io.IOException
import java.util.UUID

enum class SavedKind(val label: String) {
    TEXT("Texto"), PDF("PDF"), PHOTO("Foto"), FILE("Arquivo")
}

/**
 * O [id] é o momento em que o item foi salvo, em milissegundos. Nos arquivos inseridos,
 * [text] é o nome do arquivo.
 */
data class SavedText(val id: Long, val text: String, val file: File? = null) {
    val kind: SavedKind
        get() = when (file?.extension?.lowercase()) {
            null -> SavedKind.TEXT
            "pdf" -> SavedKind.PDF
            in PHOTO_EXTENSIONS -> SavedKind.PHOTO
            else -> SavedKind.FILE
        }

    val title: String
        get() {
            if (kind == SavedKind.PDF || kind == SavedKind.PHOTO) return text.substringBeforeLast('.')
            val firstLine = text.lineSequence().first { it.isNotBlank() }.trim()
            if (firstLine.length <= TITLE_LENGTH) return firstLine
            return firstLine.take(TITLE_LENGTH).substringBeforeLast(' ').trimEnd() + "…"
        }

    private companion object {
        const val TITLE_LENGTH = 60
        val PHOTO_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "heic", "heif", "gif", "bmp")
    }
}

enum class SaveResult { SAVED, ALREADY_SAVED, EMPTY, TOO_BIG, FULL, FAILED }

/**
 * Itens salvos no aparelho, do mais novo para o mais antigo. Um texto é o arquivo "id.txt";
 * um arquivo inserido fica com o próprio nome dentro da pasta "id".
 */
class Library(
    private val directory: File,
    private val now: () -> Long = System::currentTimeMillis
) {
    var items by mutableStateOf(load())
        private set
    private var deleted by mutableStateOf(emptyList<SavedText>())

    val canUndoDelete: Boolean get() = deleted.isNotEmpty()

    private val trash: File get() = File(directory, "lixeira")

    /** Salva sempre como um texto novo, sem substituir os anteriores. */
    fun save(text: String): SaveResult {
        val content = text.trim()
        return when {
            content.isEmpty() -> SaveResult.EMPTY
            items.any { it.file == null && it.text == content } -> SaveResult.ALREADY_SAVED
            items.size >= MAX_ITEMS -> SaveResult.FULL
            write(SavedText(nextId(), content)) -> SaveResult.SAVED
            else -> SaveResult.FAILED
        }
    }

    /** Pasta vazia para copiar um arquivo antes de entregá-lo a [addFile]. */
    fun newStagingFolder(): File =
        File(directory, "${UUID.randomUUID()}$TEMPORARY").also { it.mkdirs() }

    /** Guarda o único arquivo da pasta [staged]. */
    fun addFile(staged: File): SaveResult {
        val file = staged.listFiles()?.singleOrNull() ?: return SaveResult.FAILED
        val repeated = items.any {
            it.file?.name == file.name && it.file?.length() == file.length()
        }
        if (repeated) return SaveResult.ALREADY_SAVED
        if (items.size >= MAX_ITEMS) return SaveResult.FULL
        val folder = File(directory, nextId().toString())
        val item = SavedText(folder.name.toLong(), file.name, File(folder, file.name))
        if (!staged.renameTo(folder)) return SaveResult.FAILED
        show(listOf(item))
        return SaveResult.SAVED
    }

    /** Também vale para o começo de um texto salvo, que é o que o Braille abre dos longos. */
    fun keeps(text: String): Boolean =
        items.any { it.file == null && it.text.startsWith(text.trim()) }

    fun delete(item: SavedText): Boolean = moveToTrash(listOf(item))

    fun clear(): Boolean = moveToTrash(items)

    fun undoDelete(): Boolean {
        val (recovered, lost) = deleted.partition { trashOf(it).renameTo(pathOf(it)) }
        show(recovered)
        deleted = lost
        return recovered.isNotEmpty() && lost.isEmpty()
    }

    fun forgetDeleted() {
        if (deleted.isEmpty()) return
        deleted = emptyList()
        trash.deleteRecursively()
    }

    /** Apaga o que sobrou de quando o aplicativo foi encerrado no meio de uma tarefa. */
    fun cleanUp() {
        trash.deleteRecursively()
        directory.listFiles().orEmpty()
            .filter { it.name.endsWith(TEMPORARY) }
            .forEach { it.deleteRecursively() }
    }

    fun summary(): String = when (items.size) {
        0 -> "A biblioteca está vazia. Toque em inserir para guardar um arquivo do celular."
        1 -> "1 item salvo."
        else -> "${items.size} itens salvos."
    }

    /** A lista numerada, para quem vai escolher o item pela voz. */
    fun describe(): String = items.withIndex().joinToString("\n") { (index, item) ->
        "${item.kind.label} ${index + 1}: ${item.title}"
    }

    private fun nextId(): Long {
        val lastId = maxOf(items.firstOrNull()?.id ?: 0, deleted.maxOfOrNull { it.id } ?: 0)
        return maxOf(now(), lastId + 1)
    }

    private fun show(added: List<SavedText>) {
        items = (items + added).sortedByDescending { it.id }
    }

    private fun moveToTrash(removed: List<SavedText>): Boolean {
        forgetDeleted()
        trash.mkdirs()
        val moved = removed.filter { !pathOf(it).exists() || pathOf(it).renameTo(trashOf(it)) }
        items = items - moved.toSet()
        deleted = moved
        return moved.size == removed.size
    }

    private fun write(item: SavedText): Boolean {
        // Grava à parte e renomeia, para nunca deixar um texto pela metade.
        val temporary = File(directory, "${item.id}$TEMPORARY")
        val written = try {
            directory.mkdirs()
            temporary.writeText(item.text)
            temporary.renameTo(pathOf(item))
        } catch (error: IOException) {
            false
        }
        if (written) show(listOf(item)) else temporary.delete()
        return written
    }

    private fun load(): List<SavedText> = directory.listFiles().orEmpty()
        .mapNotNull { if (it.isDirectory) loadFile(it) else loadText(it) }
        .sortedByDescending { it.id }

    private fun loadText(file: File): SavedText? {
        if (file.extension != EXTENSION) return null
        val id = file.nameWithoutExtension.toLongOrNull() ?: return null
        val text = try {
            file.readText()
        } catch (error: IOException) {
            return null
        }
        return if (text.isBlank()) null else SavedText(id, text)
    }

    private fun loadFile(folder: File): SavedText? {
        val id = folder.name.toLongOrNull() ?: return null
        val file = folder.listFiles()?.singleOrNull() ?: return null
        return SavedText(id, file.name, file)
    }

    private fun pathOf(item: SavedText) =
        File(directory, if (item.file == null) "${item.id}.$EXTENSION" else "${item.id}")

    private fun trashOf(item: SavedText) = File(trash, pathOf(item).name)

    companion object {
        const val MAX_ITEMS = 200
        private const val EXTENSION = "txt"
        private const val TEMPORARY = ".tmp"
    }
}

/** Nome seguro para gravar, sem perder a extensão. */
internal fun safeFileName(name: String?, extension: String?): String {
    val clean = name.orEmpty()
        .map { if (it in "/\\:*?\"<>|" || it.isISOControl()) ' ' else it }
        .joinToString("")
        .trim(' ', '.')
        .ifEmpty { "arquivo" }
    val current = clean.substringAfterLast('.', "").takeIf { it.length in 1..8 && it.all(Char::isLetterOrDigit) }
    val suffix = (current ?: extension)?.let { ".$it" }.orEmpty()
    val base = if (current == null) clean else clean.substringBeforeLast('.')
    // O limite do Android é de 255 bytes, e cada letra pode ocupar até 4.
    return base.take(50).trim() + suffix
}

/** Textos antigos do Windows não usam UTF-8 e perderiam os acentos. */
internal fun decodeText(bytes: ByteArray): String = try {
    bytes.decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF")
} catch (error: CharacterCodingException) {
    bytes.toString(Charsets.ISO_8859_1)
}

internal fun clearQuestion(count: Int): String {
    val what = if (count == 1) "O item salvo será apagado" else "Os $count itens salvos serão apagados"
    return "$what da biblioteca. Você pode desfazer enquanto não sair da biblioteca. " +
        "Os arquivos originais do celular não mudam."
}

/** O que dizer depois de inserir arquivos. */
internal fun importMessage(results: List<SaveResult>): String {
    fun count(result: SaveResult) = results.count { it == result }
    val saved = count(SaveResult.SAVED)
    val parts = mutableListOf<String>()
    if (saved > 0) parts += if (saved == 1) "1 item inserido na biblioteca." else "$saved itens inseridos na biblioteca."
    fun add(result: SaveResult, one: String, many: String) {
        val total = count(result)
        if (total == 1) parts += "1 arquivo $one." else if (total > 1) parts += "$total arquivos $many."
    }
    add(SaveResult.ALREADY_SAVED, "já estava na biblioteca", "já estavam na biblioteca")
    add(SaveResult.EMPTY, "está vazio e não foi inserido", "estão vazios e não foram inseridos")
    add(SaveResult.TOO_BIG, "passa de 100 megabytes e não foi inserido", "passam de 100 megabytes e não foram inseridos")
    add(SaveResult.FULL, "não coube: a biblioteca está cheia", "não couberam: a biblioteca está cheia")
    add(SaveResult.FAILED, "não pôde ser copiado", "não puderam ser copiados")
    return parts.joinToString(" ")
}

internal sealed interface LibraryCommand {
    data object List : LibraryCommand
    data object Undo : LibraryCommand
    data object Insert : LibraryCommand
    data object Clear : LibraryCommand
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
        "inserir", "inserir arquivo", "inserir foto", "inserir pdf", "adicionar" ->
            return LibraryCommand.Insert
        "limpar", "limpar tudo", "limpar biblioteca", "apagar tudo" -> return LibraryCommand.Clear
        "voltar", "fechar", "sair" -> return LibraryCommand.Close
    }
    val words = command.split(' ').filter { it.isNotEmpty() }
    val verb = words.firstOrNull() ?: return null
    val rest = words.drop(1).dropWhile { it in ITEM_WORDS }
    val number = SpokenMath.parseNumber(rest.joinToString(" "))?.toIntOrNull() ?: return null
    return when (verb) {
        "abrir", "descrever" -> LibraryCommand.Open(number)
        "ouvir", "ler" -> LibraryCommand.Listen(number)
        "braille" -> LibraryCommand.Braille(number)
        "apagar", "excluir" -> LibraryCommand.Delete(number)
        else -> null
    }
}

private val ITEM_WORDS = setOf("o", "a", "texto", "pdf", "foto", "arquivo", "item", "número")
