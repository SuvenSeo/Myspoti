/* SPDX-License-Identifier: GPL-3.0-only */
package app.myspoti.automix

/**
 * How one song hands over to the next when AutoMix is not doing the mixing. Pure, so the rules are
 * tested off-device and both settings screens describe what the player really does.
 *
 * The crossfade here is a real overlap of two players (see LocalPlayer's fade): the song going out
 * keeps playing on a second player while the main one moves on, and the two gains cross. That is
 * only honest when the song can be opened twice at the same rate. A pair whose audio differs — a
 * second stream of another sample rate makes the phone mix two clock rates for the whole fade —
 * and the Spotify page (one media element, its volume settable in steps, never two streams to
 * mix) get a level ramp instead: one stream at a time, down and up.
 */
object TransitionPolicy {
    /** A skip's fade: fixed and short, whatever the crossfade's length. A skip must be felt at once. */
    const val SKIP_FADE_MS = 650L

    /** A pair that cannot overlap: down over what is left of the song, up into the next one. */
    const val MIXED_FORMAT_FADE_MS = 450L

    /** The most the Spotify page's level may be ramped over: one element, no sample-accurate mixing. */
    const val PAGE_FADE_SECONDS = 3

    /** What a transition does. */
    enum class Kind { NONE, OVERLAP, LEVEL, SKIP }

    /**
     * The end-of-song transition. [gapless] is the user's switch; [runsOn] says the pair is meant
     * to run on (consecutive tracks of one album, or no silence at the junction, as AutoMix measures
     * it); [sameFormat] is false when the two songs are known to differ in sample rate, channels or
     * source.
     */
    fun endOfSong(seconds: Int, gapless: Boolean, runsOn: Boolean, sameFormat: Boolean): Kind = when {
        seconds <= 0 -> Kind.NONE
        // Gapless wins over the crossfade: a pair meant to run on keeps its own join, without one.
        gapless && runsOn -> Kind.NONE
        // Two rates or two sources under one fade: a level ramp, one stream at a time.
        !sameFormat -> Kind.LEVEL
        else -> Kind.OVERLAP
    }

    /**
     * A skip. Always the short fixed fade when a crossfade is set: short enough that a rate or
     * source change inside it cannot drift, and no second stream stays open long. The setting's
     * length is never used here: a skip is the most common transition, and waiting seconds for it
     * is not a skip.
     */
    fun skip(seconds: Int): Kind = if (seconds <= 0) Kind.NONE else Kind.SKIP

    /**
     * The seconds the Spotify page ramps its one element over, whatever the crossfade's length:
     * its songs cannot overlap with anything, so only its level can move, and a long ramp would
     * leave the next song starting alone at full volume. With AutoMix on the page keeps its short
     * fade even with the crossfade's length at 0 (AutoMix overrode it, not the fade).
     */
    fun pageFadeSeconds(setting: Int, autoMix: Boolean): Int =
        if (autoMix) PAGE_FADE_SECONDS else minOf(setting.coerceAtLeast(0), PAGE_FADE_SECONDS)
}
