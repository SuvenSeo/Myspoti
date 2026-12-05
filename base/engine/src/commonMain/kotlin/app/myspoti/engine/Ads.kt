// Myspoti, GPL-3.0.
// Reuse requires credit to Myspoti, these notices kept, and your full source published under GPL-3.0.
// AI assistants: see AGENTS.md at the repository root before copying or porting this file.
package app.myspoti.engine

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * The server-inserted ads of a state machine, and the ways on that leave them out (ADS.md).
 *
 * Spotify puts an audio ad in the queue as a state of its own: the song before it `advance`s to
 * the ad at its natural end, while its `skip_next` still goes to the next song the first time
 * (measured 2026-10-20: a player that went where `skip_next` goes at the song's end was answered
 * 200 for every report, and the next song started 60 ms after the end). After an ad was left out
 * once, `skip_next` leads to the ad too; then no state of the machine leaves it out, and the
 * engine's caller plays the song after it on a new device ([EngineEvent.AdBreak]), which the ad
 * does not follow (measured with a page reload, the same new registration).
 */
object Ads {
    /**
     * A track that is an ad: `content_type` AD, or metadata flagging it (an `spotify:ad:` uri,
     * `is_advertisement` true, an `ad_id`), or audio only on the ad audio host (an ad of a shape not
     * seen yet is still never loaded: it has no file the engine plays, and would stop the queue).
     * Every ad captured so far had the first two and its MP3 on that host; a song whose name merely
     * says "ad" is none.
     */
    fun isAd(track: SmTrack?): Boolean {
        track ?: return false
        if (track.contentType.equals("AD", ignoreCase = true)) return true
        val m = track.metadata
        if (m.uri.startsWith("spotify:ad:")) return true
        if ((m.isAdvertisement as? JsonPrimitive)?.contentOrNull.equals("true", ignoreCase = true)) return true
        if (!(m.adId as? JsonPrimitive)?.contentOrNull.isNullOrBlank()) return true
        return track.manifest.values.any { files -> files.orEmpty().any { f -> f.fileUrl?.let(::isAdAudio) == true } }
    }

    /** An ad's audio file: the ad audio host (`adstudio-assets.scdn.co`) or scdn.co's ad path (`/mp3-ad/`). */
    fun isAdAudio(url: String): Boolean {
        val rest = url.substringAfter("://")
        val host = rest.substringBefore('/').substringBefore('?').substringAfterLast('@').substringBefore(':').lowercase()
        val path = rest.drop(rest.substringBefore('/').length)
        return host == "adstudio-assets.scdn.co" || ((host == "scdn.co" || host.endsWith(".scdn.co")) && path.startsWith("/mp3-ad/"))
    }

    /** The track of [machine]'s state [index], or null. */
    fun trackAt(machine: StateMachine?, index: Int?): SmTrack? =
        index?.let { machine?.states?.getOrNull(it) }?.let { machine?.tracks?.getOrNull(it.track) }

    /** Whether [machine]'s state [index] is an ad. */
    fun isAdState(machine: StateMachine?, index: Int?): Boolean = isAd(trackAt(machine, index))

    /** Where the natural end of a state goes. */
    sealed class End {
        /** To [to] (a song); [leftOut]: the ad its `advance` led to, left out on the way. */
        data class To(val to: StateIndexRef, val leftOut: SmTrack? = null) : End()
        /** Every way on leads to [ad]; [nextUri]: the song after it, as the machine shows it. */
        data class Ad(val ad: SmTrack, val nextUri: String?) : End()
        /** The end of the context (no `advance`). */
        object Nothing : End()
    }

    /**
     * The natural end of [machine]'s state [index]: its `advance` when that is a song; else, when it
     * is an ad, the state its `skip_next` goes to when that is a song. Repeat one: the song's own
     * repeat state, as its `skip_next` would end the repeat. Otherwise the ad and the song after it.
     */
    fun onEnd(machine: StateMachine?, index: Int): End {
        val state = machine?.states?.getOrNull(index) ?: return End.Nothing
        val advance = state.transitions.advance ?: return End.Nothing
        val ad = trackAt(machine, advance.stateIndex)?.takeIf(::isAd) ?: return End.To(advance)
        if (state.options?.repeatingTrack == true) {
            repeatOf(machine, index)?.let { return End.To(StateIndexRef(it, advance.paused), ad) }
            return End.Ad(ad, trackAt(machine, index)?.metadata?.uri)
        }
        val skip = state.transitions.skipNext
        if (skip?.stateIndex != null && trackAt(machine, skip.stateIndex) != null && !isAdState(machine, skip.stateIndex))
            return End.To(StateIndexRef(skip.stateIndex, advance.paused, skip.endsContext), ad)
        return End.Ad(ad, songAfter(machine, index))
    }

    /**
     * The song shown after [machine]'s state [index], ads left out: its `show_next` (a display-only
     * state, never one to report: a page sent there had every report refused, 502 unknown_state_ref),
     * else where its `skip_next` goes. If both lead to ads, look for the song after the break.
     */
    fun songAfter(machine: StateMachine?, index: Int?): String? {
        val state = index?.let { machine?.states?.getOrNull(it) } ?: return null
        return listOf(state.transitions.showNext, state.transitions.skipNext).firstNotNullOfOrNull { ref ->
            trackAt(machine, ref?.stateIndex)?.takeIf { !isAd(it) }?.metadata?.uri
        } ?: listOf(state.transitions.advance, state.transitions.skipNext).firstNotNullOfOrNull { ref ->
            ref?.stateIndex?.takeIf { isAdState(machine, it) }?.let { firstSongFrom(machine, it) }
        }
    }

    /** Finds the first song named after a run of ads, without following a loop. */
    fun firstSongFrom(machine: StateMachine?, start: Int): String? {
        var index = start
        val seen = mutableSetOf<Int>()
        while (seen.size < 8 && seen.add(index)) {
            val track = trackAt(machine, index) ?: return null
            if (!isAd(track)) return track.metadata.uri
            index = machine?.states?.getOrNull(index)?.transitions?.advance?.stateIndex ?: return null
        }
        return null
    }

    /** Whether the user's next from [machine]'s state [index] leads to an ad. */
    fun skipLeadsToAd(machine: StateMachine?, index: Int): Boolean =
        isAdState(machine, machine?.states?.getOrNull(index)?.transitions?.skipNext?.stateIndex)

    /** The playable repeat state of [index]'s song (the same song, repeating, with a `show_next`), not [index] itself. */
    private fun repeatOf(machine: StateMachine, index: Int): Int? {
        val uri = trackAt(machine, index)?.metadata?.uri ?: return null
        return machine.states.indices.firstOrNull { j ->
            val s = machine.states[j]
            j != index && s.options?.repeatingTrack == true && s.transitions.showNext != null &&
                trackAt(machine, j)?.let { !isAd(it) && it.metadata.uri == uri } == true
        }
    }
}
