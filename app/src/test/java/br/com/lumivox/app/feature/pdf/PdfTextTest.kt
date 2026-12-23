package br.com.lumivox.app.feature.pdf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PdfTextTest {

    @Test
    fun `junta linhas quebradas no meio da frase`() {
        assertEquals(
            "O gato subiu no telhado.\nDepois desceu.",
            cleanPageText("O gato  subiu\r\nno telhado.\r\nDepois desceu.\r\n")
        )
    }

    @Test
    fun `junta palavras hifenizadas e preserva outros hifens`() {
        assertEquals("Uma biblioteca acessível", cleanPageText("Uma biblio-\nteca acessível"))
        assertEquals("Itens 1- segundo", cleanPageText("Itens 1-\nsegundo"))
        assertEquals("São Paulo- Brasil", cleanPageText("São Paulo-\nBrasil"))
    }

    @Test
    fun `mantem paragrafos e descarta paginas vazias`() {
        assertEquals("Título\nTexto", cleanPageText("Título\n\n\n Texto \n"))
        assertEquals("", cleanPageText(" \n\r\n "))
    }

    @Test
    fun `entende comandos de voz`() {
        assertEquals(PdfCommand.Next, parsePdfCommand("Próxima página"))
        assertEquals(PdfCommand.Previous, parsePdfCommand("anterior"))
        assertEquals(PdfCommand.Listen, parsePdfCommand("Ouvir."))
        assertEquals(PdfCommand.Choose, parsePdfCommand("escolher PDF"))
        assertEquals(PdfCommand.Close, parsePdfCommand("voltar"))
        assertEquals(PdfCommand.GoTo(12), parsePdfCommand("ir para a página 12"))
        assertEquals(PdfCommand.GoTo(23), parsePdfCommand("página vinte e três"))
        listOf("", "bom dia", "página", "página azul", "página 1,5").forEach {
            assertNull(it, parsePdfCommand(it))
        }
    }
}
