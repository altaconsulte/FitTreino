package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ConflictAction
import com.example.data.FitTreinoRepository
import com.example.data.JsonSerialization
import com.example.model.Workout
import com.example.model.WorkoutSharePackage
import com.example.ui.FitTreinoViewModel
import com.example.ui.components.PrimaryButton
import com.example.ui.components.RadioRow
import com.example.ui.components.SecondaryButton
import com.example.ui.components.ShareSheetDialog
import com.example.ui.icons.AppIcons
import com.example.util.copiedText
import com.example.util.plural
import com.example.util.shareImages
import com.example.util.shareText
import com.example.util.temporaryPhotoUri
import com.example.util.workoutInstructions
import com.example.util.writeWorkoutSheet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareScreen(
    viewModel: FitTreinoViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedSubTab by rememberSaveable { mutableIntStateOf(0) } // 0: Enviar, 1: Receber

    val workouts by viewModel.repository.workouts.collectAsState()
    val activeShareWorkout by viewModel.workoutToShare.collectAsState()
    val sharePackage by viewModel.sharePackage.collectAsState()
    val qrBitmap by viewModel.qrCodeBitmap.collectAsState()
    val showQrDialog by viewModel.showQrDialog.collectAsState()

    val candidatePackage by viewModel.importCandidate.collectAsState()
    val conflicts by viewModel.importConflicts.collectAsState()
    val resolutions by viewModel.conflictResolutions.collectAsState()
    val showImportPreview by viewModel.showImportPreview.collectAsState()
    val showConflictDialog by viewModel.showConflictResolutionDialog.collectAsState()

    var sendStep by rememberSaveable { mutableIntStateOf(0) } // 0: fechado; 1: instruções; 2: código

    var choosingSheet by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val saveFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportWorkoutFile(uri)
    }

    Column(modifier = modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            listOf("Enviar" to "subtab_export", "Receber" to "subtab_import").forEachIndexed { index, (label, tag) ->
                SegmentedButton(
                    selected = selectedSubTab == index,
                    onClick = { selectedSubTab = index },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = 2),
                    icon = {},
                    label = { Text(label) },
                    modifier = Modifier.testTag(tag)
                )
            }
        }

        if (selectedSubTab == 0) {
            ShareWorkoutTab(
                workouts = workouts,
                selectedWorkout = activeShareWorkout,
                sharePackage = sharePackage,
                onSelectWorkout = { viewModel.prepareShareWorkout(it) },
                onShowQr = {
                    if (qrBitmap != null) {
                        viewModel.openQrCodeDialog()
                    } else {
                        viewModel.postFeedback("Este treino é grande demais para um QR Code. Envie o código ou o arquivo.")
                    }
                },
                onCopyCode = { pkg ->
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(
                        ClipData.newPlainText("Treino FitTreino", JsonSerialization.sharePackageToBase64(pkg))
                    )
                    viewModel.postFeedback("Código copiado.")
                },
                onShareIntent = { sendStep = 1 },
                onShareImage = { choosingSheet = true },
                onSaveFile = { pkg -> saveFileLauncher.launch(fileNameFor(pkg.treino)) }
            )
        } else {
            ReceiveWorkoutTab(viewModel = viewModel)
        }
    }

    val bitmap = qrBitmap
    if (showQrDialog && bitmap != null) {
        QrCodeDialog(
            workoutName = activeShareWorkout?.nome.orEmpty(),
            bitmap = bitmap,
            onDismiss = { viewModel.dismissQrCodeDialog() }
        )
    }

    val packageToSend = sharePackage
    if (sendStep > 0 && packageToSend != null) {
        TwoMessagesDialog(
            step = sendStep,
            onSendInstructions = {
                context.shareText(workoutInstructions(packageToSend), "Enviar instruções")
                sendStep = 2
            },
            onSendCode = {
                context.shareText(JsonSerialization.sharePackageToBase64(packageToSend), "Enviar código")
                sendStep = 0
            },
            onDismiss = { sendStep = 0 }
        )
    }

    if (choosingSheet && packageToSend != null) {
        ShareSheetDialog(
            pkg = packageToSend,
            onShare = { size ->
                choosingSheet = false
                scope.launch {
                    val uris = withContext(Dispatchers.IO) { runCatching { writeWorkoutSheet(context, packageToSend, size) }.getOrNull() }
                    if (uris != null) {
                        context.shareImages(uris, "image/jpeg", "Compartilhar ficha")
                    } else {
                        viewModel.postFeedback("Não foi possível criar a imagem. Verifique o espaço livre no celular.")
                    }
                }
            },
            onDismiss = { choosingSheet = false }
        )
    }

    val pkg = candidatePackage
    if (showImportPreview && pkg != null) {
        if (showConflictDialog && conflicts.isNotEmpty()) {
            ConflictDialog(
                conflicts = conflicts,
                resolutions = resolutions,
                onChoose = { id, action -> viewModel.setConflictResolution(id, action) },
                onDismiss = { viewModel.dismissConflictResolutionDialog() }
            )
        } else {
            ImportPreviewDialog(
                pkg = pkg,
                conflicts = conflicts,
                onResolveConflicts = { viewModel.openConflictResolutionDialog() },
                onConfirm = { viewModel.confirmImport() },
                onDismiss = { viewModel.dismissImportPreview() }
            )
        }
    }
}

