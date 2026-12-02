package com.music.spotui.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.music.spotui.data.art.Artwork

/**
 * The sleeve a full-screen player draws: the app's own cover at its biggest size from the first
 * frame, then the larger one data/art/Artwork finds for this recording, swapped in when it
 * arrives. The player itself never waits on a lookup: the cover it already had is what is on the
 * screen until a better one is there, and a track with nothing bigger keeps that cover.
 */
@Composable
fun rememberSleeveUrl(
    trackId: String,
    title: String,
    artist: String,
    album: String,
    coverUrl: String,
): String {
    val lookup = remember(trackId, title, artist, album) { Artwork.lookup(trackId, title, artist, album) }
    // Kept from the last time this recording was looked up, or the app's own cover: whichever shows
    // now, on this very frame. A new song starts from its own cover, not the previous one's sleeve.
    var shown by remember(coverUrl, lookup?.key) { mutableStateOf(Artwork.cover(lookup, coverUrl)) }
    LaunchedEffect(lookup?.key, coverUrl) {
        val found = lookup?.let { Artwork.resolve(it, coverUrl) } ?: return@LaunchedEffect
        if (found != shown) shown = found
    }
    return shown
}
