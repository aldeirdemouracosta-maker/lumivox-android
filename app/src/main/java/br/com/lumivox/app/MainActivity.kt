package br.com.lumivox.app

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import br.com.lumivox.app.core.accessibility.SpeechRecognitionController
import br.com.lumivox.app.core.accessibility.TextToSpeechController
import br.com.lumivox.app.feature.braille.BrailleScreen
import br.com.lumivox.app.feature.braille.BrailleTranslator
import br.com.lumivox.app.feature.braille.BrailleViewModel
import br.com.lumivox.app.feature.calculator.CalculatorFeedback
import br.com.lumivox.app.feature.calculator.CalculatorKey
import br.com.lumivox.app.feature.calculator.CalculatorScreen
import br.com.lumivox.app.feature.calculator.CalculatorViewModel
import br.com.lumivox.app.feature.help.HelpCommand
import br.com.lumivox.app.feature.help.HelpScreen
import br.com.lumivox.app.feature.help.HelpTopic
import br.com.lumivox.app.feature.help.HelpViewModel
import br.com.lumivox.app.feature.help.helpTopics
import br.com.lumivox.app.feature.help.parseHelpCommand
import br.com.lumivox.app.feature.home.FeatureAction
import br.com.lumivox.app.feature.home.HomeViewModel
import br.com.lumivox.app.feature.home.LumivoxHomeScreen
import br.com.lumivox.app.feature.library.Library
import br.com.lumivox.app.feature.library.LibraryCommand
import br.com.lumivox.app.feature.library.LibraryScreen
import br.com.lumivox.app.feature.library.LibraryViewModel
import br.com.lumivox.app.feature.library.SaveResult
import br.com.lumivox.app.feature.library.SavedText
import br.com.lumivox.app.feature.library.parseLibraryCommand
import br.com.lumivox.app.feature.pdf.PdfCommand
import br.com.lumivox.app.feature.pdf.PdfEvent
import br.com.lumivox.app.feature.pdf.PdfScreen
import br.com.lumivox.app.feature.pdf.PdfViewModel
import br.com.lumivox.app.feature.pdf.parsePdfCommand
import br.com.lumivox.app.feature.reader.ReaderScreen
import br.com.lumivox.app.feature.reader.ReaderViewModel
import br.com.lumivox.app.ui.theme.LumivoxTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: HomeViewModel by viewModels()
    private val calculator: CalculatorViewModel by viewModels()
    private val reader: ReaderViewModel by viewModels()
    private val pdf: PdfViewModel by viewModels()
    private val braille: BrailleViewModel by viewModels()
    private val library: LibraryViewModel by viewModels()
    private val help: HelpViewModel by viewModels()

    /** Texto em edição na ferramenta aberta. */
    private val textTool: ReaderViewModel
        get() = if (viewModel.uiState.value.openTool == FeatureAction.BRAILLE) braille else reader

    private lateinit var textToSpeech: TextToSpeechController
    private lateinit var speechRecognition: SpeechRecognitionController

    private val audioPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            toggleListening()
        } else {
            val message = "Permissão do microfone negada. Autorize o acesso nas configurações do Android."
            viewModel.onSpeechError(message)
            textToSpeech.speak(message)
        }
    }

    private val pdfPicker = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.showProcessing("Abrindo o PDF. Aguarde.")
            pdf.open(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // O app é sempre escuro, então o relógio e a bateria precisam ser claros.
        val darkBar = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = darkBar, navigationBarStyle = darkBar)

        textToSpeech = TextToSpeechController(
            context = this,
            listener = object : TextToSpeechController.Listener {
                override fun onUnavailable() {
                    viewModel.showError(VOICE_UNAVAILABLE)
                }

                override fun onReadingChanged(reading: Boolean) {
                    reader.onReadingChanged(reading)
                    pdf.onReadingChanged(reading)
                    braille.onReadingChanged(reading)
                    library.onReadingChanged(reading)
                    help.onReadingChanged(reading)
                }

                override fun onReadingFinished() {
                    if (viewModel.uiState.value.openTool == FeatureAction.READ_PDF) {
                        pdf.continueReading()
                    } else {
                        viewModel.showMessage("Leitura concluída.")
                    }
                }
            }
        )
        speechRecognition = SpeechRecognitionController(
            context = this,
            listener = object : SpeechRecognitionController.Listener {
                override fun onPreparing() {
                    viewModel.showProcessing("Preparando o microfone. Aguarde.")
                }

                override fun onProcessing() {
                    viewModel.showProcessing("Processando sua fala.")
                }

                override fun onListeningStarted() {
                    viewModel.beginListening()
                }

                override fun onListeningFinished() {
                    viewModel.endListening()
                }

                override fun onResult(text: String) {
                    viewModel.onSpeechResult(text)
                    val tool = viewModel.uiState.value.openTool
                    if (tool == FeatureAction.LISTEN_TEXT || tool == FeatureAction.BRAILLE) {
                        handleReaderSpeech(text.trim())
                        return
                    }
                    if (tool == FeatureAction.LIBRARY) {
                        handleLibrarySpeech(text)
                        return
                    }
                    if (tool == FeatureAction.HELP) {
                        handleHelpSpeech(text)
                        return
                    }
                    if (tool == FeatureAction.READ_PDF) {
                        handlePdfSpeech(text)
                        return
                    }
                    if (handleCalculatorSpeech(text)) return

                    val feature = viewModel.resolveVoiceCommand(text)
                    if (feature != null) {
                        handleFeature(feature)
                    } else if (viewModel.uiState.value.autoRead && text.isNotBlank()) {
                        textToSpeech.speak("Você disse: $text")
                    }
                }

                override fun onError(message: String) {
                    viewModel.onSpeechError(message)
                    if (viewModel.uiState.value.autoRead) {
                        textToSpeech.speak(message)
                    }
                }
            }
        )

        // Sem depender da tela visível, para a leitura seguir com o celular bloqueado.
        lifecycleScope.launch { pdf.events.collect { handlePdfEvent(it) } }

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            LumivoxTheme(
                highContrast = uiState.highContrast,
                largeText = uiState.largeText
            ) {
                BackHandler(enabled = uiState.openTool != null, onBack = ::closeTool)

                if (uiState.openTool == FeatureAction.LISTEN_TEXT) {
                    ReaderScreen(
                        text = reader.text,
                        isReading = reader.isReading,
                        canUndoClear = reader.canUndoClear,
                        homeState = uiState,
                        onTextChange = { value ->
                            if (!reader.updateText(value)) inform(reader.cutMessage, isError = true)
                        },
                        onListenClick = ::toggleReading,
                        onPasteClick = ::pasteText,
                        onClearClick = ::clearText,
                        onSaveClick = ::saveText,
                        onMicClick = ::requestVoiceInput,
                        onBack = ::closeTool
                    )
                } else if (uiState.openTool == FeatureAction.BRAILLE) {
                    BrailleScreen(
                        text = braille.text,
                        isReading = braille.isReading,
                        canUndoClear = braille.canUndoClear,
                        homeState = uiState,
                        onTextChange = { value ->
                            if (!braille.updateText(value)) inform(braille.cutMessage, isError = true)
                        },
                        onListenClick = ::toggleReading,
                        onPasteClick = ::pasteText,
                        onClearClick = ::clearText,
                        onCopyClick = ::copyBraille,
                        onSaveClick = ::saveText,
                        onMicClick = ::requestVoiceInput,
                        onBack = ::closeTool
                    )
                } else if (uiState.openTool == FeatureAction.LIBRARY) {
                    LibraryScreen(
                        items = library.library.items,
                        canUndoDelete = library.library.canUndoDelete,
                        isReading = library.isReading,
                        homeState = uiState,
                        onOpenClick = { openSaved(it, FeatureAction.LISTEN_TEXT) },
                        onBrailleClick = { openSaved(it, FeatureAction.BRAILLE) },
                        onDeleteClick = ::deleteSaved,
                        onUndoClick = ::undoDelete,
                        onListenClick = ::toggleLibraryReading,
                        onMicClick = ::requestVoiceInput,
                        onBack = ::closeTool
                    )
                } else if (uiState.openTool == FeatureAction.HELP) {
                    HelpScreen(
                        reading = help.reading,
                        homeState = uiState,
                        onListenClick = ::toggleHelpReading,
                        onOpenClick = ::openFromHelp,
                        onMicClick = ::requestVoiceInput,
                        onBack = ::closeTool
                    )
                } else if (uiState.openTool == FeatureAction.READ_PDF) {
                    val pdfState by pdf.uiState.collectAsStateWithLifecycle()

                    PdfScreen(
                        state = pdfState,
                        homeState = uiState,
                        onChooseClick = ::choosePdf,
                        onListenClick = ::togglePdfReading,
                        onPreviousClick = { changePdfPage(-1) },
                        onNextClick = { changePdfPage(1) },
                        onMicClick = ::requestVoiceInput,
                        onBack = ::closeTool
                    )
                } else if (uiState.openTool == FeatureAction.SPOKEN_CALCULATOR) {
                    val calculatorState by calculator.uiState.collectAsStateWithLifecycle()

                    CalculatorScreen(
                        state = calculatorState,
                        description = remember(calculatorState) { calculator.describe() },
                        homeState = uiState,
                        onKey = ::handleCalculatorKey,
                        onMicClick = ::requestVoiceInput,
                        onBack = ::closeTool
                    )
                } else LumivoxHomeScreen(
                    uiState = uiState,
                    onMicClick = ::requestVoiceInput,
                    onFeatureClick = { feature -> handleFeature(feature) },
                    onSpeakStatus = ::speakStatus,
                    onMenuClick = {
                        speechRecognition.cancel()
                        val message = "Menu principal. Escolha um dos recursos disponíveis na tela."
                        viewModel.showMessage(message)
                        if (uiState.autoRead) textToSpeech.speak(message)
                    },
                    onHighContrastChange = { enabled ->
                        speechRecognition.cancel()
                        viewModel.setHighContrast(enabled)
                        if (uiState.autoRead) {
                            textToSpeech.speak(
                                if (enabled) "Alto contraste ativado" else "Alto contraste desativado"
                            )
                        }
                    },
                    onLargeTextChange = { enabled ->
                        speechRecognition.cancel()
                        viewModel.setLargeText(enabled)
                        if (uiState.autoRead) {
                            textToSpeech.speak(
                                if (enabled) "Fonte ampliada ativada" else "Fonte ampliada desativada"
                            )
                        }
                    },
                    onAutoReadChange = { enabled ->
                        speechRecognition.cancel()
                        viewModel.setAutoRead(enabled)
                        if (enabled) textToSpeech.speak("Leitura automática ativada")
                    }
                )
            }
        }

        // Não repete a saudação quando a tela é girada.
        if (savedInstanceState == null) {
            textToSpeech.speak("Bem-vindo ao LUMIVOX, seu assistente acessível.")
        }
    }

    private fun toggleListening() {
        // O microfone não deve captar a fala do próprio aplicativo.
        pdf.cancelAdvance()
        textToSpeech.stop()
        speechRecognition.toggle()
    }

    private fun speakStatus() {
        speechRecognition.cancel()
        if (!textToSpeech.speak(viewModel.uiState.value.statusMessage)) {
            viewModel.showError(VOICE_UNAVAILABLE)
        }
    }

    private fun requestVoiceInput() {
        val permissionGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (permissionGranted) {
            toggleListening()
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun handleFeature(feature: FeatureAction) {
        speechRecognition.cancel()
        val message = viewModel.selectFeature(feature)
        if (feature == FeatureAction.LIBRARY) {
            inform("$message ${library.library.summary()}")
            return
        }
        if (viewModel.uiState.value.autoRead) textToSpeech.speak(message)
    }

    /** Mostra um aviso e o fala quando a leitura automática está ligada. */
    private fun inform(message: String, isError: Boolean = false) {
        if (isError) viewModel.showError(message) else viewModel.showMessage(message)
        if (viewModel.uiState.value.autoRead) textToSpeech.speak(message)
    }

    private fun toggleReading() {
        speechRecognition.cancel()
        when {
            textTool.isReading -> {
                textToSpeech.stop()
                viewModel.showMessage("Leitura parada.")
            }
            textTool.text.isBlank() -> inform("Digite, cole ou dite um texto primeiro.", isError = true)
            textToSpeech.read(textToRead()) -> viewModel.showMessage(
                if (textTool === braille) "Lendo os pontos." else "Lendo o texto."
            )
            else -> viewModel.showError(VOICE_UNAVAILABLE)
        }
    }

    private fun textToRead(): String = if (textTool === braille) {
        BrailleTranslator.translate(braille.text).describe().ifEmpty {
            "Nenhum caractere deste texto pode ser convertido."
        }
    } else {
        reader.text
    }

    private fun copyBraille() {
        speechRecognition.cancel()
        val cells = BrailleTranslator.translate(braille.text).cells
        if (cells.isBlank()) {
            inform("Não há Braille para copiar.", isError = true)
            return
        }
        getSystemService(ClipboardManager::class.java)
            ?.setPrimaryClip(ClipData.newPlainText("Braille", cells))
        inform("Braille copiado.")
    }

    private fun saveText() {
        speechRecognition.cancel()
        when (library.library.save(textTool.text)) {
            SaveResult.SAVED -> inform("Texto salvo na biblioteca.")
            SaveResult.ALREADY_SAVED -> inform("Este texto já está na biblioteca.")
            SaveResult.EMPTY -> inform("Digite, cole ou dite um texto primeiro.", isError = true)
            SaveResult.FULL -> inform(LIBRARY_FULL, isError = true)
            SaveResult.FAILED -> inform(SAVE_FAILED, isError = true)
        }
    }

    /** Retorna false quando o texto não foi aberto, para não perder o que estava em edição. */
    private fun openSaved(item: SavedText, tool: FeatureAction, announce: Boolean = true): Boolean {
        speechRecognition.cancel()
        textToSpeech.stop()
        val target = if (tool == FeatureAction.BRAILLE) braille else reader
        val hadUnsavedText = target.text.isNotBlank() && !library.library.keeps(target.text)
        if (hadUnsavedText) {
            val result = library.library.save(target.text)
            if (result != SaveResult.SAVED) {
                inform(if (result == SaveResult.FULL) LIBRARY_FULL else SAVE_FAILED, isError = true)
                return false
            }
        }
        val complete = target.updateText(item.text)
        library.library.forgetDeleted()
        viewModel.selectFeature(tool)
        val opened = "Texto aberto: ${item.title}"
        when {
            !complete -> inform("$opened. ${target.cutMessage}", isError = true)
            hadUnsavedText && announce ->
                inform("$opened. O texto que estava em edição foi salvo na biblioteca.")
            announce -> inform(opened)
        }
        return true
    }

    private fun deleteSaved(item: SavedText) {
        speechRecognition.cancel()
        textToSpeech.stop()
        if (library.library.delete(item)) {
            inform("Texto apagado: ${item.title}. Para recuperar, toque em desfazer.")
        } else {
            inform("Não foi possível apagar o texto.", isError = true)
        }
    }

    private fun undoDelete() {
        speechRecognition.cancel()
        textToSpeech.stop()
        when {
            !library.library.canUndoDelete -> inform("Não há nada para desfazer.")
            library.library.undoDelete() -> inform("Texto recuperado.")
            else -> inform(SAVE_FAILED, isError = true)
        }
    }

    private fun toggleLibraryReading() {
        speechRecognition.cancel()
        when {
            library.isReading -> {
                textToSpeech.stop()
                viewModel.showMessage("Leitura parada.")
            }
            library.library.items.isEmpty() -> inform(library.library.summary())
            textToSpeech.read(library.library.describe()) -> viewModel.showMessage("Lendo a lista.")
            else -> viewModel.showError(VOICE_UNAVAILABLE)
        }
    }

    private fun handleLibrarySpeech(spoken: String) {
        if (spoken.isBlank()) return
        when (val command = parseLibraryCommand(spoken)) {
            LibraryCommand.List -> toggleLibraryReading()
            LibraryCommand.Undo -> undoDelete()
            LibraryCommand.Close -> closeTool()
            is LibraryCommand.Open ->
                savedText(command.number)?.let { openSaved(it, FeatureAction.LISTEN_TEXT) }
            is LibraryCommand.Listen -> savedText(command.number)?.let {
                if (openSaved(it, FeatureAction.LISTEN_TEXT, announce = false)) toggleReading()
            }
            is LibraryCommand.Braille ->
                savedText(command.number)?.let { openSaved(it, FeatureAction.BRAILLE) }
            is LibraryCommand.Delete -> savedText(command.number)?.let(::deleteSaved)
            null -> inform(
                "Não entendi. Diga, por exemplo, ouvir lista, abrir 1 ou apagar 1.",
                isError = true
            )
        }
    }

    private fun savedText(number: Int): SavedText? {
        val item = library.library.items.getOrNull(number - 1)
        if (item == null) inform("Não há o texto $number. ${library.library.summary()}", isError = true)
        return item
    }

    /** Tocar no assunto que está sendo lido para a leitura; em outro, troca o assunto. */
    private fun toggleHelpReading(topics: List<HelpTopic>) {
        speechRecognition.cancel()
        when {
            help.reading == topics -> {
                textToSpeech.stop()
                viewModel.showMessage("Leitura parada.")
            }
            textToSpeech.read(topics.joinToString("\n") { it.spoken }) -> {
                help.onReadingStarted(topics)
                val subject = topics.singleOrNull()?.title ?: "toda a ajuda"
                viewModel.showMessage("Lendo: $subject.")
            }
            else -> viewModel.showError(VOICE_UNAVAILABLE)
        }
    }

    private fun openFromHelp(feature: FeatureAction) {
        textToSpeech.stop()
        handleFeature(feature)
    }

    private fun handleHelpSpeech(spoken: String) {
        if (spoken.isBlank()) return
        when (val command = parseHelpCommand(spoken, viewModel::resolveVoiceCommand)) {
            HelpCommand.ListenAll -> toggleHelpReading(helpTopics)
            HelpCommand.Close -> closeTool()
            is HelpCommand.Explain -> toggleHelpReading(listOf(command.topic))
            is HelpCommand.Open -> openFromHelp(command.feature)
            null -> inform(
                "Não entendi. Diga o nome de um recurso, como Braille, ou ouvir tudo.",
                isError = true
            )
        }
    }

    private fun choosePdf() {
        speechRecognition.cancel()
        pdf.cancelAdvance()
        textToSpeech.stop()
        try {
            pdfPicker.launch(arrayOf("application/pdf"))
        } catch (error: ActivityNotFoundException) {
            inform("Este aparelho não tem um seletor de arquivos.", isError = true)
        }
    }

    private fun togglePdfReading() {
        speechRecognition.cancel()
        val state = pdf.uiState.value
        when {
            state.isActive -> {
                pdf.cancelAdvance()
                textToSpeech.stop()
                viewModel.showMessage("Leitura parada.")
            }
            state.isLoading -> viewModel.showProcessing("Abrindo o PDF. Aguarde.")
            state.name == null -> inform("Escolha um PDF primeiro.", isError = true)
            state.text.isBlank() -> pdf.continueReading()
            else -> readPdfPage(state.text)
        }
    }

    /** Se já estava lendo, continua a leitura na nova página. */
    private fun changePdfPage(step: Int) {
        speechRecognition.cancel()
        val state = pdf.uiState.value
        val wasReading = state.isActive
        textToSpeech.stop()
        pdf.goTo(state.pageIndex + step, read = wasReading)
    }

    private fun readPdfPage(text: String) {
        if (textToSpeech.read(text)) {
            viewModel.showMessage("Lendo a página ${pdf.uiState.value.pageIndex + 1}.")
        } else {
            pdf.cancelAdvance()
            viewModel.showError(VOICE_UNAVAILABLE)
        }
    }

    private fun handlePdfEvent(event: PdfEvent) {
        val open = viewModel.uiState.value.openTool == FeatureAction.READ_PDF
        when (event) {
            is PdfEvent.Announce -> if (open) inform(event.message, event.isError)
            // Ignora a página se a leitura foi parada enquanto ela carregava.
            is PdfEvent.ReadPage ->
                if (open && pdf.uiState.value.isAdvancing) readPdfPage(event.text)
        }
    }

    private fun handlePdfSpeech(spoken: String) {
        if (spoken.isBlank()) return
        val page = pdf.uiState.value.pageIndex
        when (val command = parsePdfCommand(spoken)) {
            PdfCommand.Listen -> togglePdfReading()
            PdfCommand.Next -> pdf.goTo(page + 1, read = true)
            PdfCommand.Previous -> pdf.goTo(page - 1, read = true)
            PdfCommand.Choose -> choosePdf()
            PdfCommand.Close -> closeTool()
            is PdfCommand.GoTo -> pdf.goTo(command.page - 1, read = true)
            null -> inform(
                "Não entendi. Diga ouvir, próxima, anterior ou o número da página.",
                isError = true
            )
        }
    }

    private fun pasteText() {
        speechRecognition.cancel()
        val copied = getSystemService(ClipboardManager::class.java)
            ?.primaryClip
            ?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)
            ?.text
            ?.toString()
        when {
            copied.isNullOrBlank() -> inform("Não há texto copiado para colar.", isError = true)
            textTool.append(copied, separator = "\n") -> inform("Texto colado.")
            else -> inform(textTool.cutMessage, isError = true)
        }
    }

    private fun clearText() {
        speechRecognition.cancel()
        textToSpeech.stop()
        inform(textTool.clearOrUndo())
    }

    /** Em "Ouvir texto" e "Braille", só frases exatas são comandos; o resto entra no texto. */
    private fun handleReaderSpeech(spoken: String) {
        if (textTool === braille && spoken.lowercase() == "copiar") {
            copyBraille()
            return
        }
        when (spoken.lowercase()) {
            "" -> Unit
            "voltar", "fechar" -> closeTool()
            "ouvir", "ler", "ler texto" -> toggleReading()
            "salvar", "salvar texto" -> saveText()
            "limpar", "apagar tudo" ->
                if (textTool.text.isNotEmpty()) clearText() else inform("Não há texto para limpar.")
            "desfazer" ->
                if (textTool.canUndoClear) clearText() else inform("Não há nada para desfazer.")
            else -> if (textTool.append(spoken)) {
                inform("Texto adicionado: $spoken")
            } else {
                inform(textTool.cutMessage, isError = true)
            }
        }
    }

    private fun handleCalculatorKey(key: CalculatorKey) {
        speechRecognition.cancel()
        // O botão de ouvir fala mesmo com a leitura automática desligada.
        announce(calculator.press(key), always = key == CalculatorKey.LISTEN)
    }

    private fun announce(feedback: CalculatorFeedback, always: Boolean = false) {
        when {
            feedback.isError -> viewModel.showError(feedback.message)
            feedback.important -> viewModel.showMessage(feedback.message)
        }
        if (always || viewModel.uiState.value.autoRead) {
            if (!textToSpeech.speak(feedback.message) && always) {
                viewModel.showError(VOICE_UNAVAILABLE)
            }
        }
    }

    /** Retorna true quando a fala já foi tratada pela calculadora. */
    private fun handleCalculatorSpeech(text: String): Boolean {
        val open = viewModel.uiState.value.openTool == FeatureAction.SPOKEN_CALCULATOR
        if (text.isBlank()) return open

        val command = text.trim().lowercase()
        if (open && command in setOf("voltar", "fechar", "sair", "menu")) {
            closeTool()
            return true
        }
        if (open && command in setOf("limpar", "apagar tudo", "nova conta")) {
            announce(calculator.clear())
            return true
        }

        // Uma conta também pode ser ditada direto na tela inicial.
        val feedback = calculator.calculateSpoken(text, continueResult = open)
        if (feedback != null) {
            if (!open) viewModel.selectFeature(FeatureAction.SPOKEN_CALCULATOR)
            announce(feedback)
            return true
        }
        if (!open || viewModel.resolveVoiceCommand(text) != null) return false

        announce(
            CalculatorFeedback(
                "Não entendi a conta. Diga, por exemplo, doze mais oito.",
                important = true,
                isError = true
            )
        )
        return true
    }

    private fun closeTool() {
        speechRecognition.cancel()
        pdf.cancelAdvance()
        library.library.forgetDeleted()
        textToSpeech.stop()
        val message = viewModel.closeTool()
        if (viewModel.uiState.value.autoRead) textToSpeech.speak(message)
    }

    override fun onStop() {
        // Ao sair do app, evita que o estado "Ouvindo" fique preso.
        speechRecognition.cancel()
        super.onStop()
    }

    override fun onDestroy() {
        speechRecognition.destroy()
        textToSpeech.shutdown()
        super.onDestroy()
    }

    private companion object {
        const val LIBRARY_FULL =
            "A biblioteca está cheia, com ${Library.MAX_ITEMS} textos. Apague algum para salvar outro."
        const val SAVE_FAILED =
            "Não foi possível salvar o texto. Verifique o espaço livre do celular."
        const val VOICE_UNAVAILABLE =
            "Voz em português indisponível. Instale-a nas configurações de texto para fala do Android e reinicie o LUMIVOX."
    }
}
