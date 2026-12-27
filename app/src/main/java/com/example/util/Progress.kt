package com.example.util

import com.example.model.ExerciseLog
import com.example.model.SetLog
import com.example.model.WorkoutSession

enum class ProgressMetric(val label: String, val unit: String) {
    CARGA("Peso máximo", "kg"),
    UM_RM("1RM estimado", "kg"),
    VOLUME("Volume", "kg"),
    REPETICOES("Repetições", "rep.")
}

/** Acima disso a estimativa de 1RM deixa de ser confiável. */
private const val MAX_REPS_FOR_1RM = 12

/** Valor do dia na medida escolhida, ou null se os dados anotados não permitem calcular. */
fun ExerciseLog.valueOf(metric: ProgressMetric): Double? = when (metric) {
    ProgressMetric.CARGA -> series.mapNotNull { it.carga }.filter { it > 0 }.maxOrNull()
    ProgressMetric.UM_RM -> series.mapNotNull { it.estimatedMax() }.maxOrNull()
    ProgressMetric.VOLUME -> series
        .sumOf { (it.repeticoes ?: 0) * (it.carga ?: 0.0) }
        .takeIf { it > 0 }
    ProgressMetric.REPETICOES -> series.mapNotNull { it.repeticoes }.maxOrNull()?.toDouble()
}

/** Fórmula de Epley. */
private fun SetLog.estimatedMax(): Double? {
    val reps = repeticoes ?: return null
    val load = carga?.takeIf { it > 0 } ?: return null
    return when (reps) {
        1 -> load
        in 2..MAX_REPS_FOR_1RM -> load * (1 + reps / 30.0)
        else -> null
    }
}

data class ProgressPoint(val session: WorkoutSession, val log: ExerciseLog, val value: Double)

/** Do treino mais antigo para o mais recente. */
fun progressOf(sessions: List<WorkoutSession>, exerciseId: String, metric: ProgressMetric): List<ProgressPoint> =
    sessions.sortedWith(compareBy({ it.data }, { it.inicio })).flatMap { session ->
        session.exercicios
            .filter { it.exercicioId == exerciseId }
            .mapNotNull { log -> log.valueOf(metric)?.let { ProgressPoint(session, log, it) } }
    }

fun SetLog.label(): String = when {
    repeticoes != null && carga != null -> "$repeticoes×${carga.formatCarga()} kg"
    repeticoes != null -> "$repeticoes rep."
    carga != null -> "${carga.formatCarga()} kg"
    else -> ""
}

fun ExerciseLog.label(): String = series.joinToString(", ") { it.label() }
