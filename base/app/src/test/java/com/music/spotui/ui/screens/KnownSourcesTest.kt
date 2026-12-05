package com.music.spotui.ui.screens

import app.myspoti.extensions.GitHubRepo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URI

/**
 * The sources Settings > Playback offers: each an address the install path reads — a repository at
 * its own page, or the package itself — under the id it installs as.
 */
class KnownSourcesTest {
    @Test fun everyKnownSourceHasAnAddressAndAManifestId() {
        assertTrue(KnownSources.isNotEmpty())
        KnownSources.forEach { s ->
            assertTrue("${s.id}: an id a manifest accepts", Regex("^[a-z][a-z0-9_]*(\\.[a-z0-9_]+)+$").matches(s.id))
            assertTrue("${s.id}: an https address", s.url.startsWith("https://"))
            val url = URI(s.url)
            assertTrue("${s.id}: a host", !url.host.isNullOrBlank())
            if (s.url.substringBefore('?').endsWith(".zip")) {
                assertTrue("${s.id}: the package itself", url.path.endsWith(".zip"))
            } else {
                val repo = GitHubRepo.parse(s.url)
                assertNotNull("${s.id}: an address a repository is read from", repo)
                assertEquals("${s.id}: the repository's own page, not a file in it", s.url.trimEnd('/'), repo!!.page)
            }
        }
    }
}