private fun fileNameFor(workout: Workout): String {
    val clean = workout.nome.replace(Regex("[^\\p{L}\\p{N}]+"), "-").trim('-').take(40)
    return "${clean.ifEmpty { "treino" }}.json"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareWorkoutTab(
    workouts: List<Workout>,
    selectedWorkout: Workout?,
    sharePackage: WorkoutSharePackage?,
    onSelectWorkout: (Workout) -> Unit,
    onShowQr: () -> Unit,
    onCopyCode: (WorkoutSharePackage) -> Unit,
    onShareIntent: (WorkoutSharePackage) -> Unit,
    onShareImage: () -> Unit,
    onSaveFile: (WorkoutSharePackage) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
            OutlinedTextField(
                value = selectedWorkout?.nome ?: "Escolha um treino",
                onValueChange = {},
                readOnly = true,
                singleLine = true,
                label = { Text("Treino") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .testTag("dropdown_select_share_workout")
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                workouts.forEach { workout ->
                    DropdownMenuItem(
                        text = { Text(workout.nome) },
                        onClick = {
                            onSelectWorkout(workout)
                            expanded = false
                        }
                    )
                }
            }
        }

        Text(
            text = "O treino vai completo, com todos os exercícios. Quem recebe só precisa ter o app.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (sharePackage != null) {
            Spacer(modifier = Modifier.height(4.dp))
            PrimaryButton(
                text = "Compartilhar",
                icon = Icons.Default.Share,
                onClick = { onShareIntent(sharePackage) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("btn_share_intent")
            )
            SecondaryButton(
                text = "Enviar como imagem (JPEG)",
                icon = AppIcons.ListAlt,
                onClick = onShareImage,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("btn_share_sheet")
            )
            SecondaryButton(
                text = "Mostrar QR Code",
                icon = AppIcons.QrCode2,
                onClick = onShowQr,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("btn_open_qr_dialog")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton(
                    text = "Copiar código",
                    icon = AppIcons.ContentCopy,
                    onClick = { onCopyCode(sharePackage) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_copy_base64_code")
                )
                SecondaryButton(
                    text = "Salvar arquivo",
                    icon = AppIcons.Download,
                    onClick = { onSaveFile(sharePackage) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_download_json")
                )
            }
        }
    }
}

@Composable
fun ReceiveWorkoutTab(
    viewModel: FitTreinoViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var codeInput by remember { mutableStateOf("") }

    val filePickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) viewModel.importWorkoutFile(uri)
    }
    // A foto é tirada pelo app de câmera do celular, então o FitTreino não precisa de permissão
    val photoUri = remember { context.temporaryPhotoUri() }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        if (taken) viewModel.importQrImage(photoUri)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Text(
            text = "Para um QR Code, toque abaixo e fotografe a tela do outro celular. Se recebeu por mensagem, cole o código.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        SecondaryButton(
            text = "Ler QR Code com a câmera",
            icon = AppIcons.QrCode2,
            onClick = {
                try {
                    cameraLauncher.launch(photoUri)
                } catch (_: ActivityNotFoundException) {
                    viewModel.postFeedback("Não encontrei um aplicativo de câmera neste celular.")
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("btn_scan_qr")
        )
        OutlinedTextField(
            value = codeInput,
            onValueChange = { codeInput = it },
            label = { Text("Código do treino") },
            minLines = 4,
            maxLines = 6,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_import_code")
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton(
                text = "Colar",
                icon = AppIcons.ContentPaste,
                onClick = {
                    val text = context.copiedText()
                    if (text == null) {
                        viewModel.postFeedback("Não há texto copiado.")
                    } else {
                        codeInput = text
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("btn_paste_clipboard")
            )
            SecondaryButton(
                text = "Abrir arquivo",
                icon = AppIcons.UploadFile,
                onClick = { filePickerLauncher.launch("*/*") },
                modifier = Modifier
                    .weight(1f)
                    .testTag("btn_import_file_picker")
            )
        }
        PrimaryButton(
            text = "Ver treino",
            onClick = { viewModel.analyzeImportPayload(codeInput) },
            enabled = codeInput.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("btn_analyze_import")
        )
    }
}

/** O Android não envia dois textos de uma vez, então cada mensagem é um passo. */
@Composable
private fun TwoMessagesDialog(
    step: Int,
    onSendInstructions: () -> Unit,
    onSendCode: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Enviar em duas mensagens", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (step == 1) {
                        "Primeiro vão as instruções. Depois, volte aqui e envie o código para a mesma pessoa."
                    } else {
                        "Agora envie o código para a mesma pessoa. Ele vai sozinho, fácil de copiar e colar."
                    }
                )
                val instructions = Modifier
                    .fillMaxWidth()
                    .testTag("btn_send_instructions")
                val code = Modifier
                    .fillMaxWidth()
                    .testTag("btn_send_code")
                if (step == 1) {
                    PrimaryButton("1. Enviar instruções", onSendInstructions, instructions)
                    SecondaryButton("2. Enviar código", onSendCode, code)
                } else {
                    SecondaryButton("1. Enviar instruções", onSendInstructions, instructions)
                    PrimaryButton("2. Enviar código", onSendCode, code)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fechar") }
        }
    )
}

@Composable
private fun QrCodeDialog(workoutName: String, bitmap: Bitmap, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(workoutName, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Image(
                    bitmap = remember(bitmap) { bitmap.asImageBitmap() },
                    contentDescription = "QR Code do treino",
                    filterQuality = FilterQuality.High,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .background(Color.White, MaterialTheme.shapes.small)
                        .padding(8.dp)
                )
                Text(
                    text = "Quem recebe precisa ter o FitTreino atualizado. Basta apontar a câmera do celular e abrir o link. " +
                        "Se a câmera não abrir, use Compartilhar > Receber > Ler QR Code no FitTreino.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 16.dp)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fechar") }
        }
    )
}

