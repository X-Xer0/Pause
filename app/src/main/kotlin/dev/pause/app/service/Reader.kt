@file:Suppress("DEPRECATION")
package dev.pause.app.service

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.graphics.Rect
import android.os.PowerManager
import android.view.accessibility.AccessibilityNodeInfo as Node
import android.view.accessibility.AccessibilityWindowInfo as Window
import dev.pause.app.*

val Source.packageId get() = when (this) {
    Source.Instagram -> if (BuildConfig.FIXTURE) BuildConfig.APPLICATION_ID else "com.instagram.android"
    Source.YouTube -> "com.google.android.youtube"
    Source.Chrome -> "com.android.chrome"
}

data class Reading(val window: Int, val item: Observation)

/** Only called on the reader dispatcher. No node, label or address escapes this file. */
class Reader(private val service: AccessibilityService) {
    private val power = service.getSystemService(PowerManager::class.java)
    private val lock = service.getSystemService(KeyguardManager::class.java)
    fun unlocked() = power.isInteractive && !lock.isKeyguardLocked

    fun read(selected: Set<Source>): Reading? {
        if (!unlocked()) return null
        val windows = service.windows
        val id = try {
            if (windows.any { it.type == Window.TYPE_INPUT_METHOD || it.isInPictureInPictureMode }) return null
            windows.singleOrNull { it.type == Window.TYPE_APPLICATION && it.isActive && it.isFocused }?.id
                ?: return null
        } finally { windows.forEach { it.recycle() } }
        val root = service.rootInActiveWindow ?: return null
        try {
            if (root.windowId != id || !root.isVisibleToUser) return null
            val source = selected.firstOrNull { it.packageId == root.packageName?.toString() } ?: return null
            val screen = service.getSystemService(android.view.WindowManager::class.java).maximumWindowMetrics.bounds
            val bounds = Rect().also(root::getBoundsInScreen)
            if (bounds.width() < screen.width() * .9 || bounds.height() < screen.height() * .82) return null
            val webKey = if (source == Source.Chrome) chromeReel(root) ?: return null else null
            val scan = Scan(source, bounds)
            scan.visit(root, 0, false)
            return scan.result(webKey)?.let { Reading(id, it) }
        } finally { root.recycle() }
    }

    private fun chromeReel(root: Node): Long? {
        // Query the browser's toolbar before walking any document. Reject ambiguous or edited URLs.
        val bars = root.findAccessibilityNodeInfosByViewId("com.android.chrome:id/url_bar")
        try {
            val bar = bars.singleOrNull() ?: return null
            if (!bar.isVisibleToUser || bar.isFocused || bar.isPassword ||
                bar.className?.toString() != "android.widget.EditText" ||
                bar.packageName?.toString() != Source.Chrome.packageId) return null
            var parent = bar.parent
            var toolbar = false
            var depth = 0
            while (parent != null) {
                val p = parent
                try {
                    if (++depth > 24 || p.className?.toString() == "android.webkit.WebView") return null
                    if (p.id in setOf("toolbar", "location_bar", "toolbar_container")) toolbar = true
                    parent = p.parent
                } finally { p.recycle() }
            }
            if (!toolbar) return null
            for (id in listOf("incognito_indicator", "incognito_badge", "incognito_switch")) {
                val indicators = root.findAccessibilityNodeInfosByViewId("com.android.chrome:id/$id")
                try { if (indicators.any { it.isVisibleToUser }) return null }
                finally { indicators.forEach { it.recycle() } }
            }
            val address = bar.text ?: return null
            if (address.length > 512) return null
            return reelPath(address.toString())?.fingerprint()
        } finally { bars.forEach { it.recycle() } }
    }
}

private val Node.id get() = viewIdResourceName?.substringAfterLast('/') ?: ""
private fun String.fingerprint() = take(256).fold(17L) { acc, c -> acc * 31 + c.code }

private val instagramPlayers = setOf("clips_viewer_view_pager", "clips_viewer_video_container",
    "clips_viewer_viewpager", "clips_video_container", "clips_viewer_media_component")
