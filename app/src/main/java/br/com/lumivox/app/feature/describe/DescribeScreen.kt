package br.com.lumivox.app.feature.describe

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import br.com.lumivox.app.feature.home.HomeUiState
import br.com.lumivox.app.feature.home.LumivoxBackground
import br.com.lumivox.app.ui.components.ListenButton
import br.com.lumivox.app.ui.components.ToolButton
import br.com.lumivox.app.ui.components.ToolTopBar
import br.com.lumivox.app.ui.components.VoiceRow

data class DescribeActions(
    val takePhoto: () -> Unit,
    val choosePhoto: () -> Unit,
    val describe: () -> Unit,
    val listen: () -> Unit,
    val save: () -> Unit,
    val editKey: () -> Unit
)

@Composable
fun DescribeScreen(
    photo: Photo?,
    description: String,
    error: String?,
    isWorking: Boolean,
    isReading: Boolean,
    hasKey: Boolean,
    homeState: HomeUiState,
    actions: DescribeActions,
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
                        ToolTopBar("DESCREVER IMAGEM", onBack)
                        Result(photo, description, error, isWorking, Modifier.weight(1f))
                    }
                    Column(
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Controls(photo, description, isWorking, isReading, hasKey, actions)
                        VoiceRow(homeState, onMicClick)
                    }
                }
            } else {
                Column(screen) {
                    ToolTopBar("DESCREVER IMAGEM", onBack)
                    Result(photo, description, error, isWorking, Modifier.weight(1f))
                    Spacer(Modifier.size(8.dp))
                    Controls(photo, description, isWorking, isReading, hasKey, actions)
                    VoiceRow(homeState, onMicClick)
                }
            }
        }
    }
}

@Composable
private fun Result(
    photo: Photo?,
    description: String,
    error: String?,
    isWorking: Boolean,
    modifier: Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (photo != null) {
                Image(
                    bitmap = remember(photo) { photo.bitmap.asImageBitmap() },
                    contentDescription = "Foto escolhida",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp)
                )
            }
            Text(
                text = when {
                    isWorking -> "Descrevendo a foto. Aguarde."
                    error != null -> error
                    description.isNotEmpty() -> description
                    photo != null -> "Esta foto ainda não foi descrita. Toque em descrever."
                    else -> "Tire uma foto ou escolha uma da galeria para ouvir a descrição."
                },
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = "A descrição é feita por inteligência artificial e pode ter erros. Não " +
                    "confie só nela para remédios, dinheiro ou segurança. A foto é enviada ao " +
                    "Google: não use fotos de documentos nem fotos íntimas.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun Controls(
    photo: Photo?,
    description: String,
    isWorking: Boolean,
    isReading: Boolean,
    hasKey: Boolean,
    actions: DescribeActions
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!hasKey) {
            ToolButton("COLOCAR CHAVE DO GEMINI", actions.editKey, Modifier.fillMaxWidth())
        }
        if (description.isNotEmpty()) {
            ListenButton(isReading, actions.listen)
        }
        if (photo != null && !isWorking) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolButton("DESCREVER", actions.describe, Modifier.weight(1f))
                if (description.isNotEmpty()) {
                    ToolButton("SALVAR", actions.save, Modifier.weight(1f))
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ToolButton("TIRAR FOTO", actions.takePhoto, Modifier.weight(1f))
            ToolButton("GALERIA", actions.choosePhoto, Modifier.weight(1f))
        }
    }
}
