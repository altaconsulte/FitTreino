package com.example.util

import com.example.model.ExerciseLog
import com.example.model.SetLog
import com.example.model.Visit
import com.example.model.WorkoutExerciseRef

enum class ProgressMetric(val label: String, val unit: String) {
    CARGA("Peso máximo", "kg"),
    UM_RM("1RM estimado", "kg"),
    VOLUME("Volume", "kg"),
    REPETICOES("Repetições", "rep.")
}

/** Acima disso a estimativa de 1RM deixa de ser confiável. */
private const val MAX_REPS_FOR_1RM = 12

/** Valor da visita na medida escolhida, ou null se os dados anotados não permitem calcular. */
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

data class ProgressPoint(val visit: Visit, val log: ExerciseLog, val value: Double)

/** Da visita mais antiga para a mais recente. */
fun progressOf(visits: List<Visit>, exerciseId: String, metric: ProgressMetric): List<ProgressPoint> =
    visits.sortedWith(compareBy({ it.data }, { it.inicio })).flatMap { visit ->
        visit.cargas
            .filter { it.exercicioId == exerciseId }
            .mapNotNull { log -> log.valueOf(metric)?.let { ProgressPoint(visit, log, it) } }
    }

fun SetLog.label(): String = when {
    repeticoes != null && carga != null -> "$repeticoes×${carga.formatCarga()} kg"
    repeticoes != null -> "$repeticoes rep."
    carga != null -> "${carga.formatCarga()} kg"
    else -> ""
}

fun ExerciseLog.label(): String = series.joinToString(", ") { it.label() }

/** Valores mostrados em cinza nos campos vazios, para a pessoa não precisar lembrar. */
data class LoadSuggestion(val source: String, private val sets: List<SetLog>, private val plannedReps: String? = null) {
    fun setAt(index: Int): SetLog = sets.getOrNull(index) ?: sets.lastOrNull() ?: SetLog()
    fun repsText(index: Int): String = plannedReps ?: setAt(index).repeticoes?.toString() ?: "–"
    fun cargaText(index: Int): String = setAt(index).carga?.formatCarga() ?: "–"
}

/**
 * Última vez que o exercício foi anotado, ou o planejado no treino. Só considera visitas com a mesma
 * referência: para um personal, a carga de um aluno não serve de sugestão para outro.
 */
fun suggestLoads(
    exerciseId: String,
    ref: WorkoutExerciseRef?,
    visits: List<Visit>,
    current: Visit
): LoadSuggestion? {
    val reference = current.referencia.normalizedForSearch()
    visits
        .filter { it.id != current.id && it.data <= current.data && it.referencia.normalizedForSearch() == reference }
        .sortedWith(compareByDescending<Visit> { it.data }.thenByDescending { it.inicio })
        .forEach { visit ->
            val log = visit.cargas.find { it.exercicioId == exerciseId }
            if (log != null) return LoadSuggestion("última vez, ${formatDate(visit.data)}", log.series)
        }
    if (ref == null) return null
    val reps = Regex("\\d+").find(ref.repeticoes)?.value?.toIntOrNull()
    return LoadSuggestion("planejado no treino", listOf(SetLog(reps, ref.carga)), ref.repeticoes)
}
