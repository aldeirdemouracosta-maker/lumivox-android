package br.com.lumivox.app.feature.braille

import br.com.lumivox.app.feature.reader.ReaderViewModel

/** Mesmo comportamento de edição de "Ouvir texto", com um texto próprio e mais curto. */
class BrailleViewModel : ReaderViewModel(maxLength = 5_000)
