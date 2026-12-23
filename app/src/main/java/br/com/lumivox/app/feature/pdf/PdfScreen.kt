package br.com.lumivox.app.feature.pdf

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.lumivox.app.feature.home.HomeUiState
import br.com.lumivox.app.feature.home.LumivoxBackground
import br.com.lumivox.app.ui.components.ListenButton
import br.com.lumivox.app.ui.components.ToolButton
import br.com.lumivox.app.ui.components.ToolTopBar
import br.com.lumivox.app.ui.components.VoiceRow

@Composable
fun PdfScreen(
    state: PdfUiState,
    homeState: HomeUiState,
    onChooseClick: () -> Unit,
    onListenClick: () -> Unit,
    onPreviousClick: () -> Unit,
    onNextClick: () -> Unit,
    onMicClick: () -> Unit,
    onBack: () -> Unit
) {
    val landscape =
        LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    LumivoxBackground {
        Surface(
            color = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                if (landscape) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(
                            Modifier
                                .weight(0.58f)
                                .fillMaxHeight()
                        ) {
                            ToolTopBar("LER PDF", onBack)
                            PageHeader(state)
                            PageText(state, Modifier.weight(1f))
                        }
                        Column(
                            modifier = Modifier
                                .weight(0.42f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Controls(state, onChooseClick, onListenClick, onPreviousClick, onNextClick)
                            VoiceRow(homeState, onMicClick)
                        }
                    }
                } else {
                    Column {
                        ToolTopBar("LER PDF", onBack)
                        PageHeader(state)
                        PageText(state, Modifier.weight(1f))
                        Spacer(Modifier.size(8.dp))
                        Controls(state, onChooseClick, onListenClick, onPreviousClick, onNextClick)
                        VoiceRow(homeState, onMicClick)
                    }
                }
            }
        }
    }
}

@Composable
private fun PageHeader(state: PdfUiState) {
    val name = state.name ?: return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "Página ${state.pageIndex + 1} de ${state.pageCount}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.secondary
        )
    }
}

@Composable
private fun PageText(state: PdfUiState, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.fillMaxWidth()
    ) {
        // Cada página começa no topo.
        key(state.name, state.pageIndex) {
            Text(
                text = when {
                    state.isLoading -> "Abrindo o PDF. Aguarde."
                    state.name == null -> "Escolha um PDF do celular para ouvir o texto dele."
                    state.text.isBlank() -> "Esta página não tem texto."
                    else -> state.text
                },
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            )
        }
    }
}

@Composable
private fun Controls(
    state: PdfUiState,
    onChooseClick: () -> Unit,
    onListenClick: () -> Unit,
    onPreviousClick: () -> Unit,
    onNextClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.name != null) {
            ListenButton(state.isActive, onListenClick)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolButton("ANTERIOR", onPreviousClick, Modifier.weight(1f))
                ToolButton("PRÓXIMA", onNextClick, Modifier.weight(1f))
            }
        }
        ToolButton(
            label = if (state.name == null) "ESCOLHER PDF" else "ESCOLHER OUTRO PDF",
            onClick = onChooseClick,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
