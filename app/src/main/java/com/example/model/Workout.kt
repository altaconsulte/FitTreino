package com.example.model

import java.util.UUID

/** Um exercício dentro de um treino, com a prescrição própria daquele treino. */
data class WorkoutExerciseRef(
    val exercicioId: String,
    val series: Int = DEFAULT_SERIES,
    val repeticoes: String = DEFAULT_REPETICOES,
    val carga: Double? = null,
    val descansoSegundos: Int = DEFAULT_DESCANSO,
    val observacoes: String? = null
) {
    companion object {
        const val DEFAULT_SERIES = 3
        const val DEFAULT_REPETICOES = "10-12"
        const val DEFAULT_DESCANSO = 60
    }
}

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
    val treinos: List<Workout>,
    val visitas: List<Visit> = emptyList(),
    val registros: List<WorkoutSession> = emptyList()
)
