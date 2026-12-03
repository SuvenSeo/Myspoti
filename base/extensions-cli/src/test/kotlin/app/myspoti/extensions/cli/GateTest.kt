package app.myspoti.extensions.cli

import app.myspoti.extensions.ActionRequest
import app.myspoti.extensions.Catalog
import app.myspoti.extensions.Manifest
import org.junit.Assert.assertTrue
import org.junit.Test

/** The `gate` report a repository's CI reads before it lists a package. */
class GateTest {
    private val sha = "a".repeat(64)

    private fun manifest(vararg actions: ActionRequest) = Manifest(
        "io.github.ana.lyrics", "Ana's lyrics", "1.0.0", 1, author = "Ana",
        description = "Synced lyrics.", actions = actions.toList(),
    )

    private val network = ActionRequest("network", "Asks the lyrics server", listOf("api.example.com"))

    @Test fun aCleanPackagePassesAndNamesItsHash() {
        val lines = gateReport(manifest(network), sha, null)
        assertTrue(lines.any { it.startsWith("✓ manifest") })
        assertTrue(lines.any { it.contains(sha) })
        assertTrue(lines.any { it.contains("api.example.com") })
        assertTrue(lines.none { it.startsWith("✗") })
    }

    @Test fun aBrokenManifestFails() {
        val bad = Manifest("Not An Id", "", "", 0, author = "", actions = listOf(network))
        val lines = gateReport(bad, sha, null)
        assertTrue(lines.count { it.startsWith("✗ manifest") } >= 2)
    }

    @Test fun aPackageThatAsksNothingFails() {
        assertTrue(gateReport(manifest(), sha, null).any { it.startsWith("✗ permissions") })
    }

    @Test fun anIndexWhoseEntryCarriesAnotherHashFails() {
        val index = Catalog(
            name = "List",
            extensions = listOf(
                Catalog.Entry("io.github.ana.lyrics", "Ana's lyrics", "1.0.0", 1, author = "Ana", url = "x.zip", sha256 = "b".repeat(64)),
            ),
        )
        assertTrue(gateReport(manifest(network), sha, index).any { it.startsWith("✗ index") })
    }

    @Test fun anIndexWithNoHashFailsAndAMatchingOnePassesAsCommunity() {
        val noHash = Catalog(name = "List", extensions = listOf(
            Catalog.Entry("io.github.ana.lyrics", "Ana's lyrics", "1.0.0", 1, author = "Ana", url = "x.zip", sha256 = ""),
        ))
        assertTrue(gateReport(manifest(network), sha, noHash).any { it.contains("no sha256") })

        val matching = Catalog(name = "List", extensions = listOf(
            Catalog.Entry("io.github.ana.lyrics", "Ana's lyrics", "1.0.0", 1, author = "Ana", url = "x.zip", sha256 = sha),
        ))
        val lines = gateReport(manifest(network), sha, matching)
        assertTrue(lines.none { it.startsWith("✗") })
        assertTrue(lines.any { it.contains("trust tier when listed: community") })
    }

    @Test fun anIndexThatNamesTheIdAsVerifiedSaysSo() {
        val index = Catalog(
            name = "Owner's list",
            extensions = listOf(
                Catalog.Entry("io.github.ana.lyrics", "Ana's lyrics", "1.0.0", 1, author = "Ana", url = "x.zip", sha256 = sha),
            ),
            verified = listOf("io.github.ana.lyrics"),
        )
        assertTrue(gateReport(manifest(network), sha, index).any { it.contains("verified") })
    }
}
