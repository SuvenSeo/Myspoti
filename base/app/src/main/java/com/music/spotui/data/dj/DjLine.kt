package com.music.spotui.data.dj

/** The day period a line may name, on the phone's own clock. */
enum class DjPeriod { MORNING, AFTERNOON, EVENING, NIGHT }

/** How much the DJ says: the switch the player and the settings offer. */
enum class DjStrength(val stored: Int) {
    /** It never speaks. */
    OFF(0),

    /** It introduces the next song: what it is and where it comes from. */
    INTRODUCTIONS(1),

    /** Those, and what the phone's own listening history knows: plays, years, streaks, returns. */
    HISTORY(2);

    companion object {
        fun of(stored: Int): DjStrength = entries.firstOrNull { it.stored == stored } ?: OFF
    }
}

/**
 * The kinds of line the DJ can say. A template is picked from the facts and filled by the screen
 * (its words live in the strings, in every language the app is translated to); this layer only
 * decides *which* one, so the choice is a pure, tested function.
 *
 * [history] marks the ones that read the listening history: only the strongest setting says them.
 */
enum class DjTemplate(val history: Boolean) {
    /** "Karma Police has been in your library since 2019 and you have never played it." */
    NEVER_PLAYED(true),

    /** "Here is Everything in Its Right Place, from the album you played straight through last March." */
    STRAIGHT_THROUGH(true),

    /** "3 in a row from In Rainbows: Nude." */
    STREAK(true),

    /** "Nude, back after 7 months." */
    RETURNING(true),

    /** "The first Radiohead song on this phone: Nude." */
    FIRST_ARTIST(true),

    /** "Nude again: that is 9 plays this year." */
    MOST_PLAYED(true),

    /** "First time on this phone: Nude by Radiohead." */
    FIRST_PLAY(false),

    /** "Nude, from In Rainbows." */
    FROM_ALBUM(false),

    /** "Nude, from your playlist Late Night Drive." */
    FROM_PLAYLIST(false),

    /** "Evening. Nude, by Radiohead." */
    TIME_OF_DAY(false),

    /** "Nude, by Radiohead." */
    PLAIN(false),
}

/** One line: the template chosen and the facts that fill it. [text] is made by the screen. */
data class DjLine(val template: DjTemplate, val facts: DjFacts)

/**
 * Picks what the DJ says about a song. Deterministic: the same facts always give the same template,
 * so a test can pin every rule, and the app never surprises itself between two reads of the same
 * song. The variety comes from the facts changing (plays, streaks, the hour, the playlist), never
 * from a random number.
 */
object DjLineGenerator {
    /**
     * The template for [facts] at [strength], or null when the setting is off (the caller's own
     * screen still says nothing then). [avoid] is the template the previous line used: it is passed
     * over when another one fits, so two lines in a row never read the same way.
     */
    fun pick(facts: DjFacts, strength: DjStrength, avoid: DjTemplate? = null): DjLine? {
        if (strength == DjStrength.OFF) return null
        val candidates = candidates(facts, strength)
        val template = candidates.firstOrNull { it != avoid } ?: candidates.firstOrNull() ?: return null
        return DjLine(template, facts)
    }

    /** Every template that fits these facts, dearest first. */
    fun candidates(facts: DjFacts, strength: DjStrength): List<DjTemplate> {
        if (strength == DjStrength.OFF) return emptyList()
        val out = mutableListOf<DjTemplate>()
        if (strength == DjStrength.HISTORY) {
            if (facts.firstPlayEver && (facts.addedYear ?: facts.year) <= facts.year - 1) out += DjTemplate.NEVER_PLAYED
            if (facts.albumThrough != null) out += DjTemplate.STRAIGHT_THROUGH
            if (facts.albumStreak >= 3) out += DjTemplate.STREAK
            if ((facts.monthsSinceLastPlay ?: 0) >= 2) out += DjTemplate.RETURNING
            if (facts.firstPlayOfArtist && !facts.firstPlayEver) out += DjTemplate.FIRST_ARTIST
            if (facts.playsThisYear >= 5) out += DjTemplate.MOST_PLAYED
        }
        if (facts.firstPlayEver) out += DjTemplate.FIRST_PLAY
        if (facts.playlist != null) out += DjTemplate.FROM_PLAYLIST
        out += DjTemplate.TIME_OF_DAY
        if (facts.album.isNotBlank()) out += DjTemplate.FROM_ALBUM
        out += DjTemplate.PLAIN
        return out.distinct()
    }
}
