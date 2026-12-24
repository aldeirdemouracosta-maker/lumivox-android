package br.com.lumivox.app.feature.describe

internal enum class DescribeCommand { TAKE_PHOTO, CHOOSE_PHOTO, DESCRIBE, LISTEN, SAVE, CLOSE }

internal fun parseDescribeCommand(text: String): DescribeCommand? =
    when (text.trim().trimEnd('.', '!', '?').lowercase()) {
        "tirar foto", "tirar uma foto", "tirar outra foto", "câmera", "foto" ->
            DescribeCommand.TAKE_PHOTO
        "escolher foto", "escolher uma foto", "escolher outra foto", "escolher", "galeria" ->
            DescribeCommand.CHOOSE_PHOTO
        "descrever", "descrever de novo", "de novo", "tentar de novo" -> DescribeCommand.DESCRIBE
        "ouvir", "ler", "repetir" -> DescribeCommand.LISTEN
        "salvar", "salvar descrição" -> DescribeCommand.SAVE
        "voltar", "fechar", "sair" -> DescribeCommand.CLOSE
        else -> null
    }
