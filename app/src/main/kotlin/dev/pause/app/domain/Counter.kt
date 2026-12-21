package dev.pause.app

import java.io.Serializable

enum class Source(val title: String, val detail: String) {
    Instagram("Instagram", "Reels in the app and from profiles"),
    Chrome("Chrome", "Instagram Reels and YouTube Shorts"),
    YouTube("YouTube Shorts", "Full-screen Shorts only"),
}

enum class Viewer(val source: Source, val label: String, val verified: Boolean = true) {
    Profile(Source.Instagram, "Reel from a profile"),
    Reels(Source.Instagram, "Reels tab"),
    Home(Source.Instagram, "Home feed Reel"),
    Unclear(Source.Instagram, "Unclear feed post", false),
    Web(Source.Chrome, "Reel or Short in Chrome"),
    Unknown(Source.Chrome, "Unverified tab", false),
    Shorts(Source.YouTube, "Shorts player"),
    Video(Source.YouTube, "Regular video", false),
}

enum class Mode(val title: String, val detail: String) {
    Count("Count only", "Keep counting without a daily limit."),
    Remind("Remind me", "Choose whether to keep watching."),
    Pause("Pause at limit", "Leave or take two more minutes."),
}

enum class Cue { None, Reminder, Pause, Quiet, Inline }

data class Limits(
    val mode: Mode = Mode.Count,
    val goal: Int = 20,
    val breakMinutes: Int = 0,
    val quiet: Boolean = false,
    val start: Int = 22 * 60,
    val end: Int = 7 * 60,
) : Serializable {
    fun isQuiet(minute: Int): Boolean = quiet && when {
        start < end -> minute in start until end
        start > end -> minute >= start || minute < end
        else -> false
    }
}

data class Day(
    val instagram: Int,
    val chrome: Int,
    val youtube: Int,
    val seconds: Int,
    val longestSeconds: Int,
    val correction: Int = 0,
    val inline: Int = 0,
) : Serializable {
    val detected get() = instagram + chrome + youtube
    val total get() = detected + correction

    fun count(source: Source) = when (source) {
        Source.Instagram -> instagram
        Source.Chrome -> chrome
        Source.YouTube -> youtube
    }

    fun visit(source: Source) = when (source) {
        Source.Instagram -> copy(instagram = instagram + 1)
        Source.Chrome -> copy(chrome = chrome + 1)
        Source.YouTube -> copy(youtube = youtube + 1)
    }

    fun adjust(delta: Int) = copy(correction = (correction + delta).coerceAtLeast(-detected))
}

enum class Corner { TopLeft, TopRight, BottomLeft, BottomRight }

data class Badge(val corner: Corner = Corner.TopRight, val size: Int = 16, val opacity: Int = 90) : Serializable

val emptyDay = Day(0, 0, 0, 0, 0)

data class Counter(
    val today: Day = emptyDay,
    val sources: Set<Source> = setOf(Source.Instagram, Source.YouTube),
    val limits: Limits = Limits(),
    val tracking: Boolean = false,
    val setup: Boolean = false,
    val consent: Boolean = false,
    val approved: Set<Source> = emptySet(),
    val badge: Badge = Badge(),
    val reducedMotion: Boolean = false,
    val reminded: Boolean = false,
    val graceUntil: Long = 0L,
    val previousCorrection: Int? = null,
) : Serializable {
    fun active(viewer: Viewer) = tracking && viewer.verified && viewer.source in sources

    fun cue(viewer: Viewer, now: Long, minute: Int): Cue {
        if (!active(viewer) || now < graceUntil) return Cue.None
        val reached = today.total >= limits.goal
        val result = when {
            limits.isQuiet(minute) -> Cue.Quiet
            !reached || limits.mode == Mode.Count -> Cue.None
            limits.mode == Mode.Pause -> Cue.Pause
            !reminded -> Cue.Reminder
            else -> Cue.None
        }
        return if (viewer == Viewer.Home && result != Cue.None) Cue.Inline else result
    }

    fun settle(viewer: Viewer, now: Long, minute: Int): Counter =
        if (active(viewer) && !cue(viewer, now, minute).coversViewer) {
            copy(today = today.visit(viewer.source).copy(inline = today.inline + if (viewer == Viewer.Home) 1 else 0))
        } else this

    fun extend(cue: Cue, now: Long) = when (cue) {
        Cue.Pause, Cue.Quiet -> copy(graceUntil = now + 120_000L)
        Cue.Reminder -> copy(reminded = true)
        else -> this
    }

    fun correct(delta: Int) = copy(today = today.adjust(delta), previousCorrection = today.correction)

    fun undo() = previousCorrection?.let {
        copy(today = today.copy(correction = it), previousCorrection = null)
    } ?: this

    fun save(value: Limits) = copy(limits = value, reminded = false, graceUntil = 0L)
}

val Cue.coversViewer get() = this == Cue.Pause || this == Cue.Reminder || this == Cue.Quiet
