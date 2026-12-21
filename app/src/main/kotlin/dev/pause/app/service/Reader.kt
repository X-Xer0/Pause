@file:Suppress("DEPRECATION")
package dev.pause.app.service

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.Context
import android.graphics.Point
import android.graphics.Rect
import android.os.Build
import android.os.PowerManager
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo as Node
import android.view.accessibility.AccessibilityWindowInfo as Window
import dev.pause.app.*

val Source.packageId get() = when (this) {
    Source.Instagram -> if (BuildConfig.FIXTURE) BuildConfig.APPLICATION_ID else "com.instagram.android"
    Source.YouTube -> "com.google.android.youtube"
    Source.Chrome -> "com.android.chrome"
}

sealed interface Frame
data class Reading(val window: Int, val item: Observation, val canCover: Boolean) : Frame
data class Advertisement(val window: Int) : Frame

/** Only called on the reader dispatcher. Only a window ID and an ephemeral observation leave the reader. */
class Reader(private val service: AccessibilityService) {
    private val power = service.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private val lock = service.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    private val display = service.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    fun unlocked() = power?.isInteractive == true && lock?.isKeyguardLocked == false

    private fun screenBounds(): Rect? {
        val manager = display ?: return null
        if (Build.VERSION.SDK_INT >= 30) {
            // Some system builds don't supply metrics for an accessibility service.
            val bounds = runCatching { manager.maximumWindowMetrics.bounds }.getOrNull()
            if (bounds != null && !bounds.isEmpty) return bounds
        }
        val size = Point()
        manager.defaultDisplay.getRealSize(size)
        if (size.x <= 0 || size.y <= 0) return null
        return Rect(0, 0, size.x, size.y)
    }

    fun read(selected: Set<Source>): Frame? {
        if (!unlocked()) return null
        val windows = service.windows
        val canCover: Boolean
        val id = try {
            if (windows.any { it.type == Window.TYPE_INPUT_METHOD }) return null
            val active = windows.singleOrNull { it.type == Window.TYPE_APPLICATION && it.isActive && it.isFocused }
                ?: return null
            if (Build.VERSION.SDK_INT >= 26 && active.isInPictureInPictureMode) return null
            // Before Android 8 there is no PiP flag. Don't cover another application window.
            canCover = if (Build.VERSION.SDK_INT >= 26) windows.none { it.isInPictureInPictureMode }
                else windows.count { it.type == Window.TYPE_APPLICATION } == 1
            active.id
        } finally { windows.forEach { it.recycle() } }
        val root = service.rootInActiveWindow ?: return null
        try {
            if (root.windowId != id || !root.isVisibleToUser) return null
            val source = selected.firstOrNull { it.packageId == root.packageName?.toString() } ?: return null
            val screen = screenBounds() ?: return null
            val bounds = Rect().also(root::getBoundsInScreen)
            if (!bounds.intersect(screen)) return null
            if (bounds.width() < screen.width() * .9 || bounds.height() < screen.height() * .82) return null
            val webKey = if (source == Source.Chrome) chromeReel(root) ?: return null else null
            val scan = Scan(source, bounds)
            scan.visit(root, 0, false)
            if (scan.ad) return Advertisement(id)
            return scan.result(webKey)?.let { Reading(id, it, canCover) }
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
private class Scan(private val source: Source, private val viewport: Rect) {
    private var budget = 400
    private val player = Player(source)
    val ad get() = !excluded && player.ad
    private var excluded = false
    private val rect = Rect()

    fun visit(node: Node, depth: Int, inWeb: Boolean, inFooter: Boolean = false) {
        if (--budget < 0 || depth > 64) { excluded = true; return }
        // Instagram preloads whole off-screen Reels. Ignore invisible DOM subtrees
        // before their descendants exhaust the budget or contribute stale controls.
        if (inWeb && !node.isVisibleToUser) return
        if (node.isPassword || node.isEditable && node.isFocused) { excluded = true; return }
        if (node.packageName?.toString() != source.packageId) return
        val type = node.className?.toString().orEmpty()
        val web = inWeb || type == "android.webkit.WebView"
        if (node.isVisibleToUser && (source != Source.Chrome || web)) {
            val id = node.id
            node.getBoundsInScreen(rect)
            val originalHeight = rect.height()
            if (rect.intersect(viewport)) {
                val dominant = rect.width() >= viewport.width() * .7 &&
                    rect.height() >= viewport.height() * .50 && rect.height() >= originalHeight * .6
                if (!node.isEditable) player.see(id, type,
                    node.text, node.contentDescription, node.isClickable, dominant,
                    rect.height() >= viewport.height() * .65, inFooter)
            }
        }
        val footer = inFooter || node.id == "reel_player_footer_container"
        val children = node.childCount
        if (children > budget) { excluded = true; return }
        for (i in 0 until children) {
            if (excluded) break
            val child = node.getChild(i) ?: continue
            try { visit(child, depth + 1, web, footer) } finally { child.recycle() }
        }
    }

    fun result(webKey: Long?) = if (excluded) null else player.result(webKey)
}
