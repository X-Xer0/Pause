package dev.pause.app

import java.net.URI

/** An item key is an ephemeral fingerprint, never a resource ID or a stored identifier. */
data class Observation(val viewer: Viewer, val key: Long?)

internal const val DWELL_MS = 1000L
private val retryDelays = longArrayOf(80, 160, 320, 500)

class Dwell {
    private var source: Source? = null
    private var candidate: Long? = null
    private var counted: Long? = null
    private var since = 0L
    private var gapSince: Long? = null
    private var misses = 0
    val pending get() = candidate != null && candidate != counted
    var nextCheckAt: Long? = null
        private set

    fun reset() {
        source = null
        counted = null
        candidate = null
        nextCheckAt = null
        gapSince = null
        misses = 0
    }

    // Keep the last counted key across an interruption. Never credit time spent in the gap.
    fun gap(now: Long, ad: Boolean) {
        candidate = null
        val start = gapSince ?: now.also { gapSince = it }
        if (ad) misses = 0
        nextCheckAt = when {
            source == null || now - start >= 60_000 -> null
            ad -> now + 180
            misses < retryDelays.size -> now + retryDelays[misses++]
            else -> null
        }
    }

    fun sample(item: Observation?, now: Long, covered: Boolean = false): Boolean {
        if (item == null) {
            gap(now, ad = false)
            return false
        }
        if (item.viewer.source != source) {
            reset()
            source = item.viewer.source
        }
        gapSince = null
        misses = 0
        val key = item.key?.takeIf { item.viewer.verified && !covered }
        if (candidate != key || now < since) {
            candidate = key
            since = now
        }
        // A timeout only requests another fresh observation. It cannot count a clip by itself.
        nextCheckAt = now + 500
        if (!pending) return false
        if (now - since < DWELL_MS) {
            nextCheckAt = minOf(now + 500, since + DWELL_MS)
            return false
        }
        counted = key
        return true
    }
}

fun reelPath(address: String): String? {
    if (address.length !in 1..512) return null
    val uri = runCatching { URI(if ("://" in address) address else "https://$address") }.getOrNull() ?: return null
    if (!uri.scheme.equals("https", true) || uri.rawUserInfo != null || uri.port != -1) return null
    return when (uri.rawAuthority?.lowercase()) {
        "instagram.com", "www.instagram.com", "m.instagram.com" ->
            Regex("^/reels?/([A-Za-z0-9_-]{3,100})/?$").matchEntire(uri.rawPath)?.groupValues?.get(1)
        "youtube.com", "www.youtube.com", "m.youtube.com" ->
            Regex("^/(shorts/[A-Za-z0-9_-]{3,100})/?$").matchEntire(uri.rawPath)?.groupValues?.get(1)
        else -> null
    }
}

data class Signals(
    val source: Source,
    val fullPlayer: Boolean = false,
    val inlinePlayer: Boolean = false,
    val reelMarker: Boolean = false,
    val controls: Boolean = false,
    val excluded: Boolean = false,
    val identity: Long? = null,
    val trustedWebReel: Long? = null,
) {
    fun classify(): Observation? {
        if (excluded || !controls) return null
        val viewer = when (source) {
            Source.YouTube -> if (fullPlayer) Viewer.Shorts else return null
            Source.Instagram -> when {
                fullPlayer -> Viewer.Reels
                inlinePlayer && reelMarker -> Viewer.Home
                else -> return null
            }
            Source.Chrome -> if (trustedWebReel != null && fullPlayer) Viewer.Web else return null
        }
        return Observation(viewer, if (source == Source.Chrome) trustedWebReel else identity)
    }
}

fun Counter.liveCue(item: Observation, now: Long, minute: Int, sessionBreak: Boolean,
                    canCover: Boolean = true): Cue {
    if (item.key == null || !active(item.viewer) || now < graceUntil) return Cue.None
    val cue = cue(item.viewer, now, minute).let {
        if (it == Cue.None && sessionBreak) Cue.Reminder else it
    }
    // A browser or a mixed feed must never be covered. Native routes require manual validation.
    return when {
        cue == Cue.None -> if (limits.mode != Mode.Count && limits.goal > 1 &&
            today.total == limits.goal - 1) Cue.Inline else Cue.None
        !canCover || item.viewer == Viewer.Home || item.viewer.source == Source.Chrome ||
            item.viewer.source !in approved -> Cue.Inline
        else -> cue
    }
}
