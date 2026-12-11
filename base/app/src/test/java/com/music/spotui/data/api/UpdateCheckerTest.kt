package com.music.spotui.data.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {
    private val arm64 = listOf("arm64-v8a", "armeabi-v7a", "armeabi")
    @Test fun comparesNumericallyNotAsText() {
        assertTrue(UpdateChecker.isNewer("1.10.0", "1.9.2"))
        assertTrue(UpdateChecker.isNewer("0.9.1", "0.9.0"))
        assertTrue(UpdateChecker.isNewer("1.0", "0.9.9"))
    }
    @Test fun sameOrOlderIsNotAnUpdate() {
        assertFalse(UpdateChecker.isNewer("0.9.0", "0.9.0"))
        assertFalse(UpdateChecker.isNewer("0.9", "0.9.0"))
        assertFalse(UpdateChecker.isNewer("0.8.9", "0.9.0"))
        assertFalse(UpdateChecker.isNewer("0.9.0-beta", "0.9.0"))
        assertTrue(UpdateChecker.isNewer("2.0.0", "2.0.0-beta.3"))
        assertTrue(UpdateChecker.isNewer("2.0.0-beta.2", "2.0.0-beta.1"))
        assertFalse(UpdateChecker.isNewer("2.0.0-beta.1", "2.0.0-beta.1"))
        assertTrue(UpdateChecker.isNewer("2.0.1-beta.1", "2.0.0"))
    }
    @Test fun ordersBetasAndReleases() {
        assertTrue(UpdateChecker.isNewer("2.0.2-beta.7", "2.0.2-beta.6"))
        assertFalse(UpdateChecker.isNewer("2.0.2-beta.6", "2.0.2-beta.7"))
        assertTrue(UpdateChecker.isNewer("2.0.2-beta.10", "2.0.2-beta.9"))
        assertTrue(UpdateChecker.isNewer("2.0.2", "2.0.2-beta.7"))
        assertFalse(UpdateChecker.isNewer("2.0.2-beta.7", "2.0.2"))
        assertTrue(UpdateChecker.isNewer("2.0.3-beta.1", "2.0.2"))
        assertTrue(UpdateChecker.isNewer("2.1.0-beta.1", "2.0.9"))
        assertTrue(UpdateChecker.isNewer("2.0.2-beta.1", "2.0.1-beta.9"))
    }
    @Test fun notesKeepTheChangelogSectionAsPlainLines() {
        val body = "- **Local Files**: a folder\n  - nested [link](https://x.y)\n\n**Full Changelog**: https://github.com/a/b/compare/v1...v2"
        assertEquals("• Local Files: a folder\n  • nested link", UpdateChecker.cleanNotes(body))
    }
    @Test fun aTagAndAVersionNameOfTheSameReleaseAreNotAnUpdate() {
        // This build is "2.5.0-myspoti.1"; its release tag is "v2.5.0": same release, no update.
        assertFalse(UpdateChecker.isNewer("2.5.0", "2.5.0-myspoti.1"))
        assertFalse(UpdateChecker.isNewer("2.5.0-myspoti.1", "2.5.0"))
        assertFalse(UpdateChecker.isNewer("2.5.0-myspoti.1", "2.5.0-myspoti.1"))
        assertTrue(UpdateChecker.isNewer("2.5.1", "2.5.0-myspoti.1"))
        assertTrue(UpdateChecker.isNewer("2.5.0-myspoti.1", "2.4.9"))
        // A release still outranks its own beta (the rule the recaps' tests pin down). In practice
        // the two never meet: they are separate apps, and each fetches only its own channel.
        assertTrue(UpdateChecker.isNewer("2.5.0", "2.5.0-beta.2"))
        assertTrue(UpdateChecker.isNewer("2.5.0-beta.2", "2.5.0-beta.1"))
    }
    @Test fun findsThisReleasesArmv8Armv7AndUniversalApks() {
        val r = org.json.JSONObject("""{"tag_name":"v2.5.0","assets":[
            {"name":"Myspoti-2.5.0-universal.apk","browser_download_url":"https://x/universal.apk"},
            {"name":"Myspoti-2.5.0-ARMv7.apk","browser_download_url":"https://x/v7.apk"},
            {"name":"Myspoti-2.5.0-ARMv8.apk","browser_download_url":"https://x/v8.apk"},
            {"name":"Myspoti-2.5.0-TV.apk","browser_download_url":"https://x/tv.apk"},
            {"name":"myspoti-2.5.0-ARMv8.apk.sha256","browser_download_url":"https://x/sums"}]}""")
        assertEquals("https://x/v8.apk", UpdateChecker.apkAsset(r, beta = false, abis = arm64))
        assertEquals("https://x/v7.apk", UpdateChecker.apkAsset(r, beta = false, abis = listOf("armeabi-v7a", "armeabi")))
        // No split for the phone: the universal APK, never the TV one.
        assertEquals("https://x/universal.apk", UpdateChecker.apkAsset(r, beta = false, abis = listOf("x86_64")))
        assertEquals("https://x/universal.apk", UpdateChecker.apkAsset(r, beta = false, abis = emptyList()))
        // A stable APK never updates the beta app (a different package).
        assertEquals("", UpdateChecker.apkAsset(r, beta = true, abis = arm64))
        // The release's APKs named after the build's versionName, not the tag: still found.
        val byVersionName = org.json.JSONObject("""{"tag_name":"v2.5.0","assets":[
            {"name":"Myspoti-2.5.0-myspoti.1-ARMv8.apk","browser_download_url":"https://x/bv8.apk"},
            {"name":"Myspoti-2.5.0-myspoti.1-universal.apk","browser_download_url":"https://x/bu.apk"}]}""")
        assertEquals("https://x/bv8.apk", UpdateChecker.apkAsset(byVersionName, beta = false, abis = arm64))
        assertEquals("https://x/bu.apk", UpdateChecker.apkAsset(byVersionName, beta = false, abis = listOf("x86_64")))
    }
    @Test fun fallsBackToTheUniversalApkAlone() {
        val u = org.json.JSONObject("""{"tag_name":"v2.5.0","assets":[
            {"name":"Myspoti-2.5.0-universal.apk","browser_download_url":"https://x/universal.apk"}]}""")
        assertEquals("https://x/universal.apk", UpdateChecker.apkAsset(u, beta = false, abis = arm64))
        assertEquals("https://x/universal.apk", UpdateChecker.apkAsset(u, beta = false, abis = listOf("armeabi-v7a")))
        // The TV build is the universal one too, but it is packaged for TVs: no link for a phone.
        val tv = org.json.JSONObject("""{"tag_name":"v2.5.0","assets":[
            {"name":"Myspoti-2.5.0-TV.apk","browser_download_url":"https://x/tv.apk"}]}""")
        assertEquals("", UpdateChecker.apkAsset(tv, beta = false, abis = arm64))
    }
    @Test fun aReleaseWithNoApkGivesNoLink() {
        assertEquals("", UpdateChecker.apkAsset(org.json.JSONObject("""{"tag_name":"v2.5.0","assets":[]}"""), beta = false, abis = arm64))
        val notes = org.json.JSONObject("""{"tag_name":"v2.5.0","assets":[
            {"name":"CHANGELOG.md","browser_download_url":"https://x/c.md"},
            {"name":"checksums.txt","browser_download_url":"https://x/c.txt"}]}""")
        assertEquals("", UpdateChecker.apkAsset(notes, beta = false, abis = arm64))
        assertEquals("", UpdateChecker.apkAsset(notes, beta = true, abis = arm64))
    }
    @Test fun theOlderNamingStillUpdates() {
        // 2.3.x and before: an ABI suffix spelled out, and one APK with no ABI at all.
        val split = org.json.JSONObject("""{"tag_name":"v2.3.4","assets":[
            {"name":"myspoti-stable-2.3.4-arm64-v8a.apk","browser_download_url":"https://x/old-v8.apk"},
            {"name":"myspoti-stable-2.3.4-armeabi-v7a.apk","browser_download_url":"https://x/old-v7.apk"}]}""")
        assertEquals("https://x/old-v8.apk", UpdateChecker.apkAsset(split, beta = false, abis = arm64))
        assertEquals("https://x/old-v7.apk", UpdateChecker.apkAsset(split, beta = false, abis = listOf("armeabi-v7a")))
        assertEquals("", UpdateChecker.apkAsset(split, beta = true, abis = arm64))
        val one = org.json.JSONObject("""{"tag_name":"v2.2.1","assets":[
            {"name":"myspoti-2.2.1.apk","browser_download_url":"https://x/one.apk"}]}""")
        assertEquals("https://x/one.apk", UpdateChecker.apkAsset(one, beta = false, abis = arm64))
        assertEquals("https://x/one.apk", UpdateChecker.apkAsset(one, beta = true, abis = arm64))
    }
    @Test fun findsTheReleaseApkOfThisChannelOnly() {
        // An older release: one APK named after the version, whichever channel the release is.
        val legacy = org.json.JSONObject("""{"tag_name":"v2.0.0-beta.4","assets":[
            {"name":"checksums.txt","browser_download_url":"https://x/c.txt"},
            {"name":"myspoti-2.0.0-beta.4.apk","browser_download_url":"https://x/myspoti.apk"}]}""")
        assertEquals("https://x/myspoti.apk", UpdateChecker.apkAsset(legacy, beta = true, abis = arm64))
        assertEquals("https://x/myspoti.apk", UpdateChecker.apkAsset(legacy, beta = false, abis = arm64))
        val both = org.json.JSONObject("""{"tag_name":"v2.2.1","assets":[
            {"name":"myspoti-stable-2.2.1.apk","browser_download_url":"https://x/stable.apk"},
            {"name":"myspoti-beta-2.2.1.apk","browser_download_url":"https://x/beta.apk"}]}""")
        assertEquals("https://x/beta.apk", UpdateChecker.apkAsset(both, beta = true, abis = arm64))
        assertEquals("https://x/stable.apk", UpdateChecker.apkAsset(both, beta = false, abis = arm64))
        // Only the other channel's APK, or an unrelated .apk: no link, never the wrong build.
        val other = org.json.JSONObject("""{"tag_name":"v2.2.1","assets":[
            {"name":"myspoti-stable-2.2.1.apk","browser_download_url":"https://x/stable.apk"},
            {"name":"something-else.apk","browser_download_url":"https://x/else.apk"}]}""")
        assertEquals("", UpdateChecker.apkAsset(other, beta = true, abis = arm64))
        assertEquals("", UpdateChecker.apkAsset(org.json.JSONObject("{}"), beta = true, abis = arm64))
    }
    @Test fun readsTheCurrentAndAFutureSpotlessNaming() {
        val current = org.json.JSONObject("""{"tag_name":"v13.5.0","assets":[
            {"name":"V5-Sonnet-13.5.0-ARMv8.apk","browser_download_url":"https://x/v8.apk"},
            {"name":"V5-Sonnet-13.5.0-universal.apk","browser_download_url":"https://x/u.apk"},
            {"name":"SHA256SUMS.txt","browser_download_url":"https://x/sums"}]}""")
        assertEquals("https://x/v8.apk", UpdateChecker.apkAsset(current, beta = false, abis = arm64))
        assertEquals("https://x/u.apk", UpdateChecker.apkAsset(current, beta = false, abis = listOf("armeabi-v7a")))
        assertEquals("", UpdateChecker.apkAsset(current, beta = true, abis = arm64))
        val renamed = org.json.JSONObject("""{"tag_name":"v14.0.0","assets":[
            {"name":"Spotless-14.0.0-ARMv8.apk","browser_download_url":"https://x/s8.apk"},
            {"name":"Spotless-Beta-14.0.0-ARMv8.apk","browser_download_url":"https://x/b8.apk"}]}""")
        assertEquals("https://x/s8.apk", UpdateChecker.apkAsset(renamed, beta = false, abis = arm64))
        assertEquals("https://x/b8.apk", UpdateChecker.apkAsset(renamed, beta = true, abis = arm64))
        // The same APKs named after another spelling of the version still match, in the right channel only.
        val spelled = org.json.JSONObject("""{"tag_name":"v13.6.0-beta.1","assets":[
            {"name":"Sonnet-Beta-13.6.0-beta.1-r2-ARMv8.apk","browser_download_url":"https://x/sb8.apk"},
            {"name":"V5-Sonnet-13.6.0-r2-ARMv8.apk","browser_download_url":"https://x/st8.apk"},
            {"name":"Sonnet-dev-13.6.0-ARMv8.apk","browser_download_url":"https://x/dev.apk"}]}""")
        assertEquals("https://x/sb8.apk", UpdateChecker.apkAsset(spelled, beta = true, abis = arm64))
        assertEquals("https://x/st8.apk", UpdateChecker.apkAsset(spelled, beta = false, abis = arm64))
    }
    @Test fun readsTheApkDigestGitHubReports() {
        val sum = "a".repeat(64)
        val r = org.json.JSONObject("""{"tag_name":"v13.5.0","assets":[
            {"name":"V5-Sonnet-13.5.0-ARMv8.apk","browser_download_url":"https://x/v8.apk","digest":"sha256:${sum.uppercase()}"},
            {"name":"V5-Sonnet-13.5.0-ARMv7.apk","browser_download_url":"https://x/v7.apk"}]}""")
        assertEquals(sum, UpdateChecker.assetSha256(r, "https://x/v8.apk"))
        // An asset without a digest (an older release), another algorithm, or no APK: nothing to check against.
        assertEquals("", UpdateChecker.assetSha256(r, "https://x/v7.apk"))
        assertEquals("", UpdateChecker.assetSha256(r, ""))
        val md5 = org.json.JSONObject("""{"assets":[{"browser_download_url":"https://x/a.apk","digest":"md5:abc"}]}""")
        assertEquals("", UpdateChecker.assetSha256(md5, "https://x/a.apk"))
    }
    @Test fun findsTheApkOfThisPhonesAbi() {
        val split = org.json.JSONObject("""{"tag_name":"v2.3.0-beta.1","assets":[
            {"name":"myspoti-beta-2.3.0-beta.1-armeabi-v7a.apk","browser_download_url":"https://x/beta-v7a.apk"},
            {"name":"myspoti-beta-2.3.0-beta.1-arm64-v8a.apk","browser_download_url":"https://x/beta-arm64.apk"},
            {"name":"myspoti-stable-2.3.0-beta.1-arm64-v8a.apk","browser_download_url":"https://x/stable-arm64.apk"}]}""")
        // A 64-bit phone that also runs armeabi-v7a takes arm64-v8a, whatever the assets' order.
        assertEquals("https://x/beta-arm64.apk", UpdateChecker.apkAsset(split, beta = true, abis = arm64))
        assertEquals("https://x/beta-v7a.apk", UpdateChecker.apkAsset(split, beta = true, abis = listOf("armeabi-v7a", "armeabi")))
        assertEquals("https://x/stable-arm64.apk", UpdateChecker.apkAsset(split, beta = false, abis = arm64))
        // The other channel's APK for this ABI only: no link.
        assertEquals("", UpdateChecker.apkAsset(split, beta = false, abis = listOf("armeabi-v7a")))
        // An ABI the releases do not carry (x86 emulator, Chromebook): no link, the release page opens.
        assertEquals("", UpdateChecker.apkAsset(split, beta = true, abis = listOf("x86_64", "x86")))
        assertEquals("", UpdateChecker.apkAsset(split, beta = true, abis = emptyList()))
        // A release from before the ABI split: the channel's APK without a suffix, as before.
        val single = org.json.JSONObject("""{"tag_name":"v2.2.1","assets":[
            {"name":"myspoti-stable-2.2.1.apk","browser_download_url":"https://x/stable.apk"}]}""")
        assertEquals("https://x/stable.apk", UpdateChecker.apkAsset(single, beta = false, abis = listOf("armeabi-v7a")))
    }
    @Test fun findsTheClearlyNamedApks() {
        val r = org.json.JSONObject("""{"tag_name":"v2.4.0","assets":[
            {"name":"Myspoti-2.4.0-TV.apk","browser_download_url":"https://x/tv.apk"},
            {"name":"Myspoti-2.4.0-universal.apk","browser_download_url":"https://x/universal.apk"},
            {"name":"Myspoti-2.4.0-ARMv7.apk","browser_download_url":"https://x/v7.apk"},
            {"name":"Myspoti-2.4.0-ARMv8.apk","browser_download_url":"https://x/v8.apk"},
            {"name":"myspoti-stable-2.4.0-arm64-v8a.apk","browser_download_url":"https://x/legacy-v8.apk"}]}""")
        assertEquals("https://x/v8.apk", UpdateChecker.apkAsset(r, beta = false, abis = listOf("arm64-v8a", "armeabi-v7a", "armeabi")))
        assertEquals("https://x/v7.apk", UpdateChecker.apkAsset(r, beta = false, abis = listOf("armeabi-v7a", "armeabi")))
        // A stable release has no beta APK.
        assertEquals("", UpdateChecker.apkAsset(r, beta = true, abis = listOf("arm64-v8a")))
        val b = org.json.JSONObject("""{"tag_name":"v2.4.0-beta.2","assets":[
            {"name":"Myspoti-Beta-2.4.0-beta.2-ARMv8.apk","browser_download_url":"https://x/b8.apk"}]}""")
        assertEquals("https://x/b8.apk", UpdateChecker.apkAsset(b, beta = true, abis = listOf("arm64-v8a")))
        assertEquals("", UpdateChecker.apkAsset(b, beta = false, abis = listOf("arm64-v8a")))
    }
}
