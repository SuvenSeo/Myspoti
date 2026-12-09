package com.music.spotui.data.api

import com.music.spotui.data.entity.LyricLine
import com.music.spotui.data.entity.LyricWord
import com.music.spotui.data.entity.Lyrics
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class LyricsWordSelectionTest {
    private fun source(name: String, words: List<LyricWord>? = null) =
        Lyrics(listOf(LyricLine(1_000, "Evening Signal", words)), synced = true, provider = name)

    private val untimed = source("line only")
    private val starts = source("starts only", listOf(LyricWord(1_000, 1_000, "Evening")))
    private val timed = source("real interval", listOf(LyricWord(1_000, 1_600, "Evening")))

    @Test fun earlierLineOnlyAndRejectedAnswersDoNotMaskLaterExactTiming() = runBlocking {
        val rejected = timed.copy(provider = "wrong recording")
        val attempted = mutableListOf<String?>()
        val result = LyricsApi.selectWordTiming(untimed, listOf({ untimed }, { rejected }, { timed })) {
            attempted += it.provider
            it.takeIf { candidate -> candidate !== rejected }
        }
        assertSame(timed, result)
        assertEquals(listOf(rejected.provider, timed.provider), attempted)
    }

    @Test fun genuineIntervalsTakePriorityOverGenuineStartsOnly() = runBlocking {
        val result = LyricsApi.selectWordTiming(starts, listOf({ untimed }, { timed })) { it }
        assertSame(timed, result)
    }

    @Test fun knownStartsRemainWhenNoTrustedIntervalsAreAvailable() = runBlocking {
        val result = LyricsApi.selectWordTiming(starts, listOf({ timed })) { null }
        assertSame(starts, result)
    }
}
