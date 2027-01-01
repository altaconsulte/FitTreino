package com.example.model

import java.util.UUID

/**
 * O que o número do peso significa. Em muitas máquinas ele é a placa ou o furo escolhido, não quilos;
 * [kgPorUnidade] é a estimativa da pessoa para converter, e null quando ela não sabe.
 */
data class LoadUnit(
    val emUnidades: Boolean = false,
    val kgPorUnidade: Double? = null,
    /** Exercício medido em tempo: as repetições são minutos e o peso é a distância em km. */
    val cardio: Boolean = false
) {
    val symbol: String get() = if (cardio) "km" else if (emUnidades) "un." else "kg"

    /** Null se o número é distância, ou está em unidades e não há estimativa. */
    fun toKg(carga: Double): Double? = when {
        cardio -> null
        emUnidades -> kgPorUnidade?.let { carga * it }
        else -> carga
    }

    companion object {
        val CARDIO = LoadUnit(cardio = true)
    }
}

/** Um exercício dentro de um treino, com a prescrição própria daquele treino. */
data class WorkoutExerciseRef(
    val exercicioId: String,
    val series: Int = DEFAULT_SERIES,
    val repeticoes: String = DEFAULT_REPETICOES,
    val carga: Double? = null,
    val descansoSegundos: Int = DEFAULT_DESCANSO,
    val observacoes: String? = null,
    val unidade: LoadUnit = LoadUnit(),
    /** Vizinhos com o mesmo número são feitos em sequência, sem intervalo (bi-set). */
    val combo: Int? = null
) {
    /** Entre peso e distância o número muda de sentido, então ele não é aproveitado. */
    fun withUnit(unit: LoadUnit): WorkoutExerciseRef = when {
        unit.cardio == unidade.cardio -> copy(unidade = unit)
        unit.cardio -> copy(
            unidade = unit,
            carga = null,
            repeticoes = repeticoes.takeIf { it != DEFAULT_REPETICOES }?.let { Regex("\\d+").find(it)?.value } ?: DEFAULT_MINUTOS
        )
        else -> copy(unidade = unit, carga = null)
    }

    companion object {
        const val DEFAULT_SERIES = 3
        const val DEFAULT_REPETICOES = "10-12"
        const val DEFAULT_MINUTOS = "20"
        const val DEFAULT_DESCANSO = 60

        /** Ponto de partida de um exercício recém-escolhido: cardio já vem em minutos e distância. */
        fun forExercise(exercise: Exercise): WorkoutExerciseRef =
            if (exercise.grupoMuscular == MuscleGroup.CARDIO) {
                WorkoutExerciseRef(exercise.id, series = 1, repeticoes = DEFAULT_MINUTOS, descansoSegundos = 0, unidade = LoadUnit.CARDIO)
            } else {
                WorkoutExerciseRef(exercise.id)
            }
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
    val registros: List<WorkoutSession> = emptyList(),
    val medidas: List<BodyRecord> = emptyList()
)
