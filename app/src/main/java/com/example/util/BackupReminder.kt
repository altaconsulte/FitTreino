package com.example.util

private const val MIN_RECORDS = 3
private const val DAYS_BETWEEN_BACKUPS = 30L
private const val SNOOZE_DAYS = 15L

/**
 * Se está na hora de lembrar do backup: há registros que valem a pena guardar, o último backup é
 * antigo ou não existe, e algo foi anotado desde então. Datas em "aaaa-mm-dd".
 */
fun needsBackup(recordDates: List<String>, lastBackup: String?, snoozedOn: String?, today: String): Boolean {
    // Data no futuro (relógio do celular corrigido depois) não pode silenciar o aviso para sempre
    fun recent(date: String?, days: Long) = date?.let { daysBetween(it, today) }?.let { it in 0 until days } == true
    return recordDates.size >= MIN_RECORDS &&
        !recent(lastBackup, DAYS_BETWEEN_BACKUPS) &&
        !recent(snoozedOn, SNOOZE_DAYS) &&
        (lastBackup == null || recordDates.any { it >= lastBackup })
}