@Composable
private fun ImportPreviewDialog(
    pkg: WorkoutSharePackage,
    conflicts: List<FitTreinoRepository.ExerciseConflict>,
    onResolveConflicts: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val conflictIds = remember(conflicts) { conflicts.map { it.incoming.id }.toSet() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(pkg.treino.nome, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                if (pkg.treino.descricao.isNotBlank()) {
                    Text(pkg.treino.descricao, modifier = Modifier.padding(bottom = 12.dp))
                }
                LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                    items(pkg.exercicios, key = { it.id }) { exercise ->
                        Column(modifier = Modifier.padding(vertical = 6.dp)) {
                            Text(
                                text = exercise.nome,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = exercise.shortSummary() +
                                    if (exercise.id in conflictIds) " · já existe na biblioteca" else "",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
                if (conflicts.isNotEmpty()) {
                    TextButton(
                        onClick = onResolveConflicts,
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .testTag("btn_configure_conflicts")
                    ) {
                        Text("Decidir sobre ${plural(conflicts.size, "repetido", "repetidos")}")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag("btn_confirm_import_workout")) {
                Text("Importar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun ConflictDialog(
    conflicts: List<FitTreinoRepository.ExerciseConflict>,
    resolutions: Map<String, ConflictAction>,
    onChoose: (String, ConflictAction) -> Unit,
    onDismiss: () -> Unit
) {
    val options = listOf(
        ConflictAction.USE_EXISTING to "Usar o meu",
        ConflictAction.CREATE_COPY to "Guardar os dois",
        ConflictAction.REPLACE_EXISTING to "Trocar o meu pelo recebido"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Exercícios repetidos", style = MaterialTheme.typography.titleLarge) },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 400.dp)) {
                items(conflicts, key = { it.incoming.id }) { conflict ->
                    val id = conflict.incoming.id
                    val choice = resolutions[id] ?: ConflictAction.USE_EXISTING
                    Column(modifier = Modifier.padding(bottom = 8.dp)) {
                        Text(
                            text = conflict.incoming.nome,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        options.forEach { (action, label) ->
                            RadioRow(label = label, selected = choice == action, onSelect = { onChoose(id, action) })
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Pronto") }
        }
    )
}
