package br.com.lumivox.app.feature.help

import br.com.lumivox.app.feature.calculator.SpokenMath
import br.com.lumivox.app.feature.describe.parseDescribeCommand
import br.com.lumivox.app.feature.home.FeatureAction
import br.com.lumivox.app.feature.home.HomeViewModel
import br.com.lumivox.app.feature.library.parseLibraryCommand
import br.com.lumivox.app.feature.pdf.parsePdfCommand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HelpTest {

    private val home = HomeViewModel()

    private fun topic(title: String) = helpTopics.first { it.title == title }

    private fun parse(text: String) = parseHelpCommand(text, home::resolveVoiceCommand)

    @Test
    fun `explica todos os cartoes com o mesmo nome da tela inicial`() {
        (FeatureAction.entries - FeatureAction.HELP).forEach { feature ->
            assertEquals(feature.title, helpTopics.single { it.feature == feature }.title)
        }
    }

    @Test
    fun `so oferece abrir o que ja funciona`() {
        helpTopics.filter { it.feature != null }.forEach { topic ->
            home.selectFeature(topic.feature!!)
            assertEquals(topic.title, home.uiState.value.openTool != null, topic.canOpen)
        }
    }

    @Test
    fun `os comandos ensinados existem`() {
        topic("Primeiros passos").commands.forEach {
            assertNotNull(it, home.resolveVoiceCommand(it))
        }
        topic("Ler PDF").commands.forEach { assertNotNull(it, parsePdfCommand(it)) }
        topic("Biblioteca").commands.forEach { assertNotNull(it, parseLibraryCommand(it)) }
        topic("Descrever imagem").commands.forEach { assertNotNull(it, parseDescribeCommand(it)) }
        topic("Usar esta ajuda").commands.forEach { assertNotNull(it, parse(it)) }
        assertEquals("12+8", SpokenMath.parse("doze mais oito"))
        assertEquals("20+5", SpokenMath.parse("mais cinco", previousResult = "20"))
    }

    @Test
    fun `entende comandos de voz`() {
        assertEquals(HelpCommand.ListenAll, parse("Ouvir tudo."))
        assertEquals(HelpCommand.Close, parse("voltar"))
        assertEquals(HelpCommand.Explain(topic("Ouvir texto")), parse("ouvir texto"))
        assertEquals(HelpCommand.Explain(topic("Ajustes")), parse("ajustes"))
        assertEquals(HelpCommand.Explain(topic("Biblioteca")), parse("como uso a biblioteca"))
        assertEquals(HelpCommand.Open(FeatureAction.BRAILLE), parse("abrir Braille"))
        assertEquals(
            HelpCommand.Open(FeatureAction.SPOKEN_CALCULATOR),
            parse("abrir a calculadora")
        )
        assertEquals(HelpCommand.Explain(topic("Criar atividade")), parse("abrir criar atividade"))
        assertNull(parse("bom dia"))
        assertNull(parse(""))
    }

    @Test
    fun `leitura inclui os comandos`() {
        val spoken = topic("Calculadora falada").spoken
        assertTrue(spoken, spoken.startsWith("Calculadora falada. Use as teclas"))
        assertTrue(spoken, spoken.endsWith("Comandos de voz: doze mais oito; mais cinco; limpar; voltar."))
    }

    @Test
    fun `marca o assunto em leitura`() {
        val viewModel = HelpViewModel()
        viewModel.onReadingStarted(listOf(topic("Braille")))
        viewModel.onReadingChanged(true)
        assertEquals(listOf(topic("Braille")), viewModel.reading)

        viewModel.onReadingChanged(false)
        assertTrue(viewModel.reading.isEmpty())
    }
}
