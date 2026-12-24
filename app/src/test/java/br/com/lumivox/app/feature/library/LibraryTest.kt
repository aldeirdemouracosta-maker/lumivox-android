package br.com.lumivox.app.feature.library

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LibraryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val directory: File get() = File(folder.root, "biblioteca")

    private fun library() = Library(directory, now = { 1_000L })

    @Test
    fun `textos continuam salvos ao reabrir do mais novo para o mais antigo`() {
        val library = library()

        assertEquals(SaveResult.SAVED, library.save("Olá, ação!\nSegunda linha"))
        assertEquals(SaveResult.SAVED, library.save("  Receita  "))

        assertEquals(
            listOf("Receita", "Olá, ação!\nSegunda linha"),
            library().items.map { it.text }
        )
    }

    @Test
    fun `nao salva vazio nem repetido`() {
        val library = library()
        library.save("Bilhete")

        assertEquals(SaveResult.EMPTY, library.save(" \n "))
        assertEquals(SaveResult.ALREADY_SAVED, library.save("Bilhete\n"))
        assertEquals(1, library.items.size)
    }

    @Test
    fun `respeita o limite de textos`() {
        val library = library()
        repeat(Library.MAX_ITEMS) { library.save("Texto $it") }

        assertEquals(SaveResult.FULL, library.save("Mais um"))
        assertEquals(Library.MAX_ITEMS, library().items.size)
    }

    @Test
    fun `avisa quando nao consegue gravar`() {
        directory.writeText("um arquivo no lugar da pasta")
        val library = library()

        assertEquals(SaveResult.FAILED, library.save("Bilhete"))
        assertTrue(library.items.isEmpty())
    }

    @Test
    fun `apaga e recupera na mesma posicao`() {
        val library = library()
        listOf("um", "dois", "três").forEach(library::save)

        assertTrue(library.delete(library.items[1]))
        assertEquals(listOf("três", "um"), library().items.map { it.text })

        assertTrue(library.undoDelete())
        assertFalse(library.canUndoDelete)
        assertEquals(listOf("três", "dois", "um"), library().items.map { it.text })
    }

    @Test
    fun `texto salvo depois de apagar nao impede recuperar`() {
        val library = library()
        library.save("antigo")
        library.delete(library.items.first())
        library.save("novo")

        assertTrue(library.undoDelete())
        assertEquals(listOf("novo", "antigo"), library().items.map { it.text })
    }

    @Test
    fun `reconhece um texto ja guardado mesmo cortado`() {
        val library = library()
        library.save("Um texto comprido")

        assertTrue(library.keeps("Um texto"))
        assertFalse(library.keeps("Um texto diferente"))
    }

    private fun Library.insert(name: String, content: String = name): SaveResult {
        val staged = newStagingFolder()
        File(staged, name).writeText(content)
        return addFile(staged)
    }

    @Test
    fun `arquivos inseridos continuam ao reabrir com o tipo certo`() {
        val library = library()
        library.save("bilhete")
        listOf("Conta.PDF", "praia.jpg", "planilha.xlsx").forEach {
            assertEquals(SaveResult.SAVED, library.insert(it))
        }

        val reopened = library()
        assertEquals(
            listOf(SavedKind.FILE, SavedKind.PHOTO, SavedKind.PDF, SavedKind.TEXT),
            reopened.items.map { it.kind }
        )
        assertEquals("praia.jpg", reopened.items[1].file?.readText())
        assertEquals(
            "Arquivo 1: planilha.xlsx\nFoto 2: praia\nPDF 3: Conta\nTexto 4: bilhete",
            reopened.describe()
        )
    }

    @Test
    fun `nao insere o mesmo arquivo duas vezes`() {
        val library = library()
        library.insert("a.pdf", "um")

        assertEquals(SaveResult.ALREADY_SAVED, library.insert("a.pdf", "um"))
        assertEquals(SaveResult.SAVED, library.insert("a.pdf", "outro conteúdo"))
        assertEquals(SaveResult.FAILED, library.addFile(library.newStagingFolder()))
    }

    @Test
    fun `nome de arquivo nao conta como texto guardado`() {
        val library = library()
        library.insert("lista.pdf")

        assertFalse(library.keeps("lista"))
        assertEquals(SaveResult.SAVED, library.save("lista.pdf"))
    }

    @Test
    fun `limpar apaga tudo e desfazer recupera tudo`() {
        val library = library()
        library.save("bilhete")
        library.insert("praia.jpg")

        assertTrue(library.clear())
        assertTrue(library().items.isEmpty())

        assertTrue(library.undoDelete())
        assertFalse(library.canUndoDelete)
        assertEquals(listOf("praia.jpg", "bilhete"), library().items.map { it.text })
        assertEquals("praia.jpg", library.items.first().file?.readText())
    }

    @Test
    fun `sair da biblioteca apaga de vez`() {
        val library = library()
        library.insert("praia.jpg")
        library.clear()
        library.forgetDeleted()

        assertFalse(library.canUndoDelete)
        assertTrue(directory.walk().none { it.isFile })
    }

    @Test
    fun `faxina so remove sobras`() {
        val library = library()
        library.save("bilhete")
        library.insert("praia.jpg")
        File(library.newStagingFolder(), "metade.pdf").writeText("x")
        library.cleanUp()

        assertEquals(2, library().items.size)
        assertTrue(directory.walk().none { it.name == "metade.pdf" })
    }

    @Test
    fun `nome de arquivo fica seguro e mantem a extensao`() {
        assertEquals("a b.pdf", safeFileName("a/b.pdf", null))
        assertEquals("arquivo.jpg", safeFileName("..", "jpg"))
        assertEquals("Sr. João.pdf", safeFileName("Sr. João", "pdf"))
        val long = safeFileName("é".repeat(300) + ".pdf", null)
        assertTrue(long, long.toByteArray().size <= 255 && long.endsWith(".pdf"))
    }

    @Test
    fun `le textos antigos com acentos`() {
        assertEquals("ação", decodeText("\uFEFFação".toByteArray()))
        assertEquals("ação", decodeText("ação".toByteArray(Charsets.ISO_8859_1)))
    }

    @Test
    fun `conta o que foi inserido`() {
        assertEquals("1 item inserido na biblioteca.", importMessage(listOf(SaveResult.SAVED)))
        assertEquals(
            "2 itens inseridos na biblioteca. 1 arquivo passa de 100 megabytes e não foi inserido.",
            importMessage(listOf(SaveResult.SAVED, SaveResult.TOO_BIG, SaveResult.SAVED))
        )
    }

    @Test
    fun `titulo usa a primeira linha encurtada`() {
        assertEquals("Oi", SavedText(1, "Oi\ntudo bem").title)
        val title = SavedText(1, "palavra ".repeat(20)).title
        assertTrue(title, title.length <= 61 && title.endsWith("palavra…"))
    }

    @Test
    fun `descreve a lista numerada`() {
        val library = library()
        assertTrue(library.summary().startsWith("A biblioteca está vazia"))
        library.save("um")
        assertEquals("1 item salvo.", library.summary())
        library.save("dois")
        assertEquals("Texto 1: dois\nTexto 2: um", library.describe())
    }

    @Test
    fun `entende comandos de voz`() {
        assertEquals(LibraryCommand.Open(2), parseLibraryCommand("Abrir texto 2"))
        assertEquals(LibraryCommand.Open(2), parseLibraryCommand("abrir dois"))
        assertEquals(LibraryCommand.Listen(3), parseLibraryCommand("ouvir o texto três."))
        assertEquals(LibraryCommand.Braille(1), parseLibraryCommand("braille 1"))
        assertEquals(LibraryCommand.Delete(12), parseLibraryCommand("apagar texto número 12"))
        assertEquals(LibraryCommand.List, parseLibraryCommand("ouvir lista"))
        assertEquals(LibraryCommand.Insert, parseLibraryCommand("inserir"))
        assertEquals(LibraryCommand.Clear, parseLibraryCommand("Limpar."))
        assertEquals(LibraryCommand.Clear, parseLibraryCommand("apagar tudo"))
        assertEquals(LibraryCommand.Open(3), parseLibraryCommand("descrever foto 3"))
        assertEquals(LibraryCommand.Undo, parseLibraryCommand("desfazer"))
        assertEquals(LibraryCommand.Close, parseLibraryCommand("Voltar"))
        listOf("", "abrir", "abrir texto azul", "bom dia").forEach {
            assertNull(it, parseLibraryCommand(it))
        }
    }
}
