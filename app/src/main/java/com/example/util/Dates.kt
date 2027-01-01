package com.example.util

import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

// java.time exigiria Android 8 ou superior. Datas circulam como texto "aaaa-mm-dd" e são
// convertidas sempre em UTC, para o fuso do aparelho não trocar o dia.
private val UTC: TimeZone = TimeZone.getTimeZone("UTC")
private val PT_BR = Locale.forLanguageTag("pt-BR")

const val MINUTES_IN_DAY = 24 * 60

private fun format(pattern: String, locale: Locale = Locale.US, zone: TimeZone = UTC) =
    SimpleDateFormat(pattern, locale).apply {
        timeZone = zone
        isLenient = false
    }

fun todayIso(): String = format("yyyy-MM-dd", zone = TimeZone.getDefault()).format(Date())

fun nowMinutes(): Int = Calendar.getInstance().let { it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE) }

/** Meia-noite UTC do dia, como o seletor de datas espera, ou null se a data não existe. */
fun isoToUtcMillis(iso: String): Long? =
    if (!iso.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) {
        null
    } else {
        try {
            format("yyyy-MM-dd").parse(iso)?.time
        } catch (_: ParseException) {
            null
        }
    }

fun utcMillisToIso(millis: Long): String = format("yyyy-MM-dd").format(Date(millis))

/** "2026-12-27" -> "27/12/2026" */
fun formatDate(iso: String): String = iso.split("-").reversed().joinToString("/")

/** "2026-12-27" -> "dom, 27/12/2026" */
fun formatDateWithWeekday(iso: String): String {
    val millis = isoToUtcMillis(iso) ?: return iso
    return "${format("EEE", PT_BR).format(Date(millis)).trimEnd('.')}, ${formatDate(iso)}"
}

/** 1110 -> "18:30" */
fun formatTime(minutes: Int): String = String.format(Locale.US, "%02d:%02d", minutes / 60, minutes % 60)

/** 45 -> "45min", 75 -> "1h15" */
fun formatDuration(minutes: Int): String = when {
    minutes < 60 -> "${minutes}min"
    minutes % 60 == 0 -> "${minutes / 60}h"
    else -> String.format(Locale.US, "%dh%02d", minutes / 60, minutes % 60)
}

private const val DAY_MILLIS = 86_400_000L

/** "2026-12-27" -> "2026-12" */
fun monthOf(iso: String): String = iso.take(7)

/** "2026-12" e 1 -> "2027-01" */
fun shiftMonth(month: String, by: Int): String {
    val total = month.take(4).toInt() * 12 + month.drop(5).toInt() - 1 + by
    return String.format(Locale.US, "%04d-%02d", total / 12, total % 12 + 1)
}

/** "2026-12" -> "dezembro de 2026" */
fun monthLabel(month: String): String =
    isoToUtcMillis("$month-01")?.let { format("MMMM", PT_BR).format(Date(it)) + " de " + month.take(4) } ?: month

/** Os dias do mês em ordem, com null nas casas vazias antes do dia 1. A semana começa no domingo. */
fun monthCells(month: String): List<String?> {
    val first = isoToUtcMillis("$month-01") ?: return emptyList()
    val next = isoToUtcMillis("${shiftMonth(month, 1)}-01") ?: return emptyList()
    val blanks = Math.floorMod(first / DAY_MILLIS + 4, 7L).toInt() // 1/1/1970 foi uma quinta-feira
    return List(blanks) { null } + (0 until (next - first) / DAY_MILLIS).map { utcMillisToIso(first + it * DAY_MILLIS) }
}

/** Dias de [from] até [to]; negativo se [to] vem antes. */
fun daysBetween(from: String, to: String): Long? {
    val start = isoToUtcMillis(from) ?: return null
    val end = isoToUtcMillis(to) ?: return null
    return (end - start) / DAY_MILLIS
}
