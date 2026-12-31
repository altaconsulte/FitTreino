package com.example.model

import java.util.UUID

/**
 * O que o número do peso significa. Em muitas máquinas ele é a placa ou o furo escolhido, não quilos;
 * [kgPorUnidade] é a estimativa da pessoa para converter, e null quando ela não sabe.
 */
data class LoadUnit(val emUnidades: Boolean = false, val kgPorUnidade: Double? = null) {
    val symbol: String get() = if (emUnidades) "un." else "kg"

    /** Null se o número está em unidades e não há estimativa. */
    fun toKg(carga: Double): Double? = if (emUnidades) kgPorUnidade?.let { carga * it } else carga
}

/** Um exercício dentro de um treino, com a prescrição própria daquele treino. */
data class WorkoutExerciseRef(
    val exercicioId: String,
    val series: Int = DEFAULT_SERIES,
    val repeticoes: String = DEFAULT_REPETICOES,
    val carga: Double? = null,
    val descansoSegundos: Int = DEFAULT_DESCANSO,
    val observacoes: String? = null,
    val unidade: LoadUnit = LoadUnit()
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
