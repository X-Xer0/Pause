package dev.pause.app

import org.junit.Assert.*
import org.junit.Test

class ViewerTest {
    @Test fun aNonClickableAdLabelNeverCountsAndTheNextNativeClipCountsOnce() {
        for (source in listOf(Source.Instagram, Source.YouTube)) {
            fun frame(caption: String, ad: Boolean = false) = Player(source).apply {
                see(if (source == Source.Instagram) "clips_viewer_video_container" else "reel_player_page_container",
                    dominant = true, tall = true)
                see("like_button")
                see("comment_button")
                see(if (source == Source.Instagram) "clips_caption" else "reel_title", text = caption)
                if (ad) see(type = "android.widget.TextView", text = "Sponsored")
            }.result(null)

            val dwell = Dwell()
            var count = 0
            fun watch(at: Long, item: Observation?) {
                for (time in listOf(at, at + 1000, at + 1500)) if (dwell.sample(item, time)) count++
            }
            watch(0, frame("First"))
            watch(2000, frame("Second"))
            assertEquals(2, count)
            watch(4000, frame("Buy now", ad = true))
            assertEquals("Ad in $source", 2, count)
            watch(6000, frame("Third"))
            assertEquals("First clip after ad in $source", 3, count)
            watch(8000, frame("Third"))
            assertEquals("Replay in $source", 3, count)
        }
    }

    @Test fun youtubeShortLinksAreScopedToExactHostsAndSeparatedFromReelKeys() {
        assertEquals("shorts/abc123", reelPath("m.youtube.com/shorts/abc123?feature=share"))
        assertEquals("shorts/abc123", reelPath("https://www.youtube.com/shorts/abc123/"))
        listOf("youtube.com/watch?v=abc123", "youtube.com.attacker.com/shorts/abc123",
            "youtube.com/reel/abc123", "instagram.com/shorts/abc123", "youtube.com/shorts/",
            "youtube.com/shorts/abc123/comments", "http://youtube.com/shorts/abc123",
            "https://evil@youtube.com/shorts/abc123").forEach { assertNull(it, reelPath(it)) }
    }

    @Test fun idlessShortsFooterSurvivesLiveEngagementCounts() {
        fun short(title: String, comments: Int) = Player(Source.YouTube).apply {
            see("reel_player_page_container", dominant = true, tall = true)
            see(type = "android.widget.Button", descriptionText = "@creator", footer = true)
            see(type = "android.view.View", descriptionText = title, footer = true)
            see(descriptionText = "Like this video", clickable = true)
            see(descriptionText = "View $comments comments", clickable = true)
        }.result(null)
        val first = short("First", 238)
        assertEquals(Viewer.Shorts, first?.viewer)
        assertNotNull(first?.key)
        assertEquals(first, short("First", 239))
        assertNotEquals(first, short("Next", 239))
    }

    @Test fun onlyTheDominantInstagramWebOverlayCountsWithTextButtonsAndATrustedUrl() {
        val p = Player(Source.Chrome)
        p.see(type = "android.widget.Button", text = "Like")
        p.see(type = "android.widget.Button", text = "Comment 264")
        p.see("clipsoverlay12345_678")
        assertNull(p.result(3))
        p.see("clipsoverlay55555_999", dominant = true, tall = true)
        assertNull(p.result(null))
        assertEquals(Observation(Viewer.Web, 3), p.result(3))
    }

    @Test fun youtubeWebNeedsShortsPlayerAndControls() {
        val p = Player(Source.Chrome)
        p.see("player-shorts-container", dominant = true, tall = true)
        assertNull(p.result(21))
        p.see(type = "android.widget.ToggleButton")
        p.see(type = "android.widget.Button", descriptionText = "View 12 comments")
        p.see(type = "android.widget.Button", descriptionText = "Share this video")
        assertEquals(Observation(Viewer.Web, 21), p.result(21))
    }

    @Test fun instagramViewerSupportsAlternativeCaptionAndButtonsButExcludesSheets() {
        val p = Player(Source.Instagram)
        p.see("clips_viewer_view_pager", dominant = true, tall = true)
        p.see("clips_viewer_like_button")
        p.see("clips_viewer_comment_button")
        p.see("clips_viewer_caption_text", text = "First")
        assertNotNull(p.result(null)?.key)
        p.see("comments_bottom_sheet")
        assertNull(p.result(null))
    }
}
