package com.music.spotui.widget

/**
 * What the vinyl widget draws for the track on screen: the title and artist beside it, the cover
 * as the record's label, and whether the record turns. Pure, so what it shows is tested without
 * a launcher.
 */
data class VinylContent(
    val title: String,
    val artist: String,
    val coverUrl: String?,
    val playing: Boolean,
    /** The system's animations are on (Settings > Accessibility > Remove animations leaves them off). */
    val animations: Boolean = true,
) {
    /** The record turns only while a song actually plays, and never against "Remove animations". */
    val spinning: Boolean get() = animations && playing && title.isNotBlank()

    /** The cover is the label: without one, the launcher's icon is. */
    val hasCover: Boolean get() = !coverUrl.isNullOrBlank()

    companion object {
        fun of(title: String, artist: String, coverUrl: String?, playing: Boolean, animations: Boolean = true) =
            VinylContent(title.trim(), artist.trim(), coverUrl?.takeIf { it.isNotBlank() }, playing, animations)
    }
}
