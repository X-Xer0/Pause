package dev.pause.app

import java.time.LocalDate
import kotlin.math.roundToInt

fun Set<Source>.mask() = sumOf { 1 shl it.ordinal }
fun sources(mask: Int) = Source.entries.filterTo(mutableSetOf()) { mask and (1 shl it.ordinal) != 0 }

data class Record(
    val day: Day = emptyDay,
    val observedSeconds: Int = 0,
    val sourceMask: Int = 0,
    val previousCorrection: Int? = null,
    val reminded: Boolean = false,
) {
    fun include(mask: Int) = copy(sourceMask = if (sourceMask == 0 || sourceMask == mask) mask else -1)
    fun adequate(mask: Int) = mask > 0 && sourceMask == mask && observedSeconds >= 20 * 3600
}

data class History(val date: LocalDate, val rows: Map<LocalDate, Record>) {
    val today get() = rows[date] ?: Record()
    val week get() = (6 downTo 0).map { rows[date.minusDays(it.toLong())] }

    fun review(mask: Int): Pair<Int, Int?>? {
        // Only complete, adjacent weeks under the same selection are comparable.
        val recent = (1L..14L).map { rows[date.minusDays(it)]?.takeIf { r -> r.adequate(mask) }?.day }
        val last = recent.take(7).filterNotNull()
        if (last.size != 7) return null
        val previous = recent.drop(7).filterNotNull()
        val minutes = if (previous.size == 7) (last.sumOf { it.seconds } - previous.sumOf { it.seconds }) / 60 else null
        return (last.map { it.total }.sorted()[3] * .9).roundToInt() to minutes
    }
}
