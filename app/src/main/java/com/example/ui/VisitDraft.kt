package com.example.ui

import com.example.model.Exercise
import com.example.model.ExerciseLog
import com.example.model.SetLog
import com.example.model.Workout
import com.example.model.WorkoutExerciseRef
import com.example.util.Limits
import com.example.util.formatCarga
import com.example.util.parseCarga

/** Texto digitado em uma série, separado do valor salvo para o campo poder ficar vazio ou incompleto. */
data class SetDraft(val reps: String = "", val carga: String = "") {
    fun toLog() = SetLog(reps.toIntOrNull()?.takeIf { it in Limits.REPETICOES }, parseCarga(carga))
}

data class ExerciseDraft(
    val exercicioId: String,
    val nome: String,
    val sets: List<SetDraft>,
    val ref: WorkoutExerciseRef? = null
)

/** Cargas da visita em edição. */
data class VisitLogDraft(
    val treinoId: String? = null,
    val treinoNome: String = "",
    val exercicios: List<ExerciseDraft> = emptyList()
) {
    /** Só o que foi preenchido: séries e exercícios em branco não são gravados. */
    fun toLogs(): List<ExerciseLog> = exercicios
        .map { draft -> ExerciseLog(draft.exercicioId, draft.nome, draft.sets.map { it.toLog() }.filterNot { it.isEmpty }) }
        .filter { it.series.isNotEmpty() }

    fun updateExercise(index: Int, change: (ExerciseDraft) -> ExerciseDraft): VisitLogDraft =
        copy(exercicios = exercicios.mapIndexed { i, draft -> if (i == index) change(draft) else draft })

    companion object {
        /**
         * Uma linha para cada série planejada, com o que já foi anotado. Anotações de exercícios que
         * não estão no treino continuam no fim da lista, para nada se perder ao trocar de treino.
         */
        fun from(workout: Workout?, logs: List<ExerciseLog>, exercises: List<Exercise>, fallbackName: String = ""): VisitLogDraft {
            val names = exercises.associate { it.id to it.nome }
            val remaining = logs.toMutableList()
            fun setsOf(log: ExerciseLog?) = log?.series.orEmpty()
                .map { SetDraft(it.repeticoes?.toString().orEmpty(), it.carga?.formatCarga().orEmpty()) }

            val planned = workout?.exercicios.orEmpty().mapNotNull { ref ->
                val log = remaining.find { it.exercicioId == ref.exercicioId }?.also { remaining.remove(it) }
                val name = names[ref.exercicioId] ?: log?.nome ?: return@mapNotNull null
                val sets = setsOf(log)
                ExerciseDraft(ref.exercicioId, name, sets + List((ref.series - sets.size).coerceAtLeast(0)) { SetDraft() }, ref)
            }
            val others = remaining.map { ExerciseDraft(it.exercicioId, names[it.exercicioId] ?: it.nome, setsOf(it)) }
            return VisitLogDraft(workout?.id, workout?.nome ?: fallbackName, planned + others)
        }
    }
}
