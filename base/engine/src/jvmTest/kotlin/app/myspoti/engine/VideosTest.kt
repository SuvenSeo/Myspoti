package app.myspoti.engine

import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/** Spotify's own videos: the item's video source, its manifest (made-up answers) and the MPD the player gets. */
@OptIn(ExperimentalEncodingApi::class)
class VideosTest {
    /** Widevine data with no box around it (a key id field), as a manifest may give it. */
    private val psshData = byteArrayOf(0x12, 0x10) + ByteArray(16) { it.toByte() }

    private fun manifest(
        encryption: String? = Base64.encode(psshData),
        end: Long = 1_801_250,
        profiles: String = """
            {"id": 11, "mime_type": "video/mp4", "video_codec": "avc1.64001f", "video_width": 1280, "video_height": 720, "max_bitrate": 2400000, "file_type": "mp4"},
            {"id": 10, "mime_type": "video/mp4", "video_codec": "avc1.4d401e", "video_width": 640, "video_height": 360, "max_bitrate": 700000, "file_type": "mp4"},
            {"id": 12, "mime_type": "video/mp4", "video_codec": "hev1.1.6.L120.90", "video_width": 1920, "video_height": 1080, "max_bitrate": 4000000, "file_type": "mp4"},
            {"id": 3, "mime_type": "audio/mp4", "audio_codec": "mp4a.40.2", "audio_bitrate": 128000, "file_type": "mp4"}
        """,
    ) = """
        {"base_urls": ["https://video.example.test/segments/v1/abc/"],
         "initialization_template": "{{profile_id}}/init.{{file_type}}",
         "segment_template": "{{profile_id}}/{{segment_timestamp}}.{{file_type}}?a=1&b=2",
         "contents": [{
           "encoding_id": "enc", "start_time_millis": 0, "end_time_millis": $end, "segment_length": 4,
           "profiles": [$profiles],
           "encryption_infos": [${encryption?.let { """{"key_system": "widevine", "encryption_scheme": "cenc", "encryption_data": "$it", "license_server_endpoint": "/widevine-license/v1/video/license"}""" } ?: ""}]
         }]}
    """.trimIndent()

    @Test
    fun manifest_gives_urls_templates_pictures_length_and_widevine() {
        val m = Videos.parseManifest(manifest())!!
        assertEquals(listOf("https://video.example.test/segments/v1/abc/"), m.baseUrls)
        assertEquals(4, m.segmentSeconds)
        assertEquals(1_801_250L, m.durationMs)
        assertEquals(listOf(11, 10, 12), m.videoProfiles.map { it.id })
        assertEquals("/widevine-license/v1/video/license", m.licencePath)
        // The data alone is boxed: size, "pssh", version 0, the Widevine system id, the data.
        val box = m.widevinePssh!!
        assertEquals(box.size, ((box[0].toInt() and 0xff) shl 24) or ((box[1].toInt() and 0xff) shl 16) or ((box[2].toInt() and 0xff) shl 8) or (box[3].toInt() and 0xff))
        assertEquals("pssh", box.copyOfRange(4, 8).decodeToString())
        assertEquals("edef8ba979d64acea3c827dcd51d21ed", box.copyOfRange(12, 28).joinToString("") { "%02x".format(it) })
        assertArrayEquals(psshData, box.copyOfRange(32, box.size))
    }

    @Test
    fun a_full_pssh_box_is_kept_as_it_is() {
        val box = Videos.psshBox(Base64.encode(psshData))!!
        assertArrayEquals(box, Videos.psshBox(Base64.encode(box)))
    }

    @Test
    fun a_source_in_the_clear_has_no_widevine_and_the_default_licence_path() {
        val m = Videos.parseManifest(manifest(encryption = null))!!
        assertNull(m.widevinePssh)
        assertEquals(Videos.DEFAULT_LICENCE_PATH, m.licencePath)
    }

    @Test
    fun a_manifest_missing_what_playing_needs_is_refused() {
        assertNull(Videos.parseManifest("not json"))
        assertNull(Videos.parseManifest("""{"base_urls": [], "initialization_template": "i", "segment_template": "s", "contents": [{}]}"""))
        assertNull(Videos.parseManifest(manifest(end = 0)))
        // Sound only: nothing to show.
        assertNull(Videos.parseManifest(manifest(profiles = """{"id": 3, "mime_type": "audio/mp4", "audio_codec": "mp4a.40.2"}""")))
    }

