package com.example.util

import com.example.model.ExerciseLog
import com.example.model.LoadUnit
import com.example.model.SetLog
import com.example.model.WorkoutSession

enum class ProgressMetric(val label: String, val unit: String) {
    CARGA("Peso máximo", "kg"),
    UNIDADES("Unidades", "un."),
    UM_RM("1RM estimado", "kg"),
    VOLUME("Volume", "kg"),
    REPETICOES("Repetições", "rep."),
    MINUTOS("Tempo", "min"),
    DISTANCIA("Distância", "km")
}

/** Acima disso a estimativa de 1RM deixa de ser confiável. */
private const val MAX_REPS_FOR_1RM = 12

/** Valor do dia na medida escolhida, ou null se os dados anotados não permitem calcular. */
fun ExerciseLog.valueOf(metric: ProgressMetric): Double? = when (metric) {
    ProgressMetric.CARGA -> series.mapNotNull { it.kg(unidade) }.maxOrNull()
    ProgressMetric.UNIDADES -> series.mapNotNull { it.carga }.filter { it > 0 }.maxOrNull().takeIf { unidade.emUnidades }
    ProgressMetric.UM_RM -> series.mapNotNull { it.estimatedMax(unidade) }.maxOrNull()
    ProgressMetric.VOLUME -> series
        .sumOf { (it.repeticoes ?: 0) * (it.kg(unidade) ?: 0.0) }
        .takeIf { it > 0 }
    ProgressMetric.REPETICOES -> series.mapNotNull { it.repeticoes }.maxOrNull()?.toDouble().takeIf { !unidade.cardio }
    ProgressMetric.MINUTOS -> series.sumOf { it.repeticoes ?: 0 }.toDouble().takeIf { it > 0 && unidade.cardio }
    ProgressMetric.DISTANCIA -> series.sumOf { it.carga ?: 0.0 }.takeIf { it > 0 && unidade.cardio }
}

private fun SetLog.kg(unidade: LoadUnit): Double? = carga?.takeIf { it > 0 }?.let(unidade::toKg)

/** Séries com peso em unidades sem estimativa: não dá para somar em quilos. */
fun ExerciseLog.setsWithoutKg(): Int =
    if (unidade.emUnidades && unidade.kgPorUnidade == null) series.count { (it.carga ?: 0.0) > 0 } else 0

/** Fórmula de Epley. */
private fun SetLog.estimatedMax(unidade: LoadUnit): Double? {
    val reps = repeticoes ?: return null
    val load = kg(unidade) ?: return null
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

fun SetLog.label(unidade: LoadUnit = LoadUnit()): String = when {
    unidade.cardio -> listOfNotNull(repeticoes?.let { "$it min" }, carga?.let { "${it.formatCarga()} km" }).joinToString(" · ")
    repeticoes != null && carga != null -> "$repeticoes×${carga.formatCarga()} ${unidade.symbol}"
    repeticoes != null -> "$repeticoes rep."
    carga != null -> "${carga.formatCarga()} ${unidade.symbol}"
    else -> ""
}

fun ExerciseLog.label(): String = series.joinToString(", ") { it.label(unidade) } +
    unidade.kgPorUnidade?.takeIf { unidade.emUnidades }?.let { " (1 un. ≈ ${it.formatCarga()} kg)" }.orEmpty()
