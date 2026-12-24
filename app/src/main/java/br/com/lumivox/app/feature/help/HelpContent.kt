package br.com.lumivox.app.feature.help

import br.com.lumivox.app.feature.home.FeatureAction

/** Com [feature], o assunto explica um cartão da tela inicial. */
data class HelpTopic(
    val title: String,
    val text: String,
    val commands: List<String> = emptyList(),
    val feature: FeatureAction? = null,
    val canOpen: Boolean = feature != null
) {
    /** O que a voz lê. */
    val spoken: String = buildString {
        append(title).append(". ").append(text)
        if (commands.isNotEmpty()) {
            append(" Comandos de voz: ").append(commands.joinToString("; ")).append('.')
        }
    }
}

val helpTopics = listOf(
    HelpTopic(
        title = "Primeiros passos",
        text = "Toque em um cartão da tela inicial para abrir o recurso. Para usar a voz, toque " +
            "no microfone, espere aparecer a palavra ouvindo e fale. Tocar de novo no microfone " +
            "para a escuta. Na tela inicial, você também pode ditar uma conta.",
        commands = listOf("abrir calculadora", "ler PDF", "biblioteca", "ajuda")
    ),
    HelpTopic(
        title = "Ouvir texto",
        text = "Digite, cole ou dite um texto e toque em ouvir. O que você ditar entra no fim " +
            "do texto, a não ser que seja um dos comandos. Salvar guarda o texto na biblioteca. " +
            "Se limpar sem querer, toque em desfazer.",
        commands = listOf("ouvir", "salvar", "limpar", "desfazer", "voltar"),
        feature = FeatureAction.LISTEN_TEXT
    ),
    HelpTopic(
        title = "Ler PDF",
        text = "Toque em escolher PDF, escolha o arquivo no celular e toque em ouvir. A leitura " +
            "passa sozinha para a próxima página. PDFs digitalizados, feitos só de fotos das " +
            "páginas, não têm texto para ler.",
        commands = listOf("escolher PDF", "ouvir", "próxima", "anterior", "página 5", "voltar"),
        feature = FeatureAction.READ_PDF
    ),
    HelpTopic(
        title = "Braille",
        text = "Digite, cole ou dite um texto e veja a escrita em Braille na tela. Ouvir pontos " +
            "descreve os pontos de cada letra. Copiar leva o Braille para outro aplicativo.",
        commands = listOf("ouvir", "copiar", "salvar", "limpar", "desfazer", "voltar"),
        feature = FeatureAction.BRAILLE
    ),
    HelpTopic(
        title = "Calculadora falada",
        text = "Use as teclas ou toque no microfone e dite a conta. Para continuar a partir do " +
            "resultado, comece pela operação, como em mais cinco.",
        commands = listOf("doze mais oito", "mais cinco", "limpar", "voltar"),
        feature = FeatureAction.SPOKEN_CALCULATOR
    ),
    HelpTopic(
        title = "Biblioteca",
        text = "Guarda os textos e as descrições que você salvou. Toque em inserir para copiar " +
            "PDFs, fotos e outros arquivos do celular para cá. Cada item tem um número, que você " +
            "usa para escolher pela voz. Limpar apaga tudo, depois de confirmar. Os itens ficam " +
            "só neste celular: desinstalar o aplicativo apaga todos.",
        commands = listOf(
            "ouvir lista", "abrir 1", "ouvir 1", "braille 1", "apagar 1", "inserir", "limpar",
            "desfazer", "voltar"
        ),
        feature = FeatureAction.LIBRARY
    ),
    HelpTopic(
        title = "Descrever imagem",
        text = "Tire uma foto ou escolha uma da galeria e ouça a descrição dela. Salvar guarda a " +
            "descrição na biblioteca. Precisa de internet e de uma chave grátis do Gemini, que " +
            "você coloca nos ajustes. A foto é enviada ao Google, então não use fotos de " +
            "documentos nem fotos íntimas. A descrição é feita por inteligência artificial e " +
            "pode ter erros: não confie só nela para remédios, dinheiro ou segurança.",
        commands = listOf("tirar foto", "escolher foto", "ouvir", "salvar", "de novo", "voltar"),
        feature = FeatureAction.DESCRIBE_IMAGE
    ),
    HelpTopic(
        title = "Criar atividade",
        text = "Este recurso ainda não funciona. Ele virá em uma próxima versão.",
        feature = FeatureAction.CREATE_ACTIVITY,
        canOpen = false
    ),
    HelpTopic(
        title = "Ajustes",
        text = "Na tela inicial, toque na engrenagem para ligar ou desligar o alto contraste, a " +
            "fonte ampliada e a leitura automática, ou para colocar a chave do Gemini. Com a leitura automática desligada, o " +
            "aplicativo só fala quando você toca em um botão de ouvir."
    ),
    HelpTopic(
        title = "Problemas com a voz",
        text = "Se o aplicativo não ouvir você, autorize o microfone nas configurações do " +
            "Android. Se ele não falar, aumente o volume de mídia e instale a voz em português " +
            "nas configurações de texto para fala do Android."
    ),
    HelpTopic(
        title = "Usar esta ajuda",
        text = "Diga o nome de um assunto para ouvir a explicação. Diga abrir antes do nome de " +
            "um recurso para ir direto a ele.",
        commands = listOf("ouvir tudo", "braille", "abrir braille", "voltar")
    )
)

internal sealed interface HelpCommand {
    data object ListenAll : HelpCommand
    data object Close : HelpCommand
    data class Explain(val topic: HelpTopic) : HelpCommand
    data class Open(val feature: FeatureAction) : HelpCommand
}

/** [findFeature] reconhece o nome de um recurso, como na tela inicial. */
internal fun parseHelpCommand(
    spoken: String,
    findFeature: (String) -> FeatureAction?
): HelpCommand? {
    val command = spoken.trim().trimEnd('.', '!', '?').lowercase()
    when (command) {
        "ouvir", "ler", "ouvir tudo", "ler tudo" -> return HelpCommand.ListenAll
        "voltar", "fechar", "sair" -> return HelpCommand.Close
        "ajuda" -> return HelpCommand.Explain(helpTopics.last())
        "microfone", "voz" ->
            return HelpCommand.Explain(helpTopics.first { it.title == "Problemas com a voz" })
    }
    val name = command.removePrefix("abrir ")
    val topic = helpTopics.firstOrNull { it.title.lowercase() == name }
        ?: findFeature(command)?.let { feature -> helpTopics.firstOrNull { it.feature == feature } }
        ?: return null
    return if (name != command && topic.canOpen && topic.feature != null) {
        HelpCommand.Open(topic.feature)
    } else {
        HelpCommand.Explain(topic)
    }
}
