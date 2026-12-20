package dev.pause.app

import org.junit.Assert.*
import org.junit.Test

class CounterTest {
    private fun sample(limits: Limits = Limits(Mode.Pause)) = Counter(
        today = Day(10, 2, 6, 840, 360), sources = Source.entries.toSet(), tracking = true, limits = limits)

    @Test fun sampleDayHasOneSharedThreshold() {
        val first = sample().settle(Viewer.Profile, 1000, 720)
        assertEquals(19, first.today.total)
        assertEquals(Cue.None, first.cue(Viewer.Shorts, 1000, 720))
        val second = first.settle(Viewer.Shorts, 2000, 720)
        assertEquals(20, second.today.total)
        assertEquals(11, second.today.instagram)
        assertEquals(7, second.today.youtube)
        assertEquals(Cue.Pause, second.cue(Viewer.Web, 2000, 720))
        assertEquals(second, second.settle(Viewer.Web, 3000, 720))
    }

    @Test fun unverifiedOrDisabledInputsNeverInterruptOrCount() {
        val demo = sample(limits = Limits(Mode.Pause, 0))
        for (viewer in listOf(Viewer.Unknown, Viewer.Video, Viewer.Unclear)) {
            assertEquals(Cue.None, demo.cue(viewer, 0, 720))
            assertEquals(demo, demo.settle(viewer, 1000, 720))
        }
        for (disabled in listOf(demo.copy(sources = setOf(Source.Chrome)), demo.copy(tracking = false))) {
            assertEquals(disabled, disabled.settle(Viewer.Reels, 1000, 720))
            assertEquals(Cue.None, disabled.cue(Viewer.Reels, 1000, 720))
        }
    }

    @Test fun extensionHasExactExpiryAndKeepsCounting() {
        val demo = sample(limits = Limits(Mode.Pause, 0))
        assertEquals(Cue.Pause, demo.cue(Viewer.Profile, 1000, 0))
        val extended = demo.extend(Cue.Pause, 1000)
        assertEquals(Cue.None, extended.cue(Viewer.Profile, 120999, 2))
        assertEquals(19, extended.settle(Viewer.Web, 120999, 2).today.total)
        assertEquals(Cue.Pause, extended.cue(Viewer.Profile, 121000, 2))
    }

    @Test fun remindersAreDismissibleAndMixedFeedStaysOpen() {
        val demo = sample(limits = Limits(Mode.Remind, 18))
        assertEquals(Cue.Reminder, demo.cue(Viewer.Reels, 0, 12))
        assertEquals(Cue.None, demo.extend(Cue.Reminder, 0).cue(Viewer.Reels, 1000000, 12))
        val pause = demo.save(Limits(Mode.Pause, 18))
        assertEquals(Cue.Inline, pause.cue(Viewer.Home, 0, 120))
        assertEquals(19, pause.settle(Viewer.Home, 1, 120).today.total)
    }

    @Test fun quietHoursRespectBothBoundariesAcrossMidnight() {
        val limits = Limits(quiet = true)
        assertTrue(limits.isQuiet(22 * 60))
        assertTrue(limits.isQuiet(0))
        assertFalse(limits.isQuiet(7 * 60))
        assertFalse(limits.isQuiet(21 * 60 + 59))
        assertEquals(Cue.Quiet, sample(limits = limits).cue(Viewer.Shorts, 0, 0))
        assertEquals(Cue.None, sample(limits = limits).cue(Viewer.Shorts, 0, 700))
        val noon = limits.copy(start = 720, end = 780)
        assertTrue(noon.isQuiet(737))
        assertFalse(noon.isQuiet(0))
    }

    @Test fun correctionsCanBeUndoneWithoutErasingSubsequentVisits() {
        val demo = sample().correct(-1)
        assertEquals(18, demo.today.detected)
        assertEquals(17, demo.today.total)
        val more = demo.settle(Viewer.Shorts, 1000, 65)
        assertEquals(19, more.undo().today.total)
        assertEquals(7, more.undo().today.youtube)
        assertEquals(0, demo.correct(-100).today.total)
    }
}
