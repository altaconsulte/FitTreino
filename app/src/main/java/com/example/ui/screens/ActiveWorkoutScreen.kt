package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.ActiveExercise
import com.example.model.ActiveWorkout
import com.example.model.Exercise
import com.example.model.MuscleGroup
import com.example.model.SetDraft
import com.example.model.Workout
import com.example.model.comboPositions
import com.example.ui.FitTreinoViewModel
import com.example.ui.components.BottomActionBar
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.ExerciseThumbnail
import com.example.ui.components.KeepScreenOn
import com.example.ui.components.LoadUnitPanel
import com.example.ui.components.PrimaryButton
import com.example.util.Limits
import com.example.util.estimatedKgLabel
import com.example.util.fieldLabel
import com.example.util.formatCarga
import com.example.util.repsLabel

private val LabelWidth = 92.dp
private val AddWidth = 44.dp
private val HeaderHeight = 24.dp
private val CellHeight = 42.dp
private val MinSetWidth = 58.dp

/** Treino em andamento: tudo vem preenchido com o planejado e a pessoa corrige o que fez diferente. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveWorkoutScreen(viewModel: FitTreinoViewModel, active: ActiveWorkout) {
    val workouts by viewModel.repository.workouts.collectAsState()
    val exercises by viewModel.repository.exercises.collectAsState()
    val workout = workouts.find { it.id == active.treinoId }
    val refs = remember(workout) {
        val list = workout?.exercicios.orEmpty()
        list.zip(list.comboPositions()).associateBy { it.first.exercicioId }
    }
    val exerciseMap = remember(exercises) { exercises.associateBy { it.id } }

    var confirmFinish by rememberSaveable { mutableStateOf(false) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }

    // Texto local: esperar o valor voltar do armazenamento faria o cursor pular ao digitar rápido
    var note by remember { mutableStateOf(active.observacao) }

    BackHandler { viewModel.leaveActiveWorkout() }
    KeepScreenOn()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = active.treinoNome,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { viewModel.leaveActiveWorkout() }, modifier = Modifier.testTag("btn_leave_active")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar e deixar o treino em andamento"
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = { confirmDiscard = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.tertiary),
                        modifier = Modifier.testTag("btn_discard_active")
                    ) {
                        Text("Descartar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                expandedHeight = 52.dp
            )
        },
        bottomBar = {
            Column {
                HorizontalDivider(thickness = 1.5.dp, color = MaterialTheme.colorScheme.primary)
                BottomActionBar {
                    PrimaryButton(
                        text = "Concluir treino",
                        onClick = { confirmFinish = true },
                        enabled = active.logs().isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_finish_active")
                    )
                }
            }
        },
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("active_workout_list")
        ) {
            item(key = "ajuda") {
                Text(
                    text = "Ajuste o que fizer diferente do planejado. A última série de cada exercício vira o " +
                        "ponto de partida do próximo treino. Se a máquina usa placas numeradas em vez de quilos, " +
                        "toque em \"Peso (kg)\" para trocar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp)
                )
            }
            itemsIndexed(active.exercicios, key = { index, item -> "${item.exercicioId}-$index" }) { index, item ->
                val exercise = exerciseMap[item.exercicioId]
                val (ref, combo) = refs[item.exercicioId] ?: (null to null)
                ActiveExerciseTable(
                    index = index,
                    item = item,
                    exercise = exercise,
                    details = listOfNotNull(
                        exercise?.maquina?.ifBlank { null },
                        combo?.name,
                        when {
                            combo?.isLast == false -> "sem intervalo"
                            else -> ref?.descansoSegundos?.takeIf { it > 0 }?.let { "intervalo ${it}s" }
                        }
                    ).joinToString(" · "),
                    onChange = { change -> viewModel.updateActiveExercise(index, change) }
                )
            }
            item(key = "observacao") {
                OutlinedTextField(
                    value = note,
                    onValueChange = {
                        note = it.take(Limits.OBSERVACAO_CHARS)
                        viewModel.updateActiveNote(note)
                    },
                    label = { Text("Observação do treino (opcional)") },
                    minLines = 2,
                    maxLines = 6,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .testTag("input_active_note")
                )
            }
        }
    }

    if (confirmFinish) {
        val changes = workout?.let { planChanges(it, active) }.orEmpty()
        ConfirmDialog(
            title = "Concluir treino?",
            message = if (changes.isEmpty()) {
                "O treino continua com as repetições e os pesos planejados."
            } else {
                changes.joinToString(prefix = "No próximo treino:\n", separator = "\n")
            },
            confirmLabel = "Concluir",
            confirmTestTag = "btn_confirm_finish",
            onConfirm = {
                confirmFinish = false
                viewModel.finishActiveWorkout()
            },
            onDismiss = { confirmFinish = false }
        )
    }
    if (confirmDiscard) {
        ConfirmDialog(
            title = "Descartar treino?",
            message = "O que você anotou agora será perdido e o treino planejado não muda.",
            confirmLabel = "Descartar",
            confirmTestTag = "btn_confirm_discard",
            onConfirm = {
                confirmDiscard = false
                viewModel.discardActiveWorkout()
            },
            onDismiss = { confirmDiscard = false }
        )
    }
}

/** O que muda no treino ao concluir, um exercício por linha. */
private fun planChanges(workout: Workout, active: ActiveWorkout): List<String> {
    val names = active.exercicios.associate { it.exercicioId to it.nome }
    return workout.exercicios.zip(active.nextPlan(workout).exercicios)
        .filter { (before, after) -> before != after }
        .map { (_, after) ->
            val separator = if (after.unidade.cardio) " · " else " × "
            val load = after.carga?.let { "$separator${it.formatCarga()} ${after.unidade.symbol}" }.orEmpty()
            "• ${names[after.exercicioId]}: ${after.repsLabel()}$load"
        }
}