    @Test
    fun the_picture_is_h264_and_the_tallest_that_fits() {
        val m = Videos.parseManifest(manifest())!!
        assertEquals(11, Videos.pickProfile(m, 1080)!!.id)
        assertEquals(11, Videos.pickProfile(m, 720)!!.id)
        assertEquals(10, Videos.pickProfile(m, 480)!!.id)
        // Nothing small enough: the smallest there is.
        assertEquals(10, Videos.pickProfile(m, 240)!!.id)
    }

    @Test
    fun mpd_names_every_segment_by_its_start_in_seconds() {
        val m = Videos.parseManifest(manifest())!!
        val mpd = Videos.mpd(m, Videos.pickProfile(m, 720)!!)
        // 1801.25 s in 4 s segments: 450 whole ones, then 1.25 s, rounded up to 2 s.
        assertTrue("<S t=\"0\" d=\"4\" r=\"449\"/><S d=\"2\"/>" in mpd, mpd)
        assertTrue("mediaPresentationDuration=\"PT1801.250S\"" in mpd)
        assertTrue("initialization=\"https://video.example.test/segments/v1/abc/\$RepresentationID\$/init.mp4\"" in mpd)
        assertTrue("media=\"https://video.example.test/segments/v1/abc/\$RepresentationID\$/\$Time\$.mp4?a=1&amp;b=2\"" in mpd)
        assertTrue("<Representation id=\"11\" codecs=\"avc1.64001f\" bandwidth=\"2400000\" width=\"1280\" height=\"720\"/>" in mpd)
        assertTrue("urn:uuid:edef8ba9-79d6-4ace-a3c8-27dcd51d21ed" in mpd)
        assertTrue("<cenc:pssh>${Base64.encode(m.widevinePssh!!)}</cenc:pssh>" in mpd)
        // Only the picture: the player of the video is never heard.
        assertFalse("audio" in mpd)
    }

    @Test
    fun a_short_source_is_one_segment() {
        val m = Videos.parseManifest(manifest(end = 3_000))!!
        assertTrue("<SegmentTimeline><S t=\"0\" d=\"3\"/></SegmentTimeline>" in Videos.mpd(m, m.videoProfiles.first()))
    }

    @Test
    fun the_music_video_version_carries_its_source_and_the_song_none() {
        val media = EngineJson.decodeFromString(MediaResponse.serializer(), Fixtures.text("media-response.json"))
        val song = media.media.values.first()
        assertNull(Videos.sourceIdOf(song.item))
        val version = media.media[song.videoVersionUri]!!.item
        assertEquals("9228713245efbf7fd86d56039fdf58df", Videos.sourceIdOf(version))
    }

