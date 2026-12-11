package com.dayflow.app

import com.dayflow.app.data.update.ParsedRelease
import com.dayflow.app.data.update.ReleaseParser
import com.dayflow.app.domain.update.NoteKind
import com.dayflow.app.domain.update.ReleaseNotes
import com.dayflow.app.domain.update.UpdateConfig
import com.dayflow.app.domain.update.UpdatePolicy
import com.dayflow.app.domain.update.Versions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** In-app updater rules: version comparison, release parsing, URL allow-list, throttle, release notes. */
class UpdateLogicTest {

    @Test
    fun versionsCompareNumerically() {
        assertEquals(listOf(0, 8, 0), Versions.parse("v0.8.0"))
        assertEquals(listOf(1, 2), Versions.parse("1.2"))
        assertNull(Versions.parse("v0.8.0-beta"))
        assertNull(Versions.parse("0.8.0-debug"))
        assertNull(Versions.parse("latest"))
        assertNull(Versions.parse(""))
        assertNull(Versions.parse("v1..2"))

        assertTrue("0.10.0 is newer than 0.9.0 (not alphabetical)", Versions.isNewer("v0.10.0", "0.9.0"))
        assertTrue(Versions.isNewer("v0.8.0", "0.7.0"))
        assertTrue(Versions.isNewer("v1.0", "0.9.9"))
        assertFalse("identical is not an update", Versions.isNewer("v0.8.0", "0.8.0"))
        assertFalse("trailing zero is identical", Versions.isNewer("v0.8", "0.8.0"))
        assertFalse("older is not an update", Versions.isNewer("v0.6.0", "0.8.0"))
        assertFalse("unparseable remote is ignored", Versions.isNewer("nightly", "0.8.0"))
        assertFalse("unparseable installed never updates", Versions.isNewer("v9.0.0", "0.8.0-debug"))
    }

    @Test
    fun urlAllowList() {
        assertTrue(UpdateConfig.isAllowedUrl("https://github.com/RizarHahs/DayFlow/releases/download/v0.8.0/app-release.apk"))
        assertTrue(UpdateConfig.isAllowedUrl("https://release-assets.githubusercontent.com/github-production-release-asset/1/2?sig=x"))
        assertFalse("plain http", UpdateConfig.isAllowedUrl("http://github.com/RizarHahs/DayFlow/releases/download/v0.8.0/app-release.apk"))
        assertFalse("other host", UpdateConfig.isAllowedUrl("https://evil.example.com/app-release.apk"))
        assertFalse("look-alike host", UpdateConfig.isAllowedUrl("https://github.com.evil.example.com/a.apk"))
        assertFalse("user info trick", UpdateConfig.isAllowedUrl("https://github.com@evil.example.com/a.apk"))
        assertFalse("garbage", UpdateConfig.isAllowedUrl("not a url"))
        assertFalse("file scheme", UpdateConfig.isAllowedUrl("file:///sdcard/a.apk"))
    }

    @Test
    fun checkThrottle() {
        val h = 60L * 60 * 1000
        assertTrue("never checked", UpdatePolicy.isDue(now = 1_000_000L, lastCheckAt = 0L))
        assertFalse("1h ago", UpdatePolicy.isDue(now = 100 * h, lastCheckAt = 99 * h))
        assertFalse("11h ago", UpdatePolicy.isDue(now = 100 * h, lastCheckAt = 89 * h))
        assertTrue("12h ago", UpdatePolicy.isDue(now = 100 * h, lastCheckAt = 88 * h))
        assertTrue("clock moved backwards", UpdatePolicy.isDue(now = 50 * h, lastCheckAt = 100 * h))
    }

    private fun release(
        tag: String = "v0.8.0", draft: Boolean = false, pre: Boolean = false, assets: String = asset(),
    ) = """{"tag_name":"$tag","name":"DAYFLOW $tag","body":"Notes","draft":$draft,"prerelease":$pre,
        "published_at":"2026-12-01T10:00:00Z","html_url":"https://github.com/RizarHahs/DayFlow/releases/tag/$tag",
        "unknown_field":123,"assets":[$assets]}"""

    private fun asset(
        name: String = "app-release.apk", size: Long = 13010059,
        url: String = "https://github.com/RizarHahs/DayFlow/releases/download/v0.8.0/$name",
        extra: String = "",
    ) = """{"name":"$name","size":$size,"state":"uploaded","browser_download_url":"$url"$extra}"""

