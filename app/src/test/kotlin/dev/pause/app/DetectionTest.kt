package dev.pause.app

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class DetectionTest {
    private val a = Observation(Viewer.Home, 1)
    private val b = Observation(Viewer.Reels, 2)
    private val counter = Counter(tracking = true, limits = Limits(Mode.Pause, 0), approved = setOf(Source.Instagram))

    @Test fun showsPendingImmediatelyAndWakesAtTheDeadlineEvenAfterALateEvent() {
        val d = Dwell()
        assertFalse(d.sample(b, 30))
        assertTrue(d.pending)
        assertFalse(d.sample(b, 1025))
        assertEquals(1030L, d.nextCheckAt)
        assertTrue(d.sample(b, 1030))
        assertFalse(d.pending)
        assertFalse(d.sample(b, 1200))
        assertFalse(d.pending)
        assertFalse(d.sample(a, 1250))
        assertTrue(d.pending)
        assertFalse(d.sample(a, 1280, covered = true))
        assertFalse(d.pending)
        assertFalse(d.sample(a.copy(key = null), 1390))
        assertFalse(d.pending)
    }

    @Test fun firstClipAfterAnAdIsRecheckedWithoutAnotherSwipe() {
        for (viewer in listOf(Viewer.Reels, Viewer.Shorts)) {
            val d = Dwell()
            val first = Observation(viewer, 1)
            val second = Observation(viewer, 2)
            val third = Observation(viewer, 3)
            var count = 0
            fun sample(item: Observation?, now: Long) {
                if (d.sample(item, now)) count++
            }
            sample(first, 0)
            sample(first, 1000)
            sample(second, 1200)
            sample(second, 2200)
            assertEquals(2, count)
            // No further accessibility events. The only reads are those requested by the detector.
            d.gap(2300, ad = true)
            var now = 2300L
            while (now < 8500) {
                val next = d.nextCheckAt ?: break
                assertTrue(next > now)
                now = next
                when {
                    now < 6200 -> d.gap(now, ad = true)
                    now < 6550 -> sample(null, now) // controls still loading
                    else -> sample(third, now)
                }
                assertEquals(if (now < 7550) 2 else 3, count)
            }
            assertEquals(3, count)
            sample(third, 11000)
            assertEquals(3, count)
        }
    }

    @Test fun transientGapsRetryBrieflyAndResetStopsEveryCheck() {
        val d = Dwell()
        assertNull(d.nextCheckAt)
        d.sample(b, 0)
        d.sample(null, 950)
        assertFalse(d.pending)
        assertNotNull(d.nextCheckAt)
        assertFalse(d.sample(b, 1100))
        assertFalse(d.sample(b, 2099))
        assertTrue(d.sample(b, 2100))
        d.sample(null, 2200)
        repeat(10) { d.nextCheckAt?.let { d.sample(null, it) } }
        assertNull(d.nextCheckAt)
        d.gap(5000, ad = true)
        d.reset()
        assertNull(d.nextCheckAt)
        assertFalse(d.pending)
    }

    @Test fun adCancelsAnUnfinishedVisitAndNeverTriggersAReplay() {
        val d = Dwell()
        d.sample(a, 0)
        assertTrue(d.sample(a, 1000))
        d.sample(b, 1100)
        d.gap(2050, ad = true)
        assertFalse(d.pending)
        assertFalse(d.sample(a, 2800))
        assertFalse(d.pending)
        assertFalse(d.sample(a, 4000))
        d.gap(4500, ad = true)
        assertFalse(d.sample(b, 6000))
        assertTrue(d.pending)
        assertFalse(d.sample(b, 6999))
        assertTrue(d.sample(b, 7000))
    }

    @Test fun adRecoveryCannotStartOnAnIdleScreenOrPollForever() {
        val d = Dwell()
        d.gap(0, ad = true)
        assertNull(d.nextCheckAt)
        d.sample(b, 100)
        d.gap(500, ad = true)
        assertNotNull(d.nextCheckAt)
        d.gap(61_000, ad = true)
        assertNull(d.nextCheckAt)
        assertFalse(d.pending)
    }

    @Test fun firstClipCountsExactlyOnceAtDwell() {
        val d = Dwell()
        repeat(1000) { assertFalse(d.sample(a, it.toLong())) }
        assertTrue(d.sample(a, 1000))
        assertFalse(d.sample(a, 86401000))
    }

    @Test fun cancelledSwipeSheetAndOpeningInlineDoNotDuplicate() {
        val d = Dwell()
        d.sample(a, 0)
        assertTrue(d.sample(a, 1000))
        assertFalse(d.sample(b, 1300))
        assertFalse(d.sample(null, 1600))
        assertFalse(d.sample(a.copy(viewer = Viewer.Reels), 2000))
        assertFalse(d.sample(a, 4000))
    }

    @Test fun settledReturnCountsAndSourceChangeResetsIdentity() {
        val d = Dwell()
        listOf(a, b, a, Observation(Viewer.Shorts, 1)).forEachIndexed { i, item ->
            val now = i * 2000L
            assertFalse(d.sample(item, now))
            assertTrue(d.sample(item, now + 1000))
        }
        d.reset()
        assertFalse(d.sample(a, 16000))
        assertTrue(d.sample(a, 17000))
    }

    @Test fun interruptionOrUncertaintyRestartsDwell() {
        val d = Dwell()
        d.sample(a, 0)
        assertFalse(d.sample(a, 1000, true))
        assertFalse(d.sample(a, 2000))
        assertFalse(d.sample(a.copy(key = null), 3000))
        assertFalse(d.sample(a, 4000))
        assertTrue(d.sample(a, 5000))
    }

    @Test fun directReelAddressesRequireAnExactAuthorityAndPath() {
        assertEquals("a1-B_c", reelPath("https://www.instagram.com/reel/a1-B_c/?x=1"))
        assertEquals("abc", reelPath("instagram.com/reels/abc/"))
        listOf("https://instagram.com.bad.example/reel/abc", "https://instagram.com@bad.example/reel/abc",
            "http://instagram.com/reel/abc", "https://www.instagram.com:8443/reel/abc",
            "https://bad.example/?url=https://instagram.com/reel/abc", "instagram.com/reels/",
            "instagram.com/reel/abc/messages", "instagram.com/p/abc", "instagram.com/reel/%2fabc",
            "instagram.com/reel/" + "A".repeat(600)).forEach { assertNull(it, reelPath(it)) }
    }

    @Test fun ordinaryPlaybackAdsAndMixedFeedsFailClosed() {
        val yt = Signals(Source.YouTube, controls = true, identity = 10)
        assertNull(yt.classify())
        assertNull(yt.copy(fullPlayer = true, excluded = true).classify())
        assertNull(yt.copy(fullPlayer = true, controls = false).classify())
        assertEquals(Viewer.Shorts, yt.copy(fullPlayer = true).classify()?.viewer)
        val feed = Signals(Source.Instagram, inlinePlayer = true, controls = true)
        assertNull(feed.classify())
        assertEquals(Observation(Viewer.Home, null), feed.copy(reelMarker = true).classify())
        assertNull(Signals(Source.Chrome, fullPlayer = true, controls = true, identity = 3).classify())
    }

    @Test fun onlyVerifiedNativeFullScreenIsCovered() {
        assertEquals(Cue.Pause, counter.liveCue(b, 0, 0, false))
        assertEquals(Cue.Inline, counter.liveCue(b, 0, 0, false, canCover = false))
        assertEquals(Cue.Inline, counter.liveCue(a, 0, 0, false))
        assertEquals(Cue.None, counter.liveCue(b.copy(key = null), 0, 0, false))
        assertEquals(Cue.Inline, counter.liveCue(Observation(Viewer.Shorts, 1), 0, 0, false))
        assertEquals(Cue.Inline, counter.copy(sources = Source.entries.toSet(), approved = Source.entries.toSet())
            .liveCue(Observation(Viewer.Web, 1), 0, 0, false))
        assertEquals(Cue.Reminder, counter.save(Limits()).liveCue(b, 0, 0, true))
    }

    @Test fun unavailableCoverKeepsCountingAtZeroGoalDuringQuietHoursAndAtSessionBreaks() {
        for (limits in listOf(Limits(Mode.Pause, 0), Limits(quiet = true), Limits(breakMinutes = 1))) {
            val c = counter.save(limits)
            val dwell = Dwell()
            val due = limits.breakMinutes > 0
            assertTrue(c.liveCue(b, 0, 0, due).coversViewer)
            fun sample(now: Long) = dwell.sample(b, now, c.liveCue(b, now, 0, due, canCover = false).coversViewer)
            assertFalse(sample(0))
            assertTrue(sample(1000))
            assertFalse(sample(2000))
        }
    }

    @Test fun freshInstallIsOptInAndNoDataIsNotZero() {
        val c = Counter()
        assertFalse(c.tracking || c.consent)
        assertFalse(Source.Chrome in c.sources)
        assertEquals(Mode.Count, c.limits.mode)
        assertEquals(0, c.today.total)
        val date = LocalDate.of(2026, 12, 20)
        val h = History(date, mapOf(date to Record(observedSeconds = 80000, sourceMask = 1)))
        assertEquals(6, h.week.count { it == null })
        assertTrue(h.today.adequate(1))
        assertEquals(0, h.today.day.total)
        assertNull(h.review(1))
    }

    @Test fun reviewRequiresSevenComparableCompletedDays() {
        val date = LocalDate.of(2026, 12, 20)
        val rows = (1L..14L).associate { n ->
            date.minusDays(n) to Record(emptyDay.copy(instagram = if (n == 2L) 200 else 80,
                seconds = if (n <= 7) 60 else 120), 72000, 1)
        }
        assertEquals(72 to -7, History(date, rows).review(1))
        assertNull(History(date, rows).review(2))
        val yesterday = date.minusDays(1)
        assertNull(History(date, rows + (yesterday to rows.getValue(yesterday).include(2))).review(1))
        assertNull(History(date, rows - yesterday).review(1))
    }
}
