package com.example.model

import com.example.util.Limits
import com.example.util.formatCarga
import com.example.util.parseCarga

/** Texto dos campos de uma série, que pode ficar vazio ou incompleto durante a digitação. */
data class SetDraft(val reps: String = "", val carga: String = "") {
    fun toLog() = SetLog(reps.toIntOrNull()?.takeIf { it in Limits.REPETICOES }, parseCarga(carga))
}

/** [planned] é o que o treino previa ao iniciar; serve para saber o que a pessoa mudou. */
data class ActiveExercise(
    val exercicioId: String,
    val nome: String,
    val planned: SetDraft,
    val sets: List<SetDraft>,
    val skipped: Boolean = false,
    val unidade: LoadUnit = LoadUnit()
) {
    fun doneSets(): List<SetLog> = if (skipped) emptyList() else sets.map { it.toLog() }.filterNot { it.isEmpty }

    fun withUnit(unit: LoadUnit): ActiveExercise =
        if (unit.cardio == unidade.cardio) {
            copy(unidade = unit)
        } else {
            copy(unidade = unit, planned = planned.copy(carga = ""), sets = sets.map { it.copy(carga = "") })
        }

    /**
     * O exercício no treino com as repetições e o peso da última série feita. Se ela saiu como
     * planejada, nada muda: uma faixa como "10-12" não vira "10" sozinha.
     */
    fun nextPlan(ref: WorkoutExerciseRef): WorkoutExerciseRef {
        val last = doneSets().lastOrNull() ?: return ref
        // Trocar kg por unidades vale para o treino mesmo que os números sejam os planejados
        val plan = ref.withUnit(unidade)
        if (last == planned.toLog() && unidade.cardio == ref.unidade.cardio) return plan
        return plan.copy(
            repeticoes = last.repeticoes?.let { reps ->
                // "45s" ou "20 min" mantêm a unidade; uma faixa como "10-12" vira o número feito
                val unit = Regex("\\d+(\\s*\\p{L}+)").matchEntire(ref.repeticoes.trim())?.groupValues?.get(1)
                "$reps${unit.orEmpty()}"
            } ?: ref.repeticoes,
            carga = last.carga ?: plan.carga
        )
    }
}

/** Treino em andamento. */
data class ActiveWorkout(
    val treinoId: String,
    val treinoNome: String,
    val data: String,
    val inicio: Int,
    val exercicios: List<ActiveExercise>,
    val observacao: String = ""
) {
    fun logs(): List<ExerciseLog> = exercicios
        .map { ExerciseLog(it.exercicioId, it.nome, it.doneSets(), it.unidade) }
        .filter { it.series.isNotEmpty() }

    /** O treino com os valores que serão o ponto de partida da próxima vez. */
    fun nextPlan(workout: Workout): Workout {
        val byId = exercicios.associateBy { it.exercicioId }
        return workout.copy(exercicios = workout.exercicios.map { byId[it.exercicioId]?.nextPlan(it) ?: it })
    }

    fun updateExercise(index: Int, change: (ActiveExercise) -> ActiveExercise): ActiveWorkout =
        copy(exercicios = exercicios.mapIndexed { i, exercise -> if (i == index) change(exercise) else exercise })

    companion object {
        /** Todas as séries já vêm preenchidas com o planejado. Exercícios que não existem mais ficam de fora. */
        fun from(workout: Workout, exercises: List<Exercise>, data: String, inicio: Int): ActiveWorkout {
            val names = exercises.associate { it.id to it.nome }
            return ActiveWorkout(
                treinoId = workout.id,
                treinoNome = workout.nome,
                data = data,
                inicio = inicio,
                exercicios = workout.exercicios.mapNotNull { ref ->
                    val name = names[ref.exercicioId] ?: return@mapNotNull null
                    // De uma faixa como "10-12", o primeiro número
                    val reps = Regex("\\d+").find(ref.repeticoes)?.value.orEmpty().take(4)
                    val planned = SetDraft(reps, ref.carga?.formatCarga().orEmpty())
                    ActiveExercise(ref.exercicioId, name, planned, List(ref.series) { planned }, unidade = ref.unidade)
                }
            )
        }
    }
}
