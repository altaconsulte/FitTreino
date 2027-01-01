package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.FitTreinoViewModel
import com.example.ui.components.EditorScaffold
import com.example.ui.components.PrimaryButton
import com.example.ui.components.SecondaryButton
import com.example.ui.icons.AppIcons
import com.example.util.copiedText

/** Para o personal: recebe o treino que o aluno fez e o guarda como visita. */
@Composable
fun SessionImportScreen(viewModel: FitTreinoViewModel, snackbarHostState: SnackbarHostState) {
    val context = LocalContext.current
    var message by remember { mutableStateOf("") }

    BackHandler { viewModel.dismissSessionImport() }

    EditorScaffold(
        title = "Importar treino realizado",
        onClose = { viewModel.dismissSessionImport() },
        closeTestTag = "btn_cancel_session_import",
        snackbarHostState = snackbarHostState,
        bottomBar = {
            PrimaryButton(
                text = "Ver treino",
                enabled = message.isNotBlank(),
                onClick = { viewModel.importSession(message) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("btn_read_session")
            )
        }
    ) { contentModifier ->
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = contentModifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                text = "O aluno abre Treinos > Histórico e toca em Enviar ao personal. Copie a mensagem inteira que você " +
                    "recebeu e cole aqui. Depois, informe o nome do aluno e a sua avaliação.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SecondaryButton(
                text = "Colar mensagem",
                icon = AppIcons.ContentPaste,
                onClick = {
                    val text = context.copiedText()
                    if (text == null) viewModel.postFeedback("Não há texto copiado.") else message = text
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("btn_paste_session")
            )
            OutlinedTextField(
                value = message,
                onValueChange = { message = it },
                label = { Text("Mensagem do aluno") },
                minLines = 4,
                maxLines = 10,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_session_message")
            )
        }
    }
}
