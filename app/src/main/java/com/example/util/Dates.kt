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
