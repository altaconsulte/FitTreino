package com.example.model

/** Lugar de um exercício entre os que são feitos em sequência, sem intervalo. */
data class ComboPosition(val index: Int, val size: Int) {
    val isFirst: Boolean get() = index == 0

    /** Só depois do último há intervalo. */
    val isLast: Boolean get() = index == size - 1

    val name: String
        get() = when (size) {
            2 -> "Bi-set"
            3 -> "Tri-set"
            else -> "Série gigante"
        }
}

private fun List<WorkoutExerciseRef>.comboRuns(): List<IntRange> {
    val runs = mutableListOf<IntRange>()
    var start = 0
    while (start < size) {
        var end = start
        while (end + 1 < size && this[start].combo != null && this[end + 1].combo == this[start].combo) end++
        runs += start..end
        start = end + 1
    }
    return runs
}

/** A posição de cada exercício, ou null para os que são feitos sozinhos. */
fun List<WorkoutExerciseRef>.comboPositions(): List<ComboPosition?> =
    comboRuns().flatMap { run ->
        val count = run.last - run.first + 1
        run.map { if (count == 1) null else ComboPosition(it - run.first, count) }
    }

/** Une o exercício ao seguinte, ou separa os dois se já estão juntos. */
fun List<WorkoutExerciseRef>.toggleComboWithNext(index: Int): List<WorkoutExerciseRef> {
    if (index !in 0 until lastIndex) return this
    val runs = comboRuns()
    val left = runs.first { index in it }
    val right = runs.first { index + 1 in it }
    val free = (mapNotNull { it.combo }.maxOrNull() ?: 0) + 1
    val changed = if (left == right) index + 1..left.last else left.first..right.last
    return mapIndexed { i, ref -> if (i in changed) ref.copy(combo = free) else ref }.withCleanCombos()
}

/** Renumera os grupos e solta quem ficou sozinho ou longe do seu par depois de mover ou remover. */
fun List<WorkoutExerciseRef>.withCleanCombos(): List<WorkoutExerciseRef> {
    var next = 0
    return comboRuns().flatMap { run ->
        val combo = if (run.first == run.last) null else ++next
        run.map { this[it].copy(combo = combo) }
    }
}