/** Uma coluna por série, como na ficha de papel. Com muitas séries, a tabela rola para o lado. */
@Composable
internal fun ActiveExerciseTable(
    index: Int,
    item: ActiveExercise,
    exercise: Exercise?,
    details: String,
    onChange: ((ActiveExercise) -> ActiveExercise) -> Unit,
    skipLabel: String = "Não fiz",
    unskipLabel: String = "Vou fazer",
    /** Destaca o que difere do planejado. */
    markChanges: Boolean = true
) {
    var choosingUnit by rememberSaveable { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(thickness = 1.5.dp, color = MaterialTheme.colorScheme.primary)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 14.dp, end = 4.dp)) {
            if (exercise != null) {
                ExerciseThumbnail(exercise, modifier = Modifier.padding(end = 10.dp), size = 48.dp)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "${index + 1}. ${item.nome}", style = MaterialTheme.typography.titleMedium)
                if (details.isNotEmpty()) {
                    Text(
                        text = details,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            TextButton(
                onClick = { onChange { it.copy(skipped = !it.skipped) } },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.tertiary),
                modifier = Modifier.testTag("btn_skip_$index")
            ) { Text(if (item.skipped) unskipLabel else skipLabel) }
        }
        if (item.skipped) return@Column

        // Letra grande do sistema precisa de linhas mais altas
        val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val line = MaterialTheme.colorScheme.outlineVariant
        HorizontalDivider(color = line)
        Row {
            Column(modifier = Modifier.width(LabelWidth * scale.coerceAtMost(1.3f))) {
                RowLabel("Série", Modifier.height(HeaderHeight * scale).background(MaterialTheme.colorScheme.surfaceVariant))
                HorizontalDivider(color = line)
                RowLabel(if (item.unidade.cardio) "Minutos" else "Repetições", Modifier.height(CellHeight * scale))
                HorizontalDivider(color = line)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(CellHeight * scale)
                        .clickable(onClickLabel = "Trocar a unidade") { choosingUnit = !choosingUnit }
                        .testTag("btn_unit_$index")
                ) {
                    RowLabel(item.unidade.fieldLabel(), Modifier.weight(1f))
                    Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            SetColumns(index, item, scale, markChanges, onChange, Modifier.weight(1f))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .width(AddWidth)
                    .height((HeaderHeight + CellHeight * 2) * scale + 2.dp)
                    .drawStartLine(line)
                    .clickable(enabled = item.sets.size < Limits.SERIES.last) {
                        onChange { it.copy(sets = it.sets + (it.sets.lastOrNull() ?: it.planned)) }
                    }
                    .testTag("btn_add_set_$index")
            ) { Icon(Icons.Default.Add, contentDescription = "Mais uma série") }
        }
        HorizontalDivider(color = line)
        if (choosingUnit) {
            LoadUnitPanel(
                unit = item.unidade,
                carga = item.doneSets().lastOrNull()?.carga,
                onChange = { unit -> onChange { it.withUnit(unit) } },
                testTag = "unidade_$index",
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                allowCardio = item.unidade.cardio || exercise?.grupoMuscular == MuscleGroup.CARDIO
            )
        } else {
            estimatedKgLabel(item.doneSets().lastOrNull()?.carga, item.unidade)?.let {
                Text(
                    text = "Última série $it",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun SetColumns(
    index: Int,
    item: ActiveExercise,
    scale: Float,
    markChanges: Boolean,
    onChange: ((ActiveExercise) -> ActiveExercise) -> Unit,
    modifier: Modifier
) {
    val line = MaterialTheme.colorScheme.outlineVariant
    BoxWithConstraints(modifier = modifier) {
        // Em pixels inteiros: a sobra do arredondamento faria a tabela rolar sem precisar
        val fitting = with(LocalDensity.current) { (constraints.maxWidth / item.sets.size.coerceAtLeast(1)).toDp() }
        val columnWidth = fitting.coerceAtLeast(MinSetWidth * scale)
        val scroll = rememberScrollState()
        // Ao acrescentar uma série, mostra a coluna nova
        var shownSets by remember { mutableIntStateOf(item.sets.size) }
        LaunchedEffect(item.sets.size) {
            if (item.sets.size > shownSets) scroll.scrollTo(Int.MAX_VALUE)
            shownSets = item.sets.size
        }
        Row(modifier = Modifier.horizontalScroll(scroll)) {
            item.sets.forEachIndexed { setIndex, set ->
                Column(modifier = Modifier.width(columnWidth).drawStartLine(line)) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(HeaderHeight * scale)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .drawStartLine(line)
                    ) {
                        Text(
                            text = "${setIndex + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HorizontalDivider(color = line)
                    SetCells(index, setIndex, set, item, markChanges, CellHeight * scale) { changed ->
                        onChange { current ->
                            current.copy(sets = current.sets.mapIndexed { i, old -> if (i == setIndex) changed else old })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SetCells(
    index: Int,
    setIndex: Int,
    set: SetDraft,
    item: ActiveExercise,
    markChanges: Boolean,
    height: Dp,
    onChange: (SetDraft) -> Unit
) {
    // Texto local: esperar o valor voltar do armazenamento faria o cursor pular ao digitar rápido
    var reps by remember { mutableStateOf(set.reps) }
    var carga by remember(item.unidade.cardio) { mutableStateOf(set.carga) }
    TableCell(
        label = "${if (item.unidade.cardio) "Minutos" else "Repetições"} da série ${setIndex + 1}",
        value = reps,
        changed = markChanges && reps != item.planned.reps,
        height = height,
        keyboardType = KeyboardType.Number,
        testTag = "input_log_reps_$index-$setIndex"
    ) { text ->
        reps = text.filter { it.isDigit() }.take(4)
        onChange(SetDraft(reps, carga))
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    TableCell(
        label = when {
            item.unidade.cardio -> "Distância da série ${setIndex + 1}, em quilômetros"
            item.unidade.emUnidades -> "Peso da série ${setIndex + 1}, em unidades"
            else -> "Peso da série ${setIndex + 1}, em quilos"
        },
        value = carga,
        changed = markChanges && carga != item.planned.carga,
        height = height,
        keyboardType = KeyboardType.Decimal,
        testTag = "input_log_carga_$index-$setIndex"
    ) { text ->
        carga = text.filter { it.isDigit() || it == ',' || it == '.' }.take(6)
        onChange(SetDraft(reps, carga))
    }
}

/** Casa da tabela que se edita direto. O que difere do planejado fica marcado a lápis. */
@Composable
private fun TableCell(
    label: String,
    value: String,
    changed: Boolean,
    height: Dp,
    keyboardType: KeyboardType,
    testTag: String,
    onValueChange: (String) -> Unit
) {
    val pencil = MaterialTheme.colorScheme.tertiary
    val style = MaterialTheme.typography.titleMedium.copy(
        color = if (changed) pencil else MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center
    )
    var focused by remember { mutableStateOf(false) }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = style,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Next),
        modifier = Modifier
            .onFocusChanged { focused = it.isFocused }
            .testTag(testTag)
            .semantics { contentDescription = label },
        decorationBox = { field ->
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(height)
                    .then(
                        when {
                            changed -> Modifier.border(2.dp, pencil)
                            focused -> Modifier.border(2.dp, MaterialTheme.colorScheme.primary)
                            else -> Modifier
                        }
                    )
                    .padding(horizontal = 3.dp)
            ) {
                if (value.isEmpty()) Text(text = "–", style = style)
                field()
            }
        }
    )
}

@Composable
private fun RowLabel(text: String, modifier: Modifier) {
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 14.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

private fun Modifier.drawStartLine(color: Color): Modifier = drawWithContent {
    drawContent()
    drawRect(color, size = Size(1.dp.toPx(), size.height))
}
