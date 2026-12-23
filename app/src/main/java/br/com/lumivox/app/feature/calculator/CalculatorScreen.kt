package br.com.lumivox.app.feature.calculator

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.lumivox.app.feature.home.HomeUiState
import br.com.lumivox.app.feature.home.LumivoxBackground
import br.com.lumivox.app.feature.home.MicActionButton
import br.com.lumivox.app.feature.home.StatusStrip

private val keyRows = listOf(
    listOf(CalculatorKey.CLEAR, CalculatorKey.BACKSPACE, CalculatorKey.LISTEN, CalculatorKey.DIVIDE_KEY),
    listOf(CalculatorKey.SEVEN, CalculatorKey.EIGHT, CalculatorKey.NINE, CalculatorKey.TIMES_KEY),
    listOf(CalculatorKey.FOUR, CalculatorKey.FIVE, CalculatorKey.SIX, CalculatorKey.MINUS_KEY),
    listOf(CalculatorKey.ONE, CalculatorKey.TWO, CalculatorKey.THREE, CalculatorKey.PLUS_KEY),
    listOf(CalculatorKey.ZERO, CalculatorKey.COMMA_KEY, CalculatorKey.EQUALS)
)

@Composable
fun CalculatorScreen(
    state: CalculatorUiState,
    description: String,
    homeState: HomeUiState,
    onKey: (CalculatorKey) -> Unit,
    onMicClick: () -> Unit,
    onBack: () -> Unit
) {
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
                if (maxWidth > maxHeight) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(
                            Modifier
                                .weight(0.42f)
                                .fillMaxHeight()
                        ) {
                            CalculatorTopBar(onBack)
                            CalculatorDisplay(state, description, homeState.autoRead, Modifier.weight(1f))
                            VoiceRow(homeState, onMicClick)
                        }
                        Keypad(
                            homeState.largeText,
                            onKey,
                            Modifier
                                .weight(0.58f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    Column {
                        CalculatorTopBar(onBack)
                        CalculatorDisplay(
                            state,
                            description,
                            homeState.autoRead,
                            Modifier.heightIn(min = 104.dp, max = 150.dp)
                        )
                        Spacer(Modifier.size(10.dp))
                        Keypad(homeState.largeText, onKey, Modifier.weight(1f))
                        VoiceRow(homeState, onMicClick)
                    }
                }
            }
        }
    }
}

@Composable
private fun CalculatorTopBar(onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.size(52.dp)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar ao menu principal")
        }
        Text(
            text = "CALCULADORA FALADA",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() }
        )
    }
}

@Composable
private fun CalculatorDisplay(
    state: CalculatorUiState,
    description: String,
    autoRead: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = description
                // Sem a leitura automática, o TalkBack anuncia o resultado.
                if (!autoRead && state.result != null) liveRegion = LiveRegionMode.Polite
            }
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = SpokenMath.toDisplay(state.expression).ifEmpty { "0" },
                fontSize = if (state.result == null) 32.sp else 20.sp,
                lineHeight = if (state.result == null) 38.sp else 26.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.End
            )
            state.result?.let { result ->
                Text(
                    text = (if (state.approximate) "≈ " else "= ") + result,
                    fontSize = 34.sp,
                    lineHeight = 40.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

@Composable
private fun Keypad(
    largeText: Boolean,
    onKey: (CalculatorKey) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        keyRows.forEach { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { key ->
                    KeyButton(
                        key = key,
                        largeText = largeText,
                        onClick = { onKey(key) },
                        modifier = Modifier
                            .fillMaxHeight()
                            .weight(if (key == CalculatorKey.EQUALS) 2f else 1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun KeyButton(
    key: CalculatorKey,
    largeText: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val (container, content) = when (key) {
        CalculatorKey.EQUALS -> colors.secondary to colors.onSecondary
        CalculatorKey.DIVIDE_KEY,
        CalculatorKey.TIMES_KEY,
        CalculatorKey.MINUS_KEY,
        CalculatorKey.PLUS_KEY -> colors.primary to colors.onPrimary
        else -> colors.surfaceVariant to colors.onSurface
    }

    Button(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content),
        border = BorderStroke(1.dp, colors.outline),
        contentPadding = PaddingValues(2.dp),
        modifier = modifier.semantics { contentDescription = key.spoken }
    ) {
        when (key) {
            CalculatorKey.BACKSPACE -> Icon(
                Icons.AutoMirrored.Rounded.Backspace,
                contentDescription = null,
                modifier = Modifier.size(30.dp)
            )
            CalculatorKey.LISTEN -> Icon(
                Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = null,
                modifier = Modifier.size(30.dp)
            )
            else -> Text(
                text = key.label,
                fontSize = if (largeText) 34.sp else 28.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clearAndSetSemantics {}
            )
        }
    }
}

@Composable
private fun VoiceRow(homeState: HomeUiState, onMicClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        MicActionButton(
            isListening = homeState.isListening,
            onClick = onMicClick,
            size = 76.dp
        )
        StatusStrip(uiState = homeState, modifier = Modifier.weight(1f))
    }
}
