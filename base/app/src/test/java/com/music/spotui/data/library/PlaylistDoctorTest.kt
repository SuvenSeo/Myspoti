package com.music.spotui.data.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistDoctorTest {
    private fun track(id: String, uid: String = "u-$id", playable: Boolean = true) =
        DoctorTrack("spotify:track:$id", uid, "Song $id", "Artist", "Album", 200_000, playable)

    private fun playlist(id: String, name: String = id, editable: Boolean = true, vararg ids: String) =
        DoctorPlaylist(id, name, editable, ids.map { track(it) })

    @Test fun aSongTwiceIsOneFindingNamingTheRepeat() {
        val p = DoctorPlaylist("p", "Mix", true, listOf(track("a"), track("b"), track("a"), track("a")))
        val f = DoctorRules.find(listOf(p), emptyMap()).filterIsInstance<DoctorFinding.Duplicates>().single()
        assertEquals(listOf("Song a"), f.titles)
        assertEquals("the repeats after the first are removed", listOf("u-a", "u-a"), f.uids)
    }

    @Test fun aPlaylistOfDistinctSongsHasNoDuplicateFinding() {
        val p = playlist("p", "Mix", true, "a", "b", "c")
        assertTrue(DoctorRules.find(listOf(p), emptyMap()).none { it is DoctorFinding.Duplicates })
    }

    @Test fun aPlaylistThatCannotBeEditedOffersNoRemoval() {
        val p = DoctorPlaylist("p", "Mix", editable = false, listOf(track("a"), track("a")))
        assertTrue(DoctorRules.find(listOf(p), emptyMap()).none { it is DoctorFinding.Duplicates })
    }

    @Test fun theSamePlaylistTwiceIsFoundByNameAndSongs() {
        val a = playlist("a", "Road trip", true, "1", "2", "3")
        val b = playlist("b", "road TRIP", true, "3", "2", "1")
        val f = DoctorRules.find(listOf(a, b), emptyMap()).filterIsInstance<DoctorFinding.SameTwice>().single()
        assertEquals("a", f.first.id)
        assertEquals("b", f.second.id)
    }

    @Test fun sameSongsUnderAnotherNameIsNearIdentical() {
        val a = playlist("a", "Morning", true, "1", "2", "3")
        val b = playlist("b", "Morning drive", true, "3", "1", "2")
        val f = DoctorRules.find(listOf(a, b), emptyMap()).filterIsInstance<DoctorFinding.NearIdentical>().single()
        assertEquals(3, f.shared)
        assertEquals(0, f.onlyFirst)
        assertEquals(0, f.onlySecond)
    }

    @Test fun nearlyTheSameSongsIsNearIdentical() {
        val a = playlist("a", "A", true, *(1..20).map { it.toString() }.toTypedArray())
        val b = playlist("b", "B", true, *(1..19).map { it.toString() }.toTypedArray(), "21")
        val f = DoctorRules.find(listOf(a, b), emptyMap()).filterIsInstance<DoctorFinding.NearIdentical>().single()
        assertEquals(19, f.shared)
        assertEquals(1, f.onlyFirst)
        assertEquals(1, f.onlySecond)
    }

    @Test fun twoListsSharingLittleAreLeftAlone() {
        val a = playlist("a", "A", true, "1", "2", "3", "4")
        val b = playlist("b", "B", true, "1", "5", "6", "7")
        assertTrue(DoctorRules.find(listOf(a, b), emptyMap()).none { it is DoctorFinding.NearIdentical })
    }

    @Test fun twoTinyListsAreNotTheSameList() {
        val a = playlist("a", "A", true, "1", "2")
        val b = playlist("b", "B", true, "2", "1")
        assertTrue(DoctorRules.find(listOf(a, b), emptyMap()).none { it is DoctorFinding.NearIdentical })
    }

    @Test fun aTrackSpotifyNoLongerPlaysIsAFinding() {
        val p = DoctorPlaylist("p", "Mix", true, listOf(track("a"), track("b", playable = false)))
        val f = DoctorRules.find(listOf(p), emptyMap()).filterIsInstance<DoctorFinding.Unplayable>().single()
        assertEquals(listOf("Song b"), f.titles)
        assertEquals(listOf("u-b"), f.uids)
    }

    @Test fun anEmptyPlaylistIsAFindingOnlyWhenItWasReadWhole() {
        val empty = DoctorPlaylist("p", "Empty", true, emptyList())
        assertTrue(DoctorRules.find(listOf(empty), emptyMap()).any { it is DoctorFinding.Empty })
        val unread = empty.copy(complete = false)
        assertTrue(DoctorRules.find(listOf(unread), emptyMap()).none { it is DoctorFinding.Empty })
    }

    @Test fun aPlaylistLastUsedOverAYearAgoIsStale() {
        val now = 1_800_000_000_000L
        val p = playlist("p", "Old", true, "a")
        val used = mapOf("p" to now - 400L * 86_400_000)
        val f = DoctorRules.find(listOf(p), used, now).filterIsInstance<DoctorFinding.Stale>().single()
        assertEquals(now - 400L * 86_400_000, f.lastUsedMs)
    }

    @Test fun aPlaylistWithNoSignOfUseIsNotCalledStale() {
        val p = playlist("p", "New", true, "a")
        assertTrue(DoctorRules.find(listOf(p), emptyMap()).none { it is DoctorFinding.Stale })
    }

    @Test fun findingsAreStableAcrossRuns() {
        val a = playlist("a", "A", true, "1", "2", "3")
        val b = playlist("b", "B", true, "3", "2", "1")
        val first = DoctorRules.find(listOf(a, b), emptyMap()).map { it.key }
        val second = DoctorRules.find(listOf(a, b), emptyMap()).map { it.key }
        assertEquals(first, second)
    }

    @Test fun aBackupRoundTrips() {
        val playlists = listOf(
            PlaylistBackup.Playlist("Favourites", "the good ones", listOf(
                PlaylistBackup.Track("spotify:track:1", "One", "A", "Album", 210_000),
                PlaylistBackup.Track("spotify:track:2", "Two", "B", "Album", 180_000),
            )),
            PlaylistBackup.Playlist("Empty one", "", emptyList()),
        )
        val decoded = PlaylistBackup.decode(PlaylistBackup.encode(playlists, 1L))
        assertEquals(playlists, decoded)
    }

    @Test fun somethingThatIsNotABackupIsRefused() {
        assertNull(PlaylistBackup.decode("{}"))
        assertNull(PlaylistBackup.decode("not json at all"))
        assertNull(PlaylistBackup.decode("{\"format\":\"myspoti-playlists\"}"))
    }

    @Test fun anM3uListsEachSongWithItsLink() {
        val m3u = PlaylistBackup.m3u("Road trip", listOf(
            PlaylistBackup.Track("spotify:track:abc123", "Song", "Band", durationMs = 185_000),
        ))
        assertTrue(m3u.startsWith("#EXTM3U\n#PLAYLIST:Road trip\n"))
        assertTrue(m3u.contains("#EXTINF:185,Band - Song\n"))
        assertTrue(m3u.contains("https://open.spotify.com/track/abc123\n"))
    }

    @Test fun aPhoneFileKeepsItsOwnUriInTheM3u() {
        val m3u = PlaylistBackup.m3u("Phone", listOf(PlaylistBackup.Track("content://media/1", "Song", "Band")))
        assertTrue(m3u.contains("content://media/1\n"))
        assertFalse(m3u.contains("open.spotify.com"))
    }

    @Test fun aBrokenLineInAM3uNameIsFlattened() {
        val m3u = PlaylistBackup.m3u("One\nTwo", listOf(PlaylistBackup.Track("spotify:track:1", "S\nT", "A")))
        assertEquals(1, m3u.lines().count { it.startsWith("#PLAYLIST:") })
        assertTrue(m3u.contains("#EXTINF:0,A - S T"))
    }

    @Test fun aBackupFileNameHasNoAwkwardCharacters() {
        assertEquals("myspoti-playlists-2026-12-07.json", PlaylistBackup.fileName("myspoti-playlists", "json", "2026-12-07"))
    }

    @Test fun aDoctorTrackKnowsItsIdForKey() {
        assertEquals("abc", track("abc").key)
        assertEquals("content://x", DoctorTrack("content://x", "", "T", "A").key)
        assertNotNull(track("abc").key)
    }
}
