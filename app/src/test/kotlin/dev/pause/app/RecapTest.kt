package dev.pause.app

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class RecapTest {
    private val end = LocalDate.of(2026, 1, 3)

    @Test fun weekKeepsCorrectionsSeparateFromSourcesAndExcludesOtherDates() {
        val history = History(end, mapOf(
            end to Record(Day(1, 2, 3, 150, 41, correction = -2)),
            end.minusDays(6) to Record(Day(5, 1, 2, 290, 123, correction = 1)),
            end.minusDays(1) to Record(),
            end.minusDays(7) to Record(Day(100, 0, 0, 999, 888)),
            end.plusDays(1) to Record(Day(100, 0, 0, 999, 888)),
        ))
        val recap = history.recap()
        assertEquals(13, recap.total)
        assertEquals(-1, recap.correction)
        assertEquals(440, recap.seconds)
        assertEquals(123, recap.longestSeconds)
        assertEquals(3, recap.daysRecorded)
        assertEquals(listOf(9, null, null, null, null, 0, 4), recap.days)
        assertEquals(listOf(Source.Instagram to 6, Source.YouTube to 5, Source.Chrome to 3), recap.ranking)
        assertEquals(listOf(end.minusDays(6)), recap.peakDates)
    }

    @Test fun manualCountsHaveNoImpliedSourceAndTiedDaysShareThePeak() {
        val day = Record(emptyDay.adjust(3))
        val recap = History(end, mapOf(end to day, end.minusDays(1) to day)).recap()
        assertTrue(recap.ranking.isEmpty())
        assertEquals(6, recap.total)
        assertEquals(listOf(end.minusDays(1), end), recap.peakDates)
    }

    @Test fun zeroAndAbsentDataDoNotInventAPeak() {
        for (rows in listOf(emptyMap(), mapOf(end to Record()))) {
            val recap = History(end, rows).recap()
            assertTrue(recap.peakDates.isEmpty())
            assertEquals(rows.size, recap.daysRecorded)
        }
    }
}
