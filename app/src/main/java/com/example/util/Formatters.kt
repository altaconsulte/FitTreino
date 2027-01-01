package com.example.util

import com.example.model.ComboPosition
import com.example.model.LoadUnit
import com.example.model.WorkoutExerciseRef
import java.text.Normalizer
import java.util.Locale
import kotlin.math.roundToLong

/** Limites aplicados tanto aos formulários quanto aos dados importados. */
object Limits {
    val SERIES = 1..50
    val REPETICOES = 1..9999
    val DESCANSO_SEGUNDOS = 0..3600
    const val CARGA_MAX = 5000.0
    const val REFERENCIA_CHARS = 200
    const val OBSERVACAO_CHARS = 1000
    const val MENSAGEM_CHARS = 60_000 // o WhatsApp corta por volta de 65 mil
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

fun cargaLabel(carga: Double?, unidade: LoadUnit = LoadUnit()): String =
    if (carga != null && carga > 0) "${carga.formatCarga()} ${unidade.symbol}" else if (unidade.cardio) "–" else "Livre"

/** Nome do campo ao lado das repetições. */
fun LoadUnit.fieldLabel(): String = if (cardio) "Km" else if (emUnidades) "Unidades" else "Peso (kg)"

/** "10-12", ou "20 min" no cardio. */
fun WorkoutExerciseRef.repsLabel(): String =
    if (unidade.cardio && repeticoes.all { it.isDigit() }) "$repeticoes min" else repeticoes

/** Nos exercícios combinados só há intervalo depois do último. */
fun WorkoutExerciseRef.intervalLabel(position: ComboPosition?): String = when {
    position != null && !position.isLast -> "sem"
    descansoSegundos == 0 -> "–"
    else -> "${descansoSegundos}s"
}

/** "≈ 25 kg", ou null se o peso já está em quilos ou não há estimativa. */
fun estimatedKgLabel(carga: Double?, unidade: LoadUnit): String? =
    carga?.takeIf { it > 0 && unidade.emUnidades }?.let(unidade::toKg)?.let { "≈ ${it.formatCarga()} kg" }

/** 4870.0 -> "4.870" */
fun wholeNumber(value: Double): String = String.format(PT_BR, "%,.0f", value)

private val PT_BR = Locale.forLanguageTag("pt-BR")

fun plural(count: Int, singular: String, plural: String): String =
    "$count ${if (count == 1) singular else plural}"

private val ACCENTS = Regex("\\p{Mn}+")

/** Para comparar sem diferenciar maiúsculas e acentos: "João " -> "joao" */
fun String.normalizedForSearch(): String =
    Normalizer.normalize(trim(), Normalizer.Form.NFD).replace(ACCENTS, "").lowercase()
