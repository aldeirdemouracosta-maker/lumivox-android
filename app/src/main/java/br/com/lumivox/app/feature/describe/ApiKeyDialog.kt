package br.com.lumivox.app.feature.describe

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import br.com.lumivox.app.ui.components.ToolButton

/** [onSave] retorna a mensagem de erro, ou null se deu certo. */
@Composable
fun ApiKeyDialog(
    hasKey: Boolean,
    onGetKeyClick: () -> Unit,
    onPaste: () -> String?,
    onSave: (String) -> String?,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    // De propósito sem rememberSaveable: a chave não deve ir para o estado salvo pelo Android.
    var key by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chave do Gemini") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "As fotos são enviadas ao Google para serem descritas. No plano grátis, " +
                        "pessoas do Google podem ver as fotos. Não envie documentos, receitas " +
                        "médicas nem fotos íntimas ou de família. Só para maiores de 18 anos.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "Crie a chave grátis no site do Google, copie e cole aqui. Ela fica " +
                        "protegida neste celular.",
                    style = MaterialTheme.typography.bodyMedium
                )
                ToolButton("CRIAR CHAVE NO SITE", onGetKeyClick, Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = key,
                    onValueChange = {
                        key = it
                        error = null
                    },
                    label = { Text(if (hasKey) "Nova chave" else "Chave") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Password
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let {
                    Text(
                        it,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }
                ToolButton(
                    "COLAR CHAVE",
                    {
                        val pasted = onPaste()
                        if (pasted.isNullOrBlank()) {
                            error = "Não há texto copiado para colar."
                        } else {
                            key = pasted.trim()
                            error = null
                        }
                    },
                    Modifier.fillMaxWidth()
                )
                if (hasKey) ToolButton("APAGAR CHAVE", onDelete, Modifier.fillMaxWidth())
            }
        },
        confirmButton = { ToolButton("SALVAR", { error = onSave(key) }) },
        dismissButton = { ToolButton("CANCELAR", onDismiss) }
    )
}
