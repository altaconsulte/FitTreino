package com.example.util

import com.example.model.Exercise
import com.example.model.WorkoutExerciseRef
import java.util.Locale
import kotlin.math.roundToLong

/** Limites aplicados tanto aos formulários quanto aos dados importados. */
object Limits {
    val SERIES = 1..50
    val DESCANSO_SEGUNDOS = 0..3600
    const val CARGA_MAX = 5000.0
}

/** 50.0 -> "50", 12.5 -> "12,5" */
fun Double.formatCarga(): String {
    val cents = (this * 100).roundToLong()
    return String.format(Locale.US, "%d.%02d", cents / 100, cents % 100)
        .trimEnd('0')
        .trimEnd('.')
        .replace('.', ',')
}

/** Aceita vírgula ou ponto. Descarta NaN, infinito e negativos, que o JSON não consegue gravar. */
fun parseCarga(text: String): Double? =
    text.trim().replace(',', '.').toDoubleOrNull().sanitizeCarga()

fun Double?.sanitizeCarga(): Double? =
    this?.takeIf { it.isFinite() && it >= 0 }?.coerceAtMost(Limits.CARGA_MAX)

fun cargaLabel(carga: Double?): String =
    if (carga != null && carga > 0) "${carga.formatCarga()} kg" else "Livre"

fun formatClock(totalSeconds: Int): String =
    String.format(Locale.ROOT, "%d:%02d", totalSeconds / 60, totalSeconds % 60)

fun plural(count: Int, singular: String, plural: String): String =
    "$count ${if (count == 1) singular else plural}"

// Valores efetivos de um exercício dentro de um treino (personalização > biblioteca > padrão)
fun WorkoutExerciseRef.seriesFor(exercise: Exercise?): Int =
    (seriesOverride ?: exercise?.series ?: 3).coerceIn(Limits.SERIES)

fun WorkoutExerciseRef.repeticoesFor(exercise: Exercise?): String =
    repeticoesOverride ?: exercise?.repeticoes ?: "10-12"

fun WorkoutExerciseRef.cargaFor(exercise: Exercise?): Double? = cargaOverride ?: exercise?.carga

fun WorkoutExerciseRef.descansoFor(exercise: Exercise?): Int =
    (descansoOverride ?: exercise?.descansoSegundos ?: 60).coerceIn(Limits.DESCANSO_SEGUNDOS)
