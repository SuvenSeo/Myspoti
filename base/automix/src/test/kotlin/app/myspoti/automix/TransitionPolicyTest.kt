/* SPDX-License-Identifier: GPL-3.0-only */
package app.myspoti.automix

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TransitionPolicyTest {
    @Test fun crossfadeOffTouchesNothing() {
        assertEquals(TransitionPolicy.Kind.NONE, TransitionPolicy.endOfSong(0, gapless = true, runsOn = false, sameFormat = true))
        assertEquals(TransitionPolicy.Kind.NONE, TransitionPolicy.endOfSong(0, gapless = false, runsOn = true, sameFormat = false))
        assertEquals(TransitionPolicy.Kind.NONE, TransitionPolicy.skip(0))
    }

    @Test fun gaplessJoinsAlbumTracksWithoutACrossfade() {
        val joined = TransitionPolicy.endOfSong(8, gapless = true, runsOn = true, sameFormat = true)
        assertEquals(TransitionPolicy.Kind.NONE, joined)
        // Gapless off: the same pair takes the crossfade the setting asks for.
        assertEquals(TransitionPolicy.Kind.OVERLAP, TransitionPolicy.endOfSong(8, gapless = false, runsOn = true, sameFormat = true))
    }

    @Test fun aDifferentFormatRampsInsteadOfOverlapping() {
        assertEquals(TransitionPolicy.Kind.LEVEL, TransitionPolicy.endOfSong(8, gapless = true, runsOn = false, sameFormat = false))
        assertEquals(TransitionPolicy.Kind.OVERLAP, TransitionPolicy.endOfSong(8, gapless = false, runsOn = false, sameFormat = true))
    }

    @Test fun aSkipIsAlwaysTheShortFixedFade() {
        assertEquals(TransitionPolicy.Kind.SKIP, TransitionPolicy.skip(1))
        // The setting's length never reaches a skip: 12 s is the longest the app offers.
        assertEquals(TransitionPolicy.Kind.SKIP, TransitionPolicy.skip(12))
        // Short enough to be heard as a skip, long enough to be a fade and not two clicks.
        assertTrue(TransitionPolicy.SKIP_FADE_MS in 400..1_200)
        assertTrue(TransitionPolicy.SKIP_FADE_MS < TransitionPolicy.PAGE_FADE_SECONDS * 1000L)
    }

    @Test fun thePageOnlyEverRampsShortly() {
        assertEquals(TransitionPolicy.PAGE_FADE_SECONDS, TransitionPolicy.pageFadeSeconds(12, autoMix = false))
        assertEquals(2, TransitionPolicy.pageFadeSeconds(2, autoMix = false))
        assertEquals(0, TransitionPolicy.pageFadeSeconds(0, autoMix = false))
        // AutoMix overrode the crossfade: the page keeps its short fade rather than none.
        assertEquals(TransitionPolicy.PAGE_FADE_SECONDS, TransitionPolicy.pageFadeSeconds(0, autoMix = true))
    }
}
