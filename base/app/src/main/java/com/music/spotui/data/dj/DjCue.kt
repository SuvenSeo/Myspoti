package com.music.spotui.data.dj

/** Why the DJ is quiet: one class per rule, so the tests name the rule they exercise. */
enum class DjSilent {
    OFF,
    NOTHING_TO_SAY,
    NO_VOICE,
    NO_HEADPHONES,
    AD,
    EPISODE,
    USER_SKIP,
    FIRST_30_SECONDS,
    NOT_YET,
    TWICE_IN_A_ROW,
    ALREADY_MENTIONED,
    PAUSED,
    CASTING,
}

sealed interface DjDecision {
    data class Speak(val line: DjLine) : DjDecision
    data class Silent(val reason: DjSilent) : DjDecision
}

/**
 * When the DJ may speak. A line leads into the next song: it is spoken over the last seconds of the
 * one playing, under the music, so the song coming in starts clean and its first 30 s are never
 * talked over.
 *
 * Every rule lives here, in one pure function over plain values: the audio path only carries out
 * the answer. The rules, in the order they are checked:
 *
 * - the setting is off, or nothing fits this song;
 * - the phone has no voice the DJ can use, or the user asked for lines with headphones only and
 *   none are on;
 * - an ad is playing or comes next, or the song is (or is followed by) a podcast episode;
 * - the user just skipped: a skip is theirs, never the DJ's cue;
 * - the song playing has not had its first 30 s yet;
 * - it is not the last seconds of the playing song yet, or that song was already announced;
 * - a line played at the end of the song before this one: never two in a row;
 * - the music is paused.
 */
object DjCue {
    /** The playing song's first seconds: a line never starts here, and a shorter listen is a skip's. */
    const val FIRST_SECONDS_MS = 30_000L

    /** How close to the end a line starts, so it lands in the transition and not on the next song. */
    const val LEAD_WINDOW_MS = 7_000L

    /** Two lines closer than this are one announcement, never two. */
    const val MIN_GAP_MS = 40_000L

    data class Input(
        val strength: DjStrength,
        val line: DjLine?,
        val ttsReady: Boolean,
        val headphonesRequired: Boolean,
        val headphonesAttached: Boolean,
        val adPlaying: Boolean,
        val nextIsAd: Boolean = false,
        val episode: Boolean,
        val nextIsEpisode: Boolean = false,
        val playing: Boolean,
        /** The current song's uri. */
        val trackKey: String,
        /** The song before it in the queue's run, for the "two in a row" rule. */
        val previousTrackKey: String?,
        /** The song a line was last spoken over, if one has been. */
        val lastSpokenAtTrack: String?,
        val msSinceLastLine: Long,
        /** The playing song has had its cue already. */
        val cuedThisTrack: Boolean,
        val positionMs: Long,
        val durationMs: Long,
        val userSkipped: Boolean,
        /** The phone is casting: the music is elsewhere and a voice here would only confuse. */
        val casting: Boolean = false,
    )

    fun decide(input: Input): DjDecision {
        if (input.strength == DjStrength.OFF) return DjDecision.Silent(DjSilent.OFF)
        val line = input.line ?: return DjDecision.Silent(DjSilent.NOTHING_TO_SAY)
        if (!input.ttsReady) return DjDecision.Silent(DjSilent.NO_VOICE)
        if (input.headphonesRequired && !input.headphonesAttached) return DjDecision.Silent(DjSilent.NO_HEADPHONES)
        if (input.casting) return DjDecision.Silent(DjSilent.CASTING)
        if (input.adPlaying || input.nextIsAd) return DjDecision.Silent(DjSilent.AD)
        if (input.episode || input.nextIsEpisode) return DjDecision.Silent(DjSilent.EPISODE)
        if (input.userSkipped) return DjDecision.Silent(DjSilent.USER_SKIP)
        if (input.positionMs < FIRST_SECONDS_MS) return DjDecision.Silent(DjSilent.FIRST_30_SECONDS)
        if (!input.playing) return DjDecision.Silent(DjSilent.PAUSED)
        if (input.cuedThisTrack) return DjDecision.Silent(DjSilent.ALREADY_MENTIONED)
        // A line played at the end of the song right before this one: two in a row.
        if (input.lastSpokenAtTrack != null && input.lastSpokenAtTrack == input.previousTrackKey)
            return DjDecision.Silent(DjSilent.TWICE_IN_A_ROW)
        if (input.msSinceLastLine < MIN_GAP_MS) return DjDecision.Silent(DjSilent.TWICE_IN_A_ROW)
        if (input.durationMs <= FIRST_SECONDS_MS) return DjDecision.Silent(DjSilent.NOT_YET)
        val remaining = input.durationMs - input.positionMs
        if (remaining > LEAD_WINDOW_MS) return DjDecision.Silent(DjSilent.NOT_YET)
        return DjDecision.Speak(line)
    }

    /**
     * Whether a line spoken now would fit in the song's last seconds: the ticking watch asks this
     * before it goes through every other rule, since it runs once a second.
     */
    fun inLeadWindow(positionMs: Long, durationMs: Long): Boolean =
        durationMs > FIRST_SECONDS_MS && positionMs >= FIRST_SECONDS_MS &&
            durationMs - positionMs <= LEAD_WINDOW_MS
}