    @Test
    fun parsesNormalRelease() {
        val r = ReleaseParser.parse(release())
        assertTrue(r is ParsedRelease.Usable)
        r as ParsedRelease.Usable
        assertEquals("v0.8.0", r.release.tag)
        assertEquals("app-release.apk", r.release.apkName)
        assertEquals(13010059L, r.release.apkSize)
        assertNull("no digest given", r.release.sha256)
        assertEquals("Notes", r.release.notes)
    }

    @Test
    fun readsSha256WhenPresent() {
        val hex = "a".repeat(64)
        val r = ReleaseParser.parse(release(assets = asset(extra = ""","digest":"sha256:$hex"""")))
        assertEquals(hex, (r as ParsedRelease.Usable).release.sha256)
        val bad = ReleaseParser.parse(release(assets = asset(extra = ""","digest":"sha256:zz"""")))
        assertNull("malformed digest is ignored, not trusted", (bad as ParsedRelease.Usable).release.sha256)
    }

    @Test
    fun rejectsUnusableReleases() {
        assertTrue(ReleaseParser.parse(release(draft = true)) is ParsedRelease.Unusable)
        assertTrue(ReleaseParser.parse(release(pre = true)) is ParsedRelease.Unusable)
        assertTrue("odd tag", ReleaseParser.parse(release(tag = "v0.8.0-beta")) is ParsedRelease.Unusable)
        assertTrue("no assets", ReleaseParser.parse(release(assets = "")) is ParsedRelease.Unusable)
        assertTrue("not an apk", ReleaseParser.parse(release(assets = asset(name = "notes.txt"))) is ParsedRelease.Unusable)
        assertTrue("empty apk", ReleaseParser.parse(release(assets = asset(size = 0))) is ParsedRelease.Unusable)
        assertTrue("huge apk", ReleaseParser.parse(release(assets = asset(size = 900L * 1024 * 1024))) is ParsedRelease.Unusable)
        assertTrue(
            "apk hosted elsewhere",
            ReleaseParser.parse(release(assets = asset(url = "https://evil.example.com/app-release.apk"))) is ParsedRelease.Unusable,
        )
        assertTrue(
            "apk from another repository",
            ReleaseParser.parse(release(assets = asset(url = "https://github.com/someone/else/releases/download/v1/app-release.apk"))) is ParsedRelease.Unusable,
        )
    }

    @Test
    fun malformedJsonIsReportedNotThrown() {
        assertEquals(ParsedRelease.Malformed, ReleaseParser.parse(""))
        assertEquals(ParsedRelease.Malformed, ReleaseParser.parse("<html>rate limited</html>"))
        assertEquals(ParsedRelease.Malformed, ReleaseParser.parse("[1,2,3]"))
        assertEquals(ParsedRelease.Malformed, ReleaseParser.parse("""{"tag_name":123}"""))
        assertEquals(ParsedRelease.Malformed, ReleaseParser.parse("{}"))
    }

    @Test
    fun prefersAppReleaseApkAmongSeveral() {
        val a = asset(name = "other.apk") + "," + asset(name = "app-release.apk")
        val r = ReleaseParser.parse(release(assets = a)) as ParsedRelease.Usable
        assertEquals("app-release.apk", r.release.apkName)
        val b = ReleaseParser.parse(release(assets = asset(name = "DAYFLOW-0.8.0.apk"))) as ParsedRelease.Usable
        assertEquals("falls back to the only apk", "DAYFLOW-0.8.0.apk", b.release.apkName)
    }

    @Test
    fun releaseNotesAreReadable() {
        val body = """
            ## ✨ UI & Design
            - Extended **glass** styling to [Home](https://example.com) cards
            * Better `contrast`
            ---
            Thanks for testing.
            <b>Bold html</b> line
        """.trimIndent()
        val lines = ReleaseNotes.parse(body)
        assertEquals(NoteKind.HEADING, lines[0].kind)
        assertEquals("✨ UI & Design", lines[0].text)
        assertEquals("Extended glass styling to Home cards", lines[1].text)
        assertEquals(NoteKind.BULLET, lines[1].kind)
        assertEquals("Better contrast", lines[2].text)
        assertEquals(NoteKind.TEXT, lines[3].kind)
        assertEquals("Bold html line", lines[4].text)
        assertEquals("Thanks for testing.", ReleaseNotes.summary(body))
        assertEquals("", ReleaseNotes.summary(""))
        assertTrue(ReleaseNotes.summary("x".repeat(300), max = 50).length <= 50)
    }
}
