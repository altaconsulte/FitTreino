package com.example.util

import com.example.model.ExerciseLog
import com.example.model.WorkoutSession

enum class ReportPeriod(val label: String, val days: Int?) {
    MES("30 dias", 30),
    TRIMESTRE("90 dias", 90),
    TUDO("Tudo", null);

    fun filter(sessions: List<WorkoutSession>, today: String = todayIso()): List<WorkoutSession> {
        val end = isoToUtcMillis(today)
        if (days == null || end == null) return sessions
        val start = utcMillisToIso(end - (days - 1) * 86_400_000L)
        return sessions.filter { it.data >= start }
    }
}

/** Valores de um exercício, do treino mais antigo para o mais recente. */
data class ExerciseEvolution(val nome: String, val metric: ProgressMetric, val values: List<Double>) {
    val valueLabel: String
        get() = listOf(values.first(), values.last()).distinct().joinToString(" → ") { it.formatCarga() } + " ${metric.unit}"

    /** Vazio quando só há um registro. */
    val changeLabel: String
        get() {
            val change = values.last() - values.first()
            return when {
                values.size < 2 -> ""
                change == 0.0 -> "igual"
                change > 0 -> "+${change.formatCarga()} ${metric.unit}"
                else -> "−${(-change).formatCarga()} ${metric.unit}"
            }
        }
}

/** Resumo dos treinos feitos, usado tanto na mensagem quanto na página em imagem. */
data class TrainingReport(
    /** Nome do treino quando o relatório é de um só; null se mistura vários. */
    val treino: String?,
    /** Do mais antigo para o mais recente. Nunca vazia. */
    val sessions: List<WorkoutSession>,
    /** Exercícios mais treinados primeiro. */
    val evolution: List<ExerciseEvolution>
) {
    val period: String = listOf(sessions.first().data, sessions.last().data).distinct().joinToString(" a ", transform = ::formatDate)
    val setCount: Int = sessions.sumOf { it.setCount() }
    val volume: Double = sessions.sumOf { it.volume() }
    val setsWithoutKg: Int = sessions.sumOf { it.setsWithoutKg() }
}

fun WorkoutSession.setCount(): Int = exercicios.sumOf { it.series.size }

fun WorkoutSession.setsWithoutKg(): Int = exercicios.sumOf { it.setsWithoutKg() }

fun WorkoutSession.volume(): Double = exercicios.sumOf { it.valueOf(ProgressMetric.VOLUME) ?: 0.0 }

/** [exerciseNames] traz os nomes atuais, que prevalecem sobre os guardados. Null se não há treinos. */
fun trainingReport(
    sessions: List<WorkoutSession>,
    exerciseNames: Map<String, String> = emptyMap(),
    treino: String? = null
): TrainingReport? {
    if (sessions.isEmpty()) return null
    val renamed = sessions
        .sortedWith(compareBy({ it.data }, { it.inicio }))
        .map { session ->
            session.copy(exercicios = session.exercicios.map { it.copy(nome = exerciseNames[it.exercicioId] ?: it.nome) })
        }
    val evolution = renamed.flatMap(WorkoutSession::exercicios)
        .distinctBy(ExerciseLog::exercicioId)
        .mapNotNull { log ->
            // Quilos, ou unidades se houver mais treinos com elas. Exercício sem peso evolui em repetições
            fun evolution(metric: ProgressMetric) = progressOf(renamed, log.exercicioId, metric)
                .takeIf { it.isNotEmpty() }
                ?.let { points -> ExerciseEvolution(log.nome, metric, points.map { it.value }) }
            listOf(ProgressMetric.CARGA, ProgressMetric.UNIDADES).mapNotNull(::evolution).maxByOrNull { it.values.size }
                ?: evolution(ProgressMetric.REPETICOES)
                ?: evolution(ProgressMetric.MINUTOS)
                ?: evolution(ProgressMetric.DISTANCIA)
        }
        .sortedWith(compareByDescending<ExerciseEvolution> { it.values.size }.thenBy { it.nome.lowercase() })
    return TrainingReport(treino ?: renamed.map { it.treinoNome }.distinct().singleOrNull(), renamed, evolution)
}

/** Relatório só em texto, para enviar como mensagem. */
fun TrainingReport.toMessage(maxChars: Int = Limits.MENSAGEM_CHARS): String {
    val header = buildString {
        appendLine("Histórico de treinos")
        treino?.let { appendLine("Treino: $it") }
        appendLine("Período: $period")
        appendLine(plural(sessions.size, "treino feito", "treinos feitos"))
        appendLine()
        appendLine("Evolução")
        evolution.forEach {
            append("${it.nome}: ${it.valueLabel}")
            appendLine(if (it.changeLabel.isEmpty()) "" else " (${it.changeLabel})")
        }
        appendLine()
        appendLine("Treinos feitos")
    }
    val entries = sessions.map { session ->
        buildString {
            append("Data ${formatDate(session.data)}, início ${formatTime(session.inicio)}")
            appendLine(if (treino == null) " (${session.treinoNome})" else "")
            session.exercicios.forEach { appendLine("${it.nome}: ${it.label()}") }
        }
    }
    // Se não couber em uma mensagem, ficam os mais recentes
    var used = header.length + 60
    val kept = entries.takeLastWhile { entry ->
        used += entry.length + 1
        used <= maxChars
    }
    val omitted = entries.size - kept.size
    val note = if (omitted > 0) plural(omitted, "treino mais antigo não coube", "treinos mais antigos não couberam") + "\n\n" else ""
    return (header + note + kept.joinToString("\n")).trimEnd()
}

/** "Total: 4.870 kg", dizendo quando é estimado e o que ficou de fora por estar em unidades. */
fun WorkoutSession.weightSummary(): String? {
    val total = volume()
    val missing = setsWithoutKg()
    val estimated = exercicios.any { it.unidade.emUnidades && it.valueOf(ProgressMetric.VOLUME) != null }
    return listOfNotNull(
        if (total > 0) "Total: ${wholeNumber(total)} kg" + (if (estimated) " (estimado)" else "") else null,
        if (missing > 0) plural(missing, "série em unidades, sem kg", "séries em unidades, sem kg") else null
    ).joinToString(" · ").ifEmpty { null }
}
