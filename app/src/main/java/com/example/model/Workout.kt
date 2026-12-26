package com.example.model

import java.util.UUID

data class WorkoutExerciseRef(
    val exercicioId: String,
    val seriesOverride: Int? = null,
    val repeticoesOverride: String? = null,
    val cargaOverride: Double? = null,
    val descansoOverride: Int? = null,
    val observacoesOverride: String? = null
)

data class Workout(
    val id: String = UUID.randomUUID().toString(),
    val nome: String,
    val descricao: String = "",
    val exercicios: List<WorkoutExerciseRef> = emptyList()
)

data class WorkoutSharePackage(
    val versao: Int = 1,
    val tipo: String = "FITTREINO_WORKOUT",
    val dataCriacao: Long = System.currentTimeMillis(),
    val treino: Workout,
    val exercicios: List<Exercise>
)

data class FullBackupPackage(
    val versao: Int = 1,
    val tipo: String = "FITTREINO_BACKUP_COMPLETO",
    val dataExportacao: Long = System.currentTimeMillis(),
    val exercicios: List<Exercise>,
    val treinos: List<Workout>
)
