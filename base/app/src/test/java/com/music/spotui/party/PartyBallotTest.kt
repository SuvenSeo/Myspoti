/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.party

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PartyBallotTest {
    @Test fun aGuestVotesOncePerSong() {
        val ballot = PartyBallot()
        assertEquals(1, ballot.set("ana", "spotify:track:a", true))
        assertEquals(1, ballot.set("ana", "spotify:track:a", true))
        assertTrue(ballot.voted("ana", "spotify:track:a"))
        assertEquals(1, ballot.count("spotify:track:a"))
    }

    @Test fun aSecondGuestAddsToTheCount() {
        val ballot = PartyBallot()
        ballot.set("ana", "spotify:track:a", true)
        assertEquals(2, ballot.set("ben", "spotify:track:a", true))
        assertEquals(mapOf("spotify:track:a" to 2), ballot.counts())
        assertEquals(setOf("ana", "ben"), ballot.voters("spotify:track:a"))
    }

    @Test fun aVoteCanBeTakenBack() {
        val ballot = PartyBallot()
        ballot.set("ana", "spotify:track:a", true)
        ballot.set("ben", "spotify:track:a", true)
        assertEquals(1, ballot.set("ana", "spotify:track:a", false))
        assertFalse(ballot.voted("ana", "spotify:track:a"))
        assertEquals(0, ballot.set("ben", "spotify:track:a", false))
        assertEquals(0, ballot.count("spotify:track:a"))
        assertTrue(ballot.counts().isEmpty())
    }

    @Test fun aTapTogglesTheSameButton() {
        val ballot = PartyBallot()
        assertEquals(1, ballot.toggle("ana", "spotify:track:a"))
        assertTrue(ballot.voted("ana", "spotify:track:a"))
        assertEquals(0, ballot.toggle("ana", "spotify:track:a"))
        assertFalse(ballot.voted("ana", "spotify:track:a"))
    }

    @Test fun aGuestWhoLeavesTakesTheirVotes() {
        val ballot = PartyBallot()
        ballot.set("ana", "spotify:track:a", true)
        ballot.set("ben", "spotify:track:a", true)
        ballot.set("ana", "spotify:track:b", true)
        ballot.forget("ana")
        assertEquals(1, ballot.count("spotify:track:a"))
        assertEquals(0, ballot.count("spotify:track:b"))
    }

    @Test fun onlyTheRoomsVotesCount() {
        val ballot = PartyBallot()
        ballot.set("ana", "spotify:track:a", true)
        ballot.set("ben", "spotify:track:a", true)
        ballot.retain(setOf("ben"))
        assertEquals(1, ballot.count("spotify:track:a"))
        ballot.retain(emptySet())
        assertTrue(ballot.counts().isEmpty())
    }

    @Test fun clearingOneSongLeavesTheOthers() {
        val ballot = PartyBallot()
        ballot.set("ana", "spotify:track:a", true)
        ballot.set("ana", "spotify:track:b", true)
        ballot.clearSong("spotify:track:a")
        assertEquals(0, ballot.count("spotify:track:a"))
        assertEquals(1, ballot.count("spotify:track:b"))
        ballot.clear()
        assertTrue(ballot.counts().isEmpty())
    }

    @Test fun theMostVotedSongLeadsAndTiesKeepTheEarlierAdd() {
        val added = listOf("a", "b", "c", "d")
        val votes = mapOf("a" to 2, "b" to 5, "c" to 2, "d" to 5)
        assertEquals(listOf("b", "d", "a", "c"), PartyRanking.rank(added, votes))
    }

    @Test fun songsWithoutAVoteKeepTheirOrder() {
        assertEquals(listOf("a", "b", "c"), PartyRanking.rank(listOf("a", "b", "c"), emptyMap()))
        // A vote count for a song that is no longer queued changes nothing.
        assertEquals(listOf("a", "b"), PartyRanking.rank(listOf("a", "b"), mapOf("gone" to 9)))
    }

    @Test fun anOrderedQueueNeedsNoMoves() {
        assertTrue(PartyRanking.plan(listOf("a", "b", "c"), listOf("a", "b", "c")).isEmpty())
    }

    @Test fun thePlanMovesOnlyTheSongsOutOfPlace() {
        val current = listOf("a", "b", "c")
        val want = listOf("c", "a", "b")
        assertEquals(listOf(PartyMove("a", "c"), PartyMove("b", "a")), PartyRanking.plan(current, want))
    }

    @Test fun thePlanSettlesEveryArrangement() {
        val arrangements = listOf(
            listOf("a", "b", "c", "d"), listOf("d", "c", "b", "a"), listOf("b", "d", "a", "c"),
            listOf("c", "a", "d", "b"), listOf("d", "a", "b", "c"),
        )
        val start = listOf("a", "b", "c", "d")
        for (want in arrangements) {
            val order = start.toMutableList()
            for (move in PartyRanking.plan(start, want)) {
                order.remove(move.uri)
                order.add(order.indexOf(move.after) + 1, move.uri)
            }
            assertEquals(want, order)
        }
    }

    @Test fun thePlanNeverTouchesASongOutsideTheParty() {
        // "x" is the player's own row: it stays where it is and the party's songs sort around it.
        val want = listOf("c", "a", "b")
        val plan = PartyRanking.plan(listOf("a", "x", "b", "c"), want)
        val order = listOf("a", "x", "b", "c").toMutableList()
        for (move in plan) {
            order.remove(move.uri)
            order.add(order.indexOf(move.after) + 1, move.uri)
        }
        assertEquals(want, order.filter { it != "x" })
        assertTrue("x" in order)
        assertTrue(plan.none { it.uri == "x" || it.after == "x" })
    }
}
