package br.com.lumivox.app.feature.braille

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BrailleTranslatorTest {

    private fun assertBraille(expected: String, text: String) {
        assertEquals(text, expected, BrailleTranslator.translate(text).cells)
    }

    @Test
    fun `converte o alfabeto e as letras acentuadas`() {
        assertBraille("⠁⠃⠉⠙⠑⠋⠛⠓⠊⠚⠅⠇⠍⠝⠕⠏⠟⠗⠎⠞⠥⠧⠺⠭⠽⠵", "abcdefghijklmnopqrstuvwxyz")
        assertBraille("⠷⠫⠡⠜⠿⠣⠌⠬⠹⠪⠾⠳⠯", "áàâãéêíóôõúüç")
        assertBraille("⠷⠯", "a\u0301c\u0327")
    }

    @Test
    fun `sinaliza maiusculas`() {
        assertBraille("⠨⠎⠕⠋⠊⠁", "Sofia")
        assertBraille("⠨⠊⠝⠊⠉⠊⠁⠊⠎ ⠨⠍⠁⠊⠾⠎⠉⠥⠇⠁⠎", "Iniciais Maiúsculas")
        assertBraille("⠨⠨⠉⠁⠊⠭⠁ ⠨⠨⠁⠇⠞⠁", "CAIXA ALTA")
        assertBraille("⠨⠗⠄⠨⠎⠄⠨⠧⠄⠨⠏⠄", "R.S.V.P.")
        assertBraille("⠨⠨⠏⠙⠋⠐⠎", "PDFs")
        assertBraille("⠨⠫ ⠝⠕⠊⠞⠑", "À noite")
    }

    @Test
    fun `converte numeros`() {
        assertBraille("⠼⠁⠃⠉⠙⠑⠋⠛⠓⠊⠚", "1234567890")
        assertBraille("⠼⠁⠄⠃⠑⠚⠂⠑", "1.250,5")
        assertBraille("⠼⠁⠂ ⠼⠃⠄", "1, 2.")
        assertBraille("⠼⠁⠓⠚⠊⠤⠼⠁⠓⠑⠃", "1809–1852")
        assertBraille("⠼⠉⠐⠁ ⠼⠉⠨⠁ ⠼⠉⠍", "3a 3A 3m")
        assertBraille("⠼⠙⠑⠴ ⠧⠑⠵⠑⠎ ⠼⠓ ⠶ ⠼⠉⠋⠚⠴⠆", "45° vezes 8 = 360°;")
    }

    @Test
    fun `converte pontuacao`() {
        assertBraille("⠨⠕⠇⠷⠂ ⠍⠥⠝⠙⠕⠖", "Olá, mundo!")
        assertBraille("⠦⠎⠊⠍⠦ ⠣⠄⠝⠜⠕⠠⠜ ⠤⠤", "“sim” (não) —")
        assertBraille("⠙⠄⠷⠛⠥⠁", "d'água")
        assertBraille("⠰⠦⠁⠰⠦", "'a'")
        assertBraille("⠼⠑⠚⠸⠴ ⠼⠃⠄⠕", "50% 2º")
        assertBraille("⠁\n⠃", "a\r\nb")
    }

    @Test
    fun `informa o que nao foi convertido`() {
        val braille = BrailleTranslator.translate("oi 😀😀 ж")

        assertEquals(listOf("😀", "ж"), braille.unsupported)
        assertTrue(braille.cells.startsWith("⠕⠊ "))
    }

    @Test
    fun `descreve os pontos de cada cela`() {
        assertEquals(
            "sinal de maiúscula: pontos 4, 6. a agudo: pontos 1, 2, 3, 5, 6. Espaço. " +
                "sinal de número: pontos 3, 4, 5, 6. 1: ponto 1.",
            BrailleTranslator.translate("Á 1").describe()
        )
        assertEquals(
            "abre parênteses: pontos 1, 2, 6, depois ponto 3.",
            BrailleTranslator.translate("(").describe()
        )
        assertEquals(4, BrailleTranslator.translate("Á 1").cellCount)
    }

    @Test
    fun `desenha cada ponto na coluna certa`() {
        assertEquals(listOf(4, 6), brailleDots('⠨'))
        assertEquals(listOf(1, 3), brailleDots('⠅'))
        assertEquals(
            listOf(0 to 0, 0 to 1, 0 to 2, 1 to 0, 1 to 1, 1 to 2),
            (1..6).map(::dotPosition)
        )
    }

    @Test
    fun `quebra as linhas nos espacos sem perder celas`() {
        assertEquals(listOf("⠁⠃", "⠉⠙"), wrapBraille("⠁⠃ ⠉⠙", 2))
        assertEquals(listOf("⠁ ⠃", "⠉"), wrapBraille("⠁ ⠃ ⠉", 4))
        assertEquals(listOf("⠁⠃⠉", "⠙"), wrapBraille("⠁⠃⠉⠙", 3))
        assertEquals(listOf("⠁", "", "⠃"), wrapBraille("⠁\n\n⠃", 5))
    }

    @Test
    fun `limita o tamanho do texto`() {
        val viewModel = BrailleViewModel()

        assertEquals(false, viewModel.updateText("a".repeat(5_001)))
        assertEquals(5_000, viewModel.text.length)
        assertTrue(viewModel.cutMessage.contains("5 mil"))
    }
}
