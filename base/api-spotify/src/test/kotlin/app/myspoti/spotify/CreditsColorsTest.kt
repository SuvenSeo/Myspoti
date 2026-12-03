package app.myspoti.spotify

import app.myspoti.api.ServerColors
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** The credits card's grouping and the two colour calls' parsing. */
class CreditsColorsTest {
    private fun json(text: String) = kotlinx.serialization.json.Json.parseToJsonElement(text)

    private fun credits(vararg rows: Triple<String, String, String>) = json(
        """{"data":{"trackUnion":{"creditsTrait":{"contributors":{"items":[""" +
            rows.joinToString(",") { (name, role, uri) ->
                """{"name":"$name","role":"$role","roleGroup":{"name":"group"},"uri":"$uri"}"""
            } +
            """]}}}}}""",
    )

    // ── Credits ──

    @Test fun peopleWithTheSameRoleShareOneEntry() {
        val roles = creditsFrom(
            credits(
                Triple("Ana", "Writer", "spotify:artist:a"),
                Triple("Bo", "Writer", "spotify:artist:b"),
                Triple("Cy", "Producer", "spotify:artist:c"),
            ),
        )
        assertEquals(listOf("Writer", "Producer"), roles.map { it.role })
        assertEquals(listOf("Ana", "Bo"), roles.first().artists.map { it.name })
        assertEquals("spotify:artist:b", roles.first().artists[1].uri)
    }

    @Test fun theOrderIsTheServersAndARepeatedNameIsDropped() {
        val roles = creditsFrom(
            credits(
                Triple("Cy", "Producer", "spotify:artist:c"),
                Triple("Ana", "Writer", "spotify:artist:a"),
                Triple("Ana", "Writer", "spotify:artist:a"),
            ),
        )
        assertEquals(listOf("Producer", "Writer"), roles.map { it.role })
        assertEquals(1, roles[1].artists.size)
    }

    @Test fun aPersonWithoutAUriIsStillListed() {
        val roles = creditsFrom(credits(Triple("Session player", "Guitar", "")))
        assertEquals("Guitar", roles.single().role)
        assertEquals("", roles.single().artists.single().uri)
    }

    @Test fun aMissingRoleFallsBackToItsGroupThenToOther() {
        val grouped = json(
            """{"data":{"trackUnion":{"creditsTrait":{"contributors":{"items":[
                {"name":"Ana","role":"","roleGroup":{"name":"Musicians"},"uri":"spotify:artist:a"}
            ]}}}}}""",
        )
        assertEquals("Musicians", creditsFrom(grouped).single().role)

        val bare = json(
            """{"data":{"trackUnion":{"creditsTrait":{"contributors":{"items":[
                {"name":"Bo","uri":"spotify:artist:b"}
            ]}}}}}""",
        )
        assertEquals(CreditsGrouping.OTHER, creditsFrom(bare).single().role)
    }

    @Test fun aBlankNameIsNotAContributor() {
        val roles = creditsFrom(credits(Triple("  ", "Writer", ""), Triple("Ana", "Writer", "")))
        assertEquals("Writer", roles.single().role)
        assertEquals(listOf("Ana"), roles.single().artists.map { it.name })
    }

    @Test fun anEmptyAnswerIsNoCreditsRatherThanAFailure() {
        assertEquals(emptyList<Any>(), creditsFrom(json("""{"data":{"trackUnion":{"creditsTrait":null}}}""")))
        assertEquals(emptyList<Any>(), creditsFrom(json("""{}""")))
    }

    // ── Colours: fetchExtractedColors ──

    @Test fun theHeaderCallGivesThreeHexesPerCoverInOrder() {
        val out = SpotifyColors.extracted(
            json(
                """{"data":{"extractedColors":[
                    {"__typename":"ExtractedColors","colorDark":{"hex":"#505068","isFallback":false},
                     "colorLight":{"hex":"#737396","isFallback":false},"colorRaw":{"hex":"#505068","isFallback":false}},
                    {"__typename":"ExtractedColors","colorDark":{"hex":"#AA00CC"},
                     "colorLight":{"hex":"#FFEE00"},"colorRaw":{"hex":"#AA00CC"}}]}}""",
            ),
        )
        assertEquals(listOf("#505068", "#aa00cc"), out.map { it.dark })
        assertEquals("#737396", out.first().light)
        assertEquals("#ffee00", out[1].light)
    }

    @Test fun aCoverWithNoColourIsAllNullAndAnEmptyAnswerIsNoEntries() {
        val none = SpotifyColors.extracted(json("""{"data":{"extractedColors":[{"colorDark":null,"colorRaw":{"hex":""}}]}}"""))
        assertEquals(ServerColors(), none.single())
        assertEquals(emptyList<Any>(), SpotifyColors.extracted(json("""{"data":{"extractedColors":[]}}""")))
    }

    @Test fun aColourThatIsNotAHexIsNone() {
        assertNull(SpotifyColors.hex("transparent"))
        assertNull(SpotifyColors.hex("#12345"))
        assertNull(SpotifyColors.hex(null))
        assertEquals("#0a0b0c", SpotifyColors.hex(" #0A0B0C "))
    }

    // ── Colours: getDynamicColorsByUris ──

    @Test fun theNowPlayingPaletteGivesItsBackgroundBaseAndBestFit() {
        val out = SpotifyColors.dynamic(
            json(
                """{"data":{"dynamicColors":[{"bestFit":"DARK",
                    "dark":{"highContrast":{"backgroundBase":{"red":18,"green":18,"blue":18,"alpha":255}},
                            "backgroundBase":{"red":40,"green":40,"blue":40}},
                    "light":{"highContrast":{"backgroundBase":{"red":245,"green":245,"blue":245}}}}]}}""",
            ),
        )
        assertEquals("DARK", out.single().bestFit)
        assertEquals("#121212", out.single().dark)
        assertEquals("#f5f5f5", out.single().light)
        assertEquals("#121212", out.single().raw)
    }

    @Test fun aPaletteWithoutHighContrastFallsBackToItsPlainBackgroundBase() {
        val out = SpotifyColors.dynamic(
            json("""{"data":{"dynamicColors":[{"dark":{"backgroundBase":{"red":255,"green":0,"blue":16}}}]}}"""),
        )
        assertEquals("#ff0010", out.single().dark)
        assertNull(out.single().light)
    }
}
