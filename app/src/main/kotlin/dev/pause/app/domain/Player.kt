package dev.pause.app

internal fun String.fingerprint() = take(256).fold(17L) { acc, c -> acc * 31 + c.code }

private val instagramPlayers = setOf("clips_viewer_view_pager", "clips_viewer_video_container",
    "clips_viewer_viewpager", "clips_viewer_root", "clips_viewer_container", "clips_viewer_pager",
    "clips_video_container", "clips_viewer_media_component")
private val youtubePlayers = setOf("reel_watch_player", "reel_player_page_container",
    "reel_player_view", "reel_watch_fragment_root", "reel_recycler", "reel_player", "shorts_player")
private val adMarkers = setOf("ad_badge", "ad_text", "sponsored_label", "sponsored_tag")
private val exclusions = setOf("comments_bottom_sheet", "comments_list", "layout_comment_thread",
    "comment_composer", "direct_thread_recycler_view", "reel_viewer_container", "story_viewer",
    "engagement_panel",
    "carousel_indicator", "row_feed_carousel_indicator", "incognito_indicator")
private val labels = setOf("reel_description", "reel_title", "shorts_video_title", "video_title",
    "clips_caption", "clips_viewer_caption_text", "clips_viewer_caption_text_view",
    "clips_caption_text", "clips_viewer_caption", "row_feed_comment_textview_caption",
    "caption_text", "clips_caption_text_view", "description_title")

private val authors = setOf("clips_viewer_username", "clips_author_username", "clips_username")
private val inlineMedia = setOf("video_container", "row_feed_video_view", "video_view", "media_group")
private val reelIcons = setOf("clips_icon", "reels_icon", "row_feed_reels_icon")

private val overlayId = Regex("clipsoverlay[0-9]+(_[0-9]+)?")
private val commentAction = Regex("(view |open )?([0-9.,]+[km]? )?comments?([ ,].*)?")

private fun isAdLabel(value: CharSequence?): Boolean {
    if (value == null || value.length !in 9..20) return false
    val label = value.trim().toString()
    return label.equals("Sponsored", ignoreCase = true) || label.equals("Advertisement", ignoreCase = true)
}

/** One visible hierarchy. Keep only ephemeral IDs and flags, never a caption or handle. */
internal class Player(private val source: Source) {
    private var full = false
    private var mediaCount = 0
    private var marker = false
    private var like = false
    private var share = false
    private var comment = false
    private var excluded = false
    var ad = false
        private set
    private var key: Long? = null
    private var creator: Long? = null
    private var ambiguous = false

    fun see(id: String = "", type: String = "", text: CharSequence? = null,
            descriptionText: CharSequence? = null, clickable: Boolean = false,
            dominant: Boolean = false, tall: Boolean = false, footer: Boolean = false) {
        val web = source == Source.Chrome
        if (id in exclusions) { excluded = true; return }
        if (id in adMarkers || isAdLabel(text) || isAdLabel(descriptionText)) {
            ad = true
            return
        }
        if (dominant) when (source) {
            Source.Instagram -> {
                if (id in instagramPlayers && tall) full = true
                if (id in inlineMedia) mediaCount++
            }
            Source.YouTube -> if (id in youtubePlayers && tall) full = true
            Source.Chrome -> if (type == "android.widget.VideoView" ||
                descriptionText?.startsWith("Video", ignoreCase = true) == true ||
                overlayId.matches(id) || id == "player-shorts-container" || id == "shorts-video") full = true
        }
        if (id in reelIcons) marker = true
        if (id.endsWith("like_button") && !id.contains("dislike") || id == "like_button_container") like = true
        if (id.endsWith("comment_button") || id == "comments_button") comment = true
        if (clickable || type.endsWith("Button") || type == "android.widget.ImageView") {
            action(descriptionText)
            action(text)
        }

        if (web) return
        // Recent Shorts expose the title as an unlabelled View in the footer. Action
        // buttons and the live seek bar must never become part of clip identity.
        val shortsFooter = source == Source.YouTube && footer
        val caption = id in labels || shortsFooter && id.isEmpty() && type == "android.view.View"
        val author = shortsFooter && type == "android.widget.Button" ||
            source == Source.Instagram && id in authors
        if (!caption && !author) return
        val value = (text?.takeIf { it.isNotBlank() } ?: descriptionText)?.take(256)?.toString()?.trim()
        if (value.isNullOrEmpty()) return
        if (caption) {
            val token = value.fingerprint()
            if (key != null && key != token) ambiguous = true
            key = token
        } else if (!shortsFooter || value.startsWith("@")) {
            creator = value.fingerprint()
        }
    }

    private fun action(value: CharSequence?) {
        val label = value?.take(64)?.toString()?.trim()?.lowercase() ?: return
        when {
            label == "reel" -> marker = true
            label == "like" || label == "unlike" || label.startsWith("like this video") ||
                label.startsWith("like,") || label.startsWith("unlike,") -> like = true
            commentAction.matches(label) -> comment = true
            label == "share" || label == "share this video" -> share = true
        }
    }

    fun result(webKey: Long?) = Signals(source, full, mediaCount == 1, marker,
        comment && (like || source == Source.Chrome && share), excluded || ad,
        (key ?: creator).takeUnless { ambiguous }, webKey).classify()
}
