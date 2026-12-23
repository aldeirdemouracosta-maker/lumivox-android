package br.com.lumivox.app.feature.braille

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.lumivox.app.feature.home.HomeUiState
import br.com.lumivox.app.feature.home.LumivoxBackground
import br.com.lumivox.app.ui.components.ListenButton
import br.com.lumivox.app.ui.components.ToolButton
import br.com.lumivox.app.ui.components.ToolTextField
import br.com.lumivox.app.ui.components.ToolTopBar
import br.com.lumivox.app.ui.components.VoiceRow

@Composable
fun BrailleScreen(
    text: String,
    isReading: Boolean,
    canUndoClear: Boolean,
    homeState: HomeUiState,
    onTextChange: (String) -> Unit,
    onListenClick: () -> Unit,
    onPasteClick: () -> Unit,
    onClearClick: () -> Unit,
    onCopyClick: () -> Unit,
    onSaveClick: () -> Unit,
    onMicClick: () -> Unit,
    onBack: () -> Unit
) {
    val landscape =
        LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val braille = remember(text) { BrailleTranslator.translate(text) }

    LumivoxBackground {
        Surface(
            color = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground
        ) {
            BoxWithConstraints(
                Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                // Com o teclado aberto ficam só o texto e o Braille, que muda a cada letra.
                val short = maxHeight < if (landscape) 260.dp else 420.dp

                if (landscape) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            if (!short) ToolTopBar("BRAILLE", onBack)
                            InputField(text, onTextChange, Modifier.weight(1f))
                        }
                        Column(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            BrailleResult(braille, homeState.largeText, Modifier.weight(1f))
                            if (!short) {
                                Controls(
                                    isReading, canUndoClear, onListenClick,
                                    onPasteClick, onClearClick, onCopyClick, onSaveClick
                                )
                                VoiceRow(homeState, onMicClick)
                            }
                        }
                    }
                } else {
                    Column {
                        ToolTopBar("BRAILLE", onBack)
                        InputField(text, onTextChange, Modifier.weight(0.8f))
                        Spacer(Modifier.size(8.dp))
                        BrailleResult(braille, homeState.largeText, Modifier.weight(1f))
                        if (!short) {
                            Controls(
                                isReading, canUndoClear, onListenClick,
                                onPasteClick, onClearClick, onCopyClick, onSaveClick
                            )
                            VoiceRow(homeState, onMicClick)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InputField(text: String, onTextChange: (String) -> Unit, modifier: Modifier) {
    ToolTextField(
        text = text,
        label = "Texto para converter",
        onTextChange = onTextChange,
        modifier = modifier
    )
}

@Composable
private fun BrailleResult(braille: BrailleText, largeText: Boolean, modifier: Modifier) {
    val missing = braille.unsupported.joinToString(" ")
    val description = when {
        braille.cellCount == 0 -> "Resultado em Braille vazio."
        else -> "Resultado em Braille com ${braille.cellCount} celas. " +
            "Toque em ouvir pontos para a descrição."
    } + if (missing.isEmpty()) "" else " Sem conversão: $missing"

    Surface(
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = description }
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            if (missing.isNotEmpty()) {
                Text(
                    text = "Sem conversão: $missing",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
            if (braille.cellCount == 0) {
                Text("O Braille aparece aqui.", style = MaterialTheme.typography.bodyLarge)
            } else {
                Text(
                    text = braille.cells,
                    fontSize = if (largeText) 42.sp else 34.sp,
                    lineHeight = if (largeText) 54.sp else 44.sp,
                    letterSpacing = 2.sp
                )
            }
        }
    }
}

@Composable
private fun Controls(
    isReading: Boolean,
    canUndoClear: Boolean,
    onListenClick: () -> Unit,
    onPasteClick: () -> Unit,
    onClearClick: () -> Unit,
    onCopyClick: () -> Unit,
    onSaveClick: () -> Unit
) {
    Column(
        modifier = Modifier.padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ToolButton("COLAR", onPasteClick, Modifier.weight(1f))
            ToolButton(if (canUndoClear) "DESFAZER" else "LIMPAR", onClearClick, Modifier.weight(1f))
            ToolButton("COPIAR", onCopyClick, Modifier.weight(1f))
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.weight(2f)) {
                ListenButton(isReading, onListenClick, label = "OUVIR PONTOS")
            }
            ToolButton("SALVAR", onSaveClick, Modifier.weight(1f))
        }
    }
}
