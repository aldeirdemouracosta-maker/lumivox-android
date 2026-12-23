package br.com.lumivox.app.feature.library

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import br.com.lumivox.app.feature.home.HomeUiState
import br.com.lumivox.app.feature.home.LumivoxBackground
import br.com.lumivox.app.ui.components.ListenButton
import br.com.lumivox.app.ui.components.ToolButton
import br.com.lumivox.app.ui.components.ToolTopBar
import br.com.lumivox.app.ui.components.VoiceRow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LibraryScreen(
    items: List<SavedText>,
    canUndoDelete: Boolean,
    isReading: Boolean,
    homeState: HomeUiState,
    onOpenClick: (SavedText) -> Unit,
    onBrailleClick: (SavedText) -> Unit,
    onDeleteClick: (SavedText) -> Unit,
    onUndoClick: () -> Unit,
    onListenClick: () -> Unit,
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
            val screen = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp)

            if (landscape) {
                Row(screen, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(
                        Modifier
                            .weight(0.58f)
                            .fillMaxHeight()
                    ) {
                        ToolTopBar("BIBLIOTECA", onBack)
                        SavedTexts(
                            items, onOpenClick, onBrailleClick, onDeleteClick, Modifier.weight(1f)
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Controls(canUndoDelete, isReading, onUndoClick, onListenClick)
                        VoiceRow(homeState, onMicClick)
                    }
                }
            } else {
                Column(screen) {
                    ToolTopBar("BIBLIOTECA", onBack)
                    SavedTexts(
                        items, onOpenClick, onBrailleClick, onDeleteClick, Modifier.weight(1f)
                    )
                    Spacer(Modifier.size(8.dp))
                    Controls(canUndoDelete, isReading, onUndoClick, onListenClick)
                    VoiceRow(homeState, onMicClick)
                }
            }
        }
    }
}

@Composable
private fun SavedTexts(
    items: List<SavedText>,
    onOpenClick: (SavedText) -> Unit,
    onBrailleClick: (SavedText) -> Unit,
    onDeleteClick: (SavedText) -> Unit,
    modifier: Modifier
) {
    if (items.isEmpty()) {
        Text(
            text = "Nenhum texto salvo ainda.\n\nAbra Ouvir texto ou Braille, escreva um texto " +
                "e toque em SALVAR. Ele aparece aqui.",
            style = MaterialTheme.typography.bodyLarge,
            modifier = modifier
                .fillMaxWidth()
                .padding(12.dp)
        )
        return
    }
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
            SavedTextCard(
                number = index + 1,
                item = item,
                onOpenClick = { onOpenClick(item) },
                onBrailleClick = { onBrailleClick(item) },
                onDeleteClick = { onDeleteClick(item) }
            )
        }
    }
}

@Composable
private fun SavedTextCard(
    number: Int,
    item: SavedText,
    onOpenClick: () -> Unit,
    onBrailleClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val date = remember(item.id) {
        SimpleDateFormat("d 'de' MMMM 'de' yyyy, HH:mm", Locale.forLanguageTag("pt-BR"))
            .format(Date(item.id))
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp)) {
            Column(Modifier.semantics(mergeDescendants = true) {}) {
                Text("$number. ${item.title}", style = MaterialTheme.typography.titleMedium)
                Text("Salvo em $date", style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.size(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // O TalkBack precisa dizer de qual texto é cada botão.
                ToolButton(
                    "ABRIR", onOpenClick,
                    Modifier
                        .weight(1f)
                        .semantics { contentDescription = "Abrir texto $number em ouvir texto" }
                )
                ToolButton(
                    "BRAILLE", onBrailleClick,
                    Modifier
                        .weight(1f)
                        .semantics { contentDescription = "Abrir texto $number em Braille" }
                )
                ToolButton(
                    "APAGAR", onDeleteClick,
                    Modifier
                        .weight(1f)
                        .semantics { contentDescription = "Apagar texto $number" }
                )
            }
        }
    }
}

@Composable
private fun Controls(
    canUndoDelete: Boolean,
    isReading: Boolean,
    onUndoClick: () -> Unit,
    onListenClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (canUndoDelete) {
            ToolButton("DESFAZER APAGAR", onUndoClick, Modifier.fillMaxWidth())
        }
        ListenButton(isReading, onListenClick, label = "OUVIR LISTA")
    }
}
