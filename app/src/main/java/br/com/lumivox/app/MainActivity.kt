package br.com.lumivox.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.lumivox.app.core.accessibility.SpeechRecognitionController
import br.com.lumivox.app.core.accessibility.TextToSpeechController
import br.com.lumivox.app.feature.calculator.CalculatorFeedback
import br.com.lumivox.app.feature.calculator.CalculatorKey
import br.com.lumivox.app.feature.calculator.CalculatorScreen
import br.com.lumivox.app.feature.calculator.CalculatorViewModel
import br.com.lumivox.app.feature.home.FeatureAction
import br.com.lumivox.app.feature.home.HomeViewModel
import br.com.lumivox.app.feature.home.LumivoxHomeScreen
import br.com.lumivox.app.ui.theme.LumivoxTheme

class MainActivity : ComponentActivity() {

    private val viewModel: HomeViewModel by viewModels()
    private val calculator: CalculatorViewModel by viewModels()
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        textToSpeech = TextToSpeechController(this) {
            viewModel.showError(VOICE_UNAVAILABLE)
        }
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

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            LumivoxTheme(
                highContrast = uiState.highContrast,
                largeText = uiState.largeText
            ) {
                if (uiState.calculatorOpen) {
                    val calculatorState by calculator.uiState.collectAsStateWithLifecycle()

                    BackHandler(onBack = ::closeCalculator)
                    CalculatorScreen(
                        state = calculatorState,
                        description = remember(calculatorState) { calculator.describe() },
                        homeState = uiState,
                        onKey = ::handleCalculatorKey,
                        onMicClick = ::requestVoiceInput,
                        onBack = ::closeCalculator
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
        if (feature == FeatureAction.LISTEN_TEXT || viewModel.uiState.value.autoRead) {
            val spoken = textToSpeech.speak(message)
            if (!spoken && feature == FeatureAction.LISTEN_TEXT) {
                viewModel.showError(VOICE_UNAVAILABLE)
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
        val open = viewModel.uiState.value.calculatorOpen
        if (text.isBlank()) return open

        val command = text.trim().lowercase()
        if (open && command in setOf("voltar", "fechar", "sair", "menu")) {
            closeCalculator()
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

    private fun closeCalculator() {
        speechRecognition.cancel()
        val message = viewModel.closeCalculator()
        if (viewModel.uiState.value.autoRead) textToSpeech.speak(message)
    }

    override fun onStop() {
        // Ao girar a tela ou sair do app, evita que o estado "Ouvindo" fique preso.
        speechRecognition.cancel()
        super.onStop()
    }

    override fun onDestroy() {
        speechRecognition.destroy()
        textToSpeech.shutdown()
        super.onDestroy()
    }

    private companion object {
        const val VOICE_UNAVAILABLE =
            "Voz em português indisponível. Instale-a nas configurações de texto para fala do Android e reinicie o LUMIVOX."
    }
}
