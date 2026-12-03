package app.myspoti.extensions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which listing vouches for an extension, and how much. */
class TrustTest {
    private val official = Catalog(name = "Myspoti extensions", extensions = entries())

    private fun entries() = listOf(
        Catalog.Entry("io.github.ana.lyrics", "Lyrics", "1.0.0", 1, author = "Ana", url = "https://x/1.zip", sha256 = "aa"),
        Catalog.Entry("io.github.bo.radio", "Radio", "1.0.0", 1, author = "Bo", url = "https://x/2.zip", sha256 = "bb"),
    )

    private fun ownerIndex(vararg verified: String) = official.copy(verified = verified.toList())

    @Test fun anEntryTheOwnerListedAsVerifiedIsVerified() {
        assertEquals(Trust.VERIFIED, TrustTiers.of(Catalog.OFFICIAL, "io.github.ana.lyrics", ownerIndex("io.github.ana.lyrics")))
    }

    @Test fun anOfficialEntryWithoutItsOwnLineIsCommunity() {
        assertEquals(Trust.COMMUNITY, TrustTiers.of(Catalog.OFFICIAL, "io.github.bo.radio", ownerIndex("io.github.ana.lyrics")))
    }

    @Test fun anOfficialIndexWithoutAnyVerifiedListIsAllCommunity() {
        assertEquals(Trust.COMMUNITY, TrustTiers.of(Catalog.OFFICIAL, "io.github.ana.lyrics", official))
        assertEquals(Trust.COMMUNITY, TrustTiers.of(Catalog.OFFICIAL, "io.github.ana.lyrics", null))
    }

    @Test fun aRepositoryTheUserAddedCannotVouchForAnything() {
        // Even a catalog that claims the id as verified: it is not the owner's list.
        val stranger = Catalog(name = "Someone's list", extensions = entries(), verified = listOf("io.github.ana.lyrics"))
        assertEquals(Trust.UNREVIEWED, TrustTiers.of("https://example.org/index.json", "io.github.ana.lyrics", stranger))
    }

    @Test fun theGithubSearchIsCommunityWhicheverIndexItIsComparedWith() {
        assertEquals(Trust.COMMUNITY, TrustTiers.of(Discovery.SOURCE, "io.github.bo.radio", null))
        assertEquals(Trust.COMMUNITY, TrustTiers.of(Discovery.SOURCE, "io.github.bo.radio", ownerIndex("io.github.bo.radio")))
    }

    @Test fun aVerifiedListSurvivesAnIndexOfTheOldShape() {
        // format 1 without the field still parses; the tier is then community, never an error.
        val parsed = Catalog.parse("""{ "format": 1, "name": "v", "extensions": [] }""")
        assertTrue(parsed.verified.isEmpty())
        assertEquals(Trust.COMMUNITY, TrustTiers.of(Catalog.OFFICIAL, "any", parsed))
    }

    @Test fun theVerifiedListRoundTripsThroughTheIndex() {
        val text = Catalog.encode(ownerIndex("io.github.ana.lyrics"))
        assertTrue(text.contains("\"verified\""))
        assertEquals(listOf("io.github.ana.lyrics"), Catalog.parse(text).verified)
    }
}
