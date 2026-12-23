package br.com.lumivox.app.feature.reader

import br.com.lumivox.app.core.accessibility.splitForSpeech
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderTest {

    @Test
    fun `texto curto fica em uma parte e texto vazio em nenhuma`() {
        assertEquals(listOf("Olá, mundo."), splitForSpeech("  Olá, mundo. "))
        assertEquals(emptyList<String>(), splitForSpeech(" \n "))
    }

    @Test
    fun `divide em paragrafos, frases e palavras`() {
        assertEquals(listOf("Um dois.", "Três."), splitForSpeech("Um dois.\nTrês.", 10))
        assertEquals(listOf("Oi. Olá.", "Tudo bem?"), splitForSpeech("Oi. Olá. Tudo bem?", 12))
        assertEquals(listOf("casa", "verde", "azul"), splitForSpeech("casa verde azul", 7))
        assertEquals(listOf("abcde", "fgh"), splitForSpeech("abcdefgh", 5))
    }

    @Test
    fun `texto longo respeita o limite sem perder palavras`() {
        val text = (1..5_000).joinToString(" ") { "palavra$it" }
        val chunks = splitForSpeech(text)

        assertTrue(chunks.all { it.length <= 1_000 })
        assertEquals(text, chunks.joinToString(" "))
    }

    @Test
    fun `nao separa emoji`() {
        assertEquals(listOf("abc", "😀de"), splitForSpeech("abc😀de", 4))
    }

    @Test
    fun `ditado e colagem entram no fim do texto`() {
        val reader = ReaderViewModel()

        reader.append("Bom dia.")
        reader.append("Tudo bem?")
        reader.append("Outro parágrafo", separator = "\n")

        assertEquals("Bom dia. Tudo bem?\nOutro parágrafo", reader.text)
    }

    @Test
    fun `limpar pode ser desfeito`() {
        val reader = ReaderViewModel()
        reader.updateText("Texto importante")

        reader.clearOrUndo()
        assertEquals("", reader.text)
        assertTrue(reader.canUndoClear)

        reader.clearOrUndo()
        assertEquals("Texto importante", reader.text)
        assertFalse(reader.canUndoClear)
    }

    @Test
    fun `avisa quando o texto passa do limite`() {
        val reader = ReaderViewModel()

        assertFalse(reader.updateText("a".repeat(ReaderViewModel.MAX_LENGTH + 1)))
        assertEquals(ReaderViewModel.MAX_LENGTH, reader.text.length)
    }
}
