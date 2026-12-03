package com.music.spotui.data.preferences

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.music.spotui.data.entity.HomeFeedModel
import com.music.spotui.data.entity.HomeItem
import com.music.spotui.data.entity.SearchResults
import com.music.spotui.data.entity.SongsModel
import com.music.spotui.data.index.LibraryIndex

/**
 * What the app leaves out of its lists, chosen once in Settings and read by every screen:
 * podcasts and audiobooks, explicit tracks, and tracks the library index guesses were made by AI.
 * Kept on the phone (SharedPreferences), never sent to Spotify.
 */
object ContentFilters {
    private const val PREFS = "content_filters"

    /** Home, search, the library and browse leave shows and episodes out. */
    var hidePodcasts by mutableStateOf(false)
        private set
    /** Track lists leave explicit tracks out. */
    var hideExplicit by mutableStateOf(false)
        private set
    /** The "one tap" of the AI guess: every track list drops the rows it suspects. */
    var hideAiGuess by mutableStateOf(false)
        private set

    fun init(context: Context) {
        val p = prefs(context)
        hidePodcasts = p.getBoolean("hide_podcasts", false)
        hideExplicit = p.getBoolean("hide_explicit", false)
        hideAiGuess = p.getBoolean("hide_ai_guess", false)
    }

    fun setHidePodcasts(context: Context, on: Boolean) {
        hidePodcasts = on
        prefs(context).edit().putBoolean("hide_podcasts", on).apply()
    }

    fun setHideExplicit(context: Context, on: Boolean) {
        hideExplicit = on
        prefs(context).edit().putBoolean("hide_explicit", on).apply()
    }

    fun setHideAiGuess(context: Context, on: Boolean) {
        hideAiGuess = on
        prefs(context).edit().putBoolean("hide_ai_guess", on).apply()
    }

    /** A track list row: explicit and AI-guess content, by the preferences. */
    fun keeps(song: SongsModel): Boolean {
        if (hideExplicit && song.explicit) return false
        if (hideAiGuess && LibraryIndex.track(song.spotifyTrackId)?.guessedAi == true) return false
        return true
    }

    /** The search results with what the preferences hide left out. */
    fun apply(results: SearchResults): SearchResults = results.copy(
        songs = results.songs.filter { keeps(it) },
        shows = if (hidePodcasts) emptyList() else results.shows,
        episodes = if (hidePodcasts) emptyList() else results.episodes.filter { !hideExplicit || !it.explicit },
    )

    /** The home feed with the shows out of its shelves; a shelf left empty goes. */
    fun apply(feed: HomeFeedModel): HomeFeedModel {
        if (!hidePodcasts) return feed
        return feed.copy(
            sections = feed.sections.map { s -> s.copy(items = s.items.filterNot { it is HomeItem.Show }) }
                .filter { it.items.isNotEmpty() },
        )
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
