package br.com.lumivox.app.feature.help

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import br.com.lumivox.app.feature.home.FeatureAction
import br.com.lumivox.app.feature.home.HomeUiState
import br.com.lumivox.app.feature.home.LumivoxBackground
import br.com.lumivox.app.ui.components.ListenButton
import br.com.lumivox.app.ui.components.ToolButton
import br.com.lumivox.app.ui.components.ToolTopBar
import br.com.lumivox.app.ui.components.VoiceRow

@Composable
fun HelpScreen(
    reading: List<HelpTopic>,
    homeState: HomeUiState,
    onListenClick: (List<HelpTopic>) -> Unit,
    onOpenClick: (FeatureAction) -> Unit,
    onMicClick: () -> Unit,
    onBack: () -> Unit
) {
    val landscape =
        LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val readingAll = reading == helpTopics
    val listenAll = { onListenClick(helpTopics) }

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
                        ToolTopBar("AJUDA", onBack)
                        Topics(reading, onListenClick, onOpenClick, Modifier.weight(1f))
                    }
                    Column(
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.Center
                    ) {
                        ListenButton(readingAll, listenAll, label = "OUVIR TUDO")
                        VoiceRow(homeState, onMicClick)
                    }
                }
            } else {
                Column(screen) {
                    ToolTopBar("AJUDA", onBack)
                    Topics(reading, onListenClick, onOpenClick, Modifier.weight(1f))
                    Spacer(Modifier.size(8.dp))
                    ListenButton(readingAll, listenAll, label = "OUVIR TUDO")
                    VoiceRow(homeState, onMicClick)
                }
            }
        }
    }
}

@Composable
private fun Topics(
    reading: List<HelpTopic>,
    onListenClick: (List<HelpTopic>) -> Unit,
    onOpenClick: (FeatureAction) -> Unit,
    modifier: Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(helpTopics, key = { it.title }) { topic ->
            TopicCard(
                topic = topic,
                isReading = reading == listOf(topic),
                onListenClick = { onListenClick(listOf(topic)) },
                onOpenClick = topic.feature
                    ?.takeIf { topic.canOpen }
                    ?.let { feature -> { onOpenClick(feature) } }
            )
        }
    }
}

@Composable
private fun TopicCard(
    topic: HelpTopic,
    isReading: Boolean,
    onListenClick: () -> Unit,
    onOpenClick: (() -> Unit)?
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = topic.title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() }
            )
            Text(topic.text, style = MaterialTheme.typography.bodyLarge)
            if (topic.commands.isNotEmpty()) {
                Text(
                    text = "Diga: " + topic.commands.joinToString(", ") { "“$it”" },
                    style = MaterialTheme.typography.bodyLarge
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val listen = if (isReading) "Parar" else "Ouvir"
                // O TalkBack precisa dizer de qual assunto é cada botão.
                ToolButton(
                    listen.uppercase(), onListenClick,
                    Modifier
                        .weight(1f)
                        .semantics { contentDescription = "$listen ajuda: ${topic.title}" }
                )
                if (onOpenClick != null) {
                    ToolButton(
                        "ABRIR", onOpenClick,
                        Modifier
                            .weight(1f)
                            .semantics { contentDescription = "Abrir ${topic.title}" }
                    )
                }
            }
        }
    }
}
