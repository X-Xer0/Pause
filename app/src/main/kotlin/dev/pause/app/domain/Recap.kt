package dev.pause.app

import java.time.LocalDate

data class Recap(
    val days: List<Int?>,
    val correction: Int,
    val seconds: Int,
    val longestSeconds: Int,
    val ranking: List<Pair<Source, Int>>,
    val peakDates: List<LocalDate>,
) {
    val total = days.filterNotNull().sum()
    val daysRecorded = days.count { it != null }
}

fun History.recap(): Recap {
    val days = week.map { it?.day }
    val known = days.filterNotNull()
    val peak = known.maxOfOrNull { it.total } ?: 0
    return Recap(
        days = days.map { it?.total },
        correction = known.sumOf { it.correction },
        seconds = known.sumOf { it.seconds },
        longestSeconds = known.maxOfOrNull { it.longestSeconds } ?: 0,
        ranking = Source.entries.map { source -> source to known.sumOf { it.count(source) } }
            .filter { it.second > 0 }.sortedByDescending { it.second },
        peakDates = days.mapIndexedNotNull { index, day ->
            if (peak > 0 && day?.total == peak) date.minusDays(6L - index) else null
        }
    )
}
