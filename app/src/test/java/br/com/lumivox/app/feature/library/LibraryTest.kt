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

    @Test
    fun `titulo usa a primeira linha encurtada`() {
        assertEquals("Oi", SavedText(1, "Oi\ntudo bem").title)
        val title = SavedText(1, "palavra ".repeat(20)).title
        assertTrue(title, title.length <= 61 && title.endsWith("palavra…"))
    }

    @Test
    fun `descreve a lista numerada`() {
        val library = library()
        assertTrue(library.summary().startsWith("Nenhum texto salvo"))
        library.save("um")
        assertEquals("1 texto salvo.", library.summary())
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
        assertEquals(LibraryCommand.Undo, parseLibraryCommand("desfazer"))
        assertEquals(LibraryCommand.Close, parseLibraryCommand("Voltar"))
        listOf("", "abrir", "apagar tudo", "abrir texto azul", "bom dia").forEach {
            assertNull(it, parseLibraryCommand(it))
        }
    }
}