    @Test
    fun a_state_without_a_video_says_so_and_one_without_restrictions_does_not() {
        val rig = Rig(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined))
        val sm = EngineJson.decodeFromJsonElement(StateMachine.serializer(), rig.machine)
        assertTrue(Videos.saysNoVideo(sm.states[2]))
        assertFalse(Videos.saysNoVideo(sm.states[0]))
        assertFalse(Videos.saysNoVideo(null))
    }

    @Test
    fun the_video_follows_the_item_when_it_is_the_item_or_as_long_as_it() {
        val m = Videos.parseManifest(manifest())!!
        fun v(item: String, video: String, itemMs: Long, videoMs: Long) = ItemVideo(item, video, "s", itemMs, videoMs, m, emptyMap())
        assertTrue(v("spotify:episode:e", "spotify:episode:e", 1_801_000, 1_801_250).followsItem)
        assertTrue(v("spotify:track:a", "spotify:track:b", 150_226, 150_500).followsItem)
        // The captured music video: 9.5 s longer than its song (an intro), not on the song's time.
        assertFalse(v("spotify:track:a", "spotify:track:b", 150_226, 159_743).followsItem)
    }

    private fun episodeMedia(uri: String) = """
        {"media": {"$uri": {"item": {
          "metadata": {"uri": "$uri", "name": "Episode", "duration": 1801000},
          "manifest": {
            "file_ids_mp4": [{"bitrate": 128000, "file_id": "aaaa", "track_type": "AUDIO", "format": "10"}],
            "manifest_ids_video": [{"file_id": "0123456789abcdef0123456789abcdef", "track_type": "VIDEO"}]
          },
          "video_id": "0123456789abcdef0123456789abcdef", "track_type": "VIDEO", "content_type": "EPISODE"}}}}
    """.trimIndent()

    @Test
    fun an_episode_video_is_found_from_its_media_answer_then_its_manifest() = runTest {
        val rig = Rig(backgroundScope)
        rig.start()
        val uri = "spotify:episode:EpisodeWithVideo0000001"
        rig.http.bodies["/track-playback/v1/media/$uri"] = episodeMedia(uri)
        rig.http.bodies["/manifests/v9/json/sources/0123456789abcdef0123456789abcdef/options/supports_drm"] = manifest()
        val v = rig.engine.video(uri)!!
        assertEquals(uri, v.videoUri)
        assertEquals("0123456789abcdef0123456789abcdef", v.sourceId)
        assertTrue(v.followsItem)
        val asked = rig.http.requests.last()
        assertTrue(asked.url.endsWith("/manifests/v9/json/sources/0123456789abcdef0123456789abcdef/options/supports_drm"))
        assertTrue(asked.headers["authorization"]!!.startsWith("Bearer "))
        assertEquals("https://open.spotify.com", v.cdnHeaders["origin"])
        assertNull(v.cdnHeaders["authorization"])

        // The licence goes to the video's endpoint on spclient, the challenge as it is.
        rig.http.bodies["/widevine-license/v1/video/license"] = "licence"
        val licence = rig.engine.videoLicence(v).licence(byteArrayOf(1, 2, 3))
        assertEquals("licence", licence.decodeToString())
        val post = rig.http.requests.last()
        assertEquals("POST", post.method)
        assertTrue(post.url.startsWith(rig.engine.spclient + "/widevine-license/v1/video/license"))
        assertArrayEquals(byteArrayOf(1, 2, 3), post.body)
    }

    @Test
    fun the_song_playing_with_no_video_asks_nothing() = runTest {
        val rig = Rig(backgroundScope)
        rig.start()
        rig.engine.handleDealerFrame(rig.replaceState(2, paused = true, seekTo = 0))
        val before = rig.http.requests.size
        assertNull(rig.engine.video(rig.trackUriOf(2)))
        assertEquals(before, rig.http.requests.size)
    }

    @Test
    fun a_song_music_video_comes_from_its_video_version() = runTest {
        val rig = Rig(backgroundScope)
        rig.start()
        // The captured media answer: a song and its music video version, 9.5 s longer.
        val song = "spotify:track:R3tHj8qrkVcHgHXlFFZCOG"
        rig.http.bodies["/manifests/v9/json/sources/9228713245efbf7fd86d56039fdf58df/"] = manifest(end = 159_743)
        val v = rig.engine.video(song)!!
        assertEquals("spotify:track:o043CggDYuQsh5kck1P1Vt", v.videoUri)
        assertEquals(150_226L, v.itemDurationMs)
        assertEquals(159_743L, v.videoItemDurationMs)
        assertFalse(v.followsItem)
    }

    @Test
    fun an_item_spotify_keeps_no_video_of_gives_none() = runTest {
        val rig = Rig(backgroundScope)
        rig.start()
        // Not in the media answer at all, and an episode with audio only.
        assertNull(rig.engine.video("spotify:episode:NotInTheAnswer00000001"))
        val uri = "spotify:episode:AudioOnly0000000000001"
        rig.http.bodies["/track-playback/v1/media/$uri"] = episodeMedia(uri).replace(""""manifest_ids_video": [{"file_id": "0123456789abcdef0123456789abcdef", "track_type": "VIDEO"}]""", """"manifest_ids_video": []""")
            .replace(""""video_id": "0123456789abcdef0123456789abcdef"""", """"video_id": null""")
        assertNull(rig.engine.video(uri))
        assertEquals(0, rig.http.count("/manifests/"))
    }
}
