package br.com.lumivox.app.feature.reader

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.com.lumivox.app.feature.home.HomeUiState
import br.com.lumivox.app.feature.home.LumivoxBackground
import br.com.lumivox.app.ui.components.ToolTopBar
import br.com.lumivox.app.ui.components.VoiceRow
import br.com.lumivox.app.ui.theme.FocusYellow

@Composable
fun ReaderScreen(
    text: String,
    isReading: Boolean,
    canUndoClear: Boolean,
    homeState: HomeUiState,
    onTextChange: (String) -> Unit,
    onListenClick: () -> Unit,
    onPasteClick: () -> Unit,
    onClearClick: () -> Unit,
    onMicClick: () -> Unit,
    onBack: () -> Unit
) {
    // A orientação não muda com o teclado aberto. Se o layout dependesse da altura livre,
    // o campo seria recriado ao receber foco e o teclado fecharia.
    val landscape =
        LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val focusManager = LocalFocusManager.current
    val listen = {
        focusManager.clearFocus()
        onListenClick()
    }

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
                // Com o teclado aberto sobra pouca altura: ficam só o campo e o botão de ouvir.
                val short = maxHeight < if (landscape) 200.dp else 420.dp

                if (landscape) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(
                            Modifier
                                .weight(0.58f)
                                .fillMaxHeight()
                        ) {
                            if (!short) ToolTopBar("OUVIR TEXTO", onBack)
                            ReaderField(text, onTextChange, Modifier.weight(1f))
                        }
                        Column(
                            modifier = Modifier
                                .weight(0.42f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.Center
                        ) {
                            ListenButton(isReading, listen)
                            Spacer(Modifier.size(8.dp))
                            EditButtons(canUndoClear, onPasteClick, onClearClick)
                            VoiceRow(homeState, onMicClick)
                        }
                    }
                } else {
                    Column {
                        ToolTopBar("OUVIR TEXTO", onBack)
                        ReaderField(text, onTextChange, Modifier.weight(1f))
                        Spacer(Modifier.size(8.dp))
                        if (!short) {
                            EditButtons(canUndoClear, onPasteClick, onClearClick)
                            Spacer(Modifier.size(8.dp))
                        }
                        ListenButton(isReading, listen)
                        if (!short) VoiceRow(homeState, onMicClick)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderField(
    text: String,
    onTextChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = text,
        onValueChange = onTextChange,
        label = { Text("Texto para ouvir") },
        placeholder = { Text("Digite, cole ou dite um texto") },
        textStyle = MaterialTheme.typography.bodyLarge,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
private fun ListenButton(isReading: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isReading) FocusYellow else colors.primary,
            contentColor = if (isReading) Color.Black else colors.onPrimary
        ),
        border = BorderStroke(1.dp, colors.outline),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
    ) {
        Icon(
            if (isReading) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
            contentDescription = null,
            modifier = Modifier.size(32.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = if (isReading) "PARAR" else "OUVIR",
            style = MaterialTheme.typography.titleLarge
        )
    }
}

@Composable
private fun EditButtons(
    canUndoClear: Boolean,
    onPasteClick: () -> Unit,
    onClearClick: () -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        EditButton("COLAR", onPasteClick, Modifier.weight(1f))
        EditButton(if (canUndoClear) "DESFAZER" else "LIMPAR", onClearClick, Modifier.weight(1f))
    }
}

@Composable
private fun EditButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
        modifier = modifier.heightIn(min = 56.dp)
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
}