private val youtubePlayers = setOf("reel_watch_player", "reel_player_page_container",
    "reel_player_view", "reel_player", "shorts_player")
private val exclusions = setOf("comments_bottom_sheet", "comments_list", "layout_comment_thread",
    "comment_composer", "direct_thread_recycler_view", "reel_viewer_container", "story_viewer",
    "ad_badge", "ad_text", "sponsored_label", "sponsored_tag", "engagement_panel",
    "carousel_indicator", "row_feed_carousel_indicator", "incognito_indicator")
private val labels = setOf("reel_description", "reel_title", "shorts_video_title", "video_title",
    "clips_caption", "clips_caption_text", "clips_viewer_caption", "row_feed_comment_textview_caption",
    "caption_text", "clips_caption_text_view", "description_title")

private val inlineMedia = setOf("video_container", "row_feed_video_view", "video_view", "media_group")
private val reelIcons = setOf("clips_icon", "reels_icon", "row_feed_reels_icon")

private class Scan(private val source: Source, private val viewport: Rect) {
    private var budget = 180
    private var full = false
    private var inline = false
    private var marker = false
    private var like = false
    private var comment = false
    private var excluded = false
    private var key: Long? = null
    private var ambiguous = false
    private var mediaCount = 0
    private val rect = Rect()

    fun visit(node: Node, depth: Int, inWeb: Boolean) {
        if (--budget < 0 || depth > 32) { excluded = true; return }
        if (node.isPassword || node.isEditable && node.isFocused) { excluded = true; return }
        if (node.packageName?.toString() != source.packageId) return
        val web = inWeb || node.className?.toString() == "android.webkit.WebView"
        if (node.isVisibleToUser && (source != Source.Chrome || web)) {
            val id = node.id
            if (id in exclusions) { excluded = true; return }
            node.getBoundsInScreen(rect)
            val originalHeight = rect.height()
            if (rect.intersect(viewport)) {
                val dominant = rect.width() >= viewport.width() * .7 &&
                    rect.height() >= viewport.height() * .50 && rect.height() >= originalHeight * .6
                if (dominant) when (source) {
                    Source.Instagram -> {
                        if (id in instagramPlayers && rect.height() >= viewport.height() * .65) full = true
                        if (id in inlineMedia) {
                            inline = true
                            mediaCount++
                        }
                    }
                    Source.YouTube -> if (id in youtubePlayers && rect.height() >= viewport.height() * .65) full = true
                    Source.Chrome -> if (node.className?.toString() == "android.widget.VideoView" ||
                        node.contentDescription?.startsWith("Video", ignoreCase = true) == true) full = true
                }
                val description = if (node.isClickable || web)
                    node.contentDescription?.take(48)?.toString()?.lowercase().orEmpty() else ""
                if (description == "sponsored" || description == "advertisement") excluded = true
                if (id in reelIcons || description == "reel") marker = true
                if (id.endsWith("like_button") && !id.contains("dislike") || id == "like_button_container" ||
                    description == "like" || description == "unlike" || description.startsWith("like this video")) like = true
                if (id.endsWith("comment_button") || id == "reel_comment_button" || id == "comments_button" ||
                    description == "comment" || description.startsWith("comments")) comment = true
                if (id in labels && !node.isEditable && !web) {
                    val value = (node.text ?: node.contentDescription)?.take(256)?.toString()?.trim()
                    if (!value.isNullOrBlank()) {
                        val token = value.fingerprint()
                        if (key != null && key != token) ambiguous = true
                        key = token
                    }
                }
            }
        }
        val children = node.childCount
        if (children > budget) { excluded = true; return }
        for (i in 0 until children) {
            if (excluded) break
            val child = node.getChild(i) ?: continue
            try { visit(child, depth + 1, web) } finally { child.recycle() }
        }
    }

    fun result(webKey: Long?) = Signals(source, full, inline && mediaCount == 1, marker, like && comment,
        excluded, key.takeUnless { ambiguous }, webKey).classify()
}
