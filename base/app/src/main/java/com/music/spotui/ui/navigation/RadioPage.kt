/*
 * The Radio tab's page: Apple Music's Radio tab, composed from what this app's radio module
 * (com.music.spotui.radio) already knows — radio-browser.info's most played stations, the
 * favourites kept on this phone, and its own play path ([RadioPlayer]) — plus the artists
 * behind your last songs, whose row starts a station for that artist.
 */
package com.music.spotui.ui.navigation

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.myspoti.engine.R
import com.music.spotui.data.api.Response
import com.music.spotui.data.preferences.getRecentItems
import com.music.spotui.di.Graph
import com.music.spotui.radio.RadioBrowserApi
import com.music.spotui.radio.RadioFavoritesStore
import com.music.spotui.radio.RadioPlayer
import com.music.spotui.radio.RadioStation
import com.music.spotui.radio.ui.stationSubtitle
import com.music.spotui.ui.immersive.Immersive
import com.music.spotui.ui.immersive.components.ImmersiveButton
import com.music.spotui.ui.immersive.components.ImmersiveListRow
import com.music.spotui.ui.immersive.components.ImmersiveMessageState
import com.music.spotui.ui.immersive.components.SectionHeader
import com.music.spotui.ui.immersive.components.immersiveClickable
import com.music.spotui.ui.immersive.components.immersiveSongListSkeleton
import com.music.spotui.ui.immersive.pages.ImmersivePage
import kotlinx.coroutines.launch

/**
 * The Radio tab: "Start radio" over the stations you saved, an artist row per artist you last
 * played (each starts that artist's station), and the directory's most played stations. "Browse
 * stations" opens Live Radio for a search and the genre pills.
 *
 * It is a tab's own page, so it has no back button; the station rows, favourites and playback are
 * the Live Radio ones, and nothing here talks to a backend of its own.
 */
@Composable
fun RadioPage(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    // The directory's answer: a new attempt re-asks it.
    var attempt by remember { mutableIntStateOf(0) }
    val popular by produceState<Response<List<RadioStation>>>(Response.Loading(), attempt) {
        value = Response.Loading()
        value = runCatching { RadioBrowserApi.topStations(limit = 30) }.fold(
            onSuccess = { Response.Success(it) },
            onFailure = { Response.Error(it.message.orEmpty()) },
        )
    }

    // Favourites and the artists behind the last songs: both read on this phone, no request.
    val favourites = RadioFavoritesStore.list()
    val artists = remember { recentArtists(context) }
    val nowPlayingArtist = Graph.currentSongState.singer.value.trim()
    val seed = nowPlayingArtist.ifBlank { artists.firstOrNull()?.first.orEmpty() }

    // A station for a name: the directory's best match, or its most played station when the name
    // has none (or when there is no name to go on). Nothing starts twice or in a wrong order.
    val startRadio: (String) -> Unit = { query ->
        haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
        scope.launch {
            val station = runCatching {
                (if (query.isBlank()) emptyList() else RadioBrowserApi.search(query = query, limit = 1))
                    .firstOrNull()
                    ?: RadioBrowserApi.topStations(limit = 1).firstOrNull()
            }.getOrNull()
            if (station != null) RadioPlayer.play(station)
        }
    }

    ImmersivePage(
        title = stringResource(R.string.radio_tab_title),
        subtitle = stringResource(R.string.radio_page_subtitle),
        onBack = null,
    ) {
        item(key = "radio:start") {
            Column(Modifier.padding(horizontal = Immersive.Gutter, vertical = 6.dp)) {
                ImmersiveButton(
                    text = stringResource(R.string.radio_start_title),
                    icon = Icons.Rounded.PlayArrow,
                    filled = true,
                    onClick = { startRadio(seed) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                // What the button will start, before it is tapped.
                Text(
                    text = if (seed.isBlank()) {
                        stringResource(R.string.radio_start_top)
                    } else {
                        stringResource(R.string.radio_start_for_artist, seed)
                    },
                    style = Immersive.Subhead,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (artists.isNotEmpty()) {
            item(key = "radio:artists-header") { SectionHeader(stringResource(R.string.radio_artist_section)) }
            items(artists, key = { "radio:artist:" + it.first }) { artist ->
                ImmersiveListRow(
                    title = artist.first,
                    subtitle = stringResource(R.string.radio_artist_station_hint),
                    imageUrl = artist.second,
                    round = true,
                    onClick = { startRadio(artist.first) },
                )
            }
        }

        if (favourites.isNotEmpty()) {
            item(key = "radio:saved-header") { SectionHeader(stringResource(R.string.radio_your_stations)) }
            items(favourites, key = { "radio:saved:" + it.stationUuid }) { StationRow(it) }
        }

        item(key = "radio:popular-header") { SectionHeader(stringResource(R.string.live_radio_popular)) }
        when (val state = popular) {
            is Response.Loading -> immersiveSongListSkeleton(keyPrefix = "radio:skeleton")
            is Response.Error -> item(key = "radio:failed") {
                ImmersiveMessageState(
                    message = stringResource(R.string.radio_empty_stations),
                    actionLabel = stringResource(R.string.home_retry),
                    onAction = { attempt++ },
                )
            }
            is Response.Success -> if (state.data.isEmpty()) {
                item(key = "radio:empty") {
                    ImmersiveMessageState(
                        message = stringResource(R.string.radio_empty_stations),
                        actionLabel = stringResource(R.string.home_retry),
                        onAction = { attempt++ },
                    )
                }
            } else {
                items(state.data, key = { "radio:" + it.stationUuid }) { StationRow(it) }
            }
        }

        item(key = "radio:browse") {
            ImmersiveButton(
                text = stringResource(R.string.radio_browse_stations),
                onClick = { navController.navigate(Routes.LiveRadio.route) },
                modifier = Modifier.padding(horizontal = Immersive.Gutter, vertical = 16.dp),
            )
        }
    }
}

/**
 * The artists behind the last songs opened in Search (name, and that song's cover), most recent
 * first, each once: what an artist row can stand on without asking anyone.
 */
private fun recentArtists(context: Context): List<Pair<String, String?>> =
    getRecentItems(context)
        .asSequence()
        .filter { it.singer.isNotBlank() }
        .distinctBy { it.singer.lowercase() }
        .map { it.singer.trim() to it.image.ifBlank { null } }
        .take(8)
        .toList()

/** A station as a row: tap to play it, the heart saves it to this phone's favourites. */
@Composable
private fun StationRow(station: RadioStation) {
    val currentId by Graph.currentSongState.songId
    val current = currentId == RadioPlayer.songIdFor(station)
    val fav = RadioFavoritesStore.isFavorite(station.stationUuid)
    ImmersiveListRow(
        title = station.name,
        subtitle = stationSubtitle(station),
        imageUrl = station.favicon.ifBlank { null },
        round = false,
        onClick = { RadioPlayer.play(station) },
        playing = current && Graph.currentSongState.playingState.value,
        trailing = {
            Icon(
                if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = stringResource(if (fav) R.string.live_radio_unfavorite else R.string.live_radio_favorite),
                tint = if (fav) Immersive.Accent else Immersive.TextSecondary,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .immersiveClickable(onClick = { RadioFavoritesStore.toggle(station) }, pressedScale = 0.9f)
                    .padding(7.dp),
            )
        },
    )
}
