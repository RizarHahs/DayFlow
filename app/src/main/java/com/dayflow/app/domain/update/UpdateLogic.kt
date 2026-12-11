package com.dayflow.app.domain.update

import java.net.URI

/** A GitHub release that can be offered as an update: it has a plain version tag and one usable APK. */
data class ReleaseInfo(
    val tag: String,
    val title: String,
    val notes: String,
    val publishedAt: String?,
    val pageUrl: String?,
    val apkName: String,
    val apkUrl: String,
    val apkSize: Long,
    /** Lower-case hex SHA-256 of the APK when GitHub provides it, otherwise null. */
    val sha256: String?,
)

data class InstalledVersion(val name: String, val code: Long)

/** Everything the updater is allowed to talk to, and its timing rules. */
object UpdateConfig {
    const val OWNER = "RizarHahs"
    const val REPO = "DayFlow"
    const val LATEST_API = "https://api.github.com/repos/$OWNER/$REPO/releases/latest"
    const val DOWNLOAD_PREFIX = "https://github.com/$OWNER/$REPO/releases/download/"

    const val CHECK_INTERVAL_MS = 12L * 60 * 60 * 1000
    /** After a failed automatic check (offline, rate limit) try again after this long, not after 12 hours. */
    const val RETRY_AFTER_FAILURE_MS = 30L * 60 * 1000
    const val POSTPONE_MS = 24L * 60 * 60 * 1000
    const val MAX_APK_BYTES = 200L * 1024 * 1024

    /** GitHub serves release files through a redirect to release-assets.githubusercontent.com. */
    val HOSTS = setOf(
        "github.com",
        "api.github.com",
        "release-assets.githubusercontent.com",
        "objects.githubusercontent.com",
    )

    fun isAllowedUrl(url: String): Boolean {
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        if (uri.scheme != "https" || uri.userInfo != null) return false
        val host = uri.host?.lowercase() ?: return false
        return host in HOSTS
    }
}

/** Numeric dotted versions. Never compared as text ("0.10.0" is newer than "0.9.0"). */
object Versions {
    private val plain = Regex("^[vV]?(\\d+(?:\\.\\d+){0,3})$")

    /** "v0.8.0" -> [0, 8, 0]. Anything with a suffix ("-beta", "-debug") or letters is not a plain version -> null. */
    fun parse(raw: String): List<Int>? {
        val match = plain.matchEntire(raw.trim()) ?: return null
        return match.groupValues[1].split('.').map { it.toIntOrNull() ?: return null }
    }

    fun compare(a: List<Int>, b: List<Int>): Int {
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }

    /** True only when both sides are plain versions and the remote one is strictly higher. */
    fun isNewer(remoteTag: String, installedName: String): Boolean {
        val remote = parse(remoteTag) ?: return false
        val installed = parse(installedName) ?: return false
        return compare(remote, installed) > 0
    }
}

object UpdatePolicy {
    /** A check is due when none happened yet, the clock moved backwards, or the interval has passed. */
    fun isDue(now: Long, lastCheckAt: Long): Boolean =
        lastCheckAt <= 0L || now < lastCheckAt || now - lastCheckAt >= UpdateConfig.CHECK_INTERVAL_MS
}

enum class NoteKind { HEADING, BULLET, TEXT }

data class NoteLine(val kind: NoteKind, val text: String)

/** Turns a GitHub release description (Markdown) into plain, readable lines. No Markdown library needed. */
object ReleaseNotes {
    private val link = Regex("\\[([^\\]]*)]\\([^)]*\\)")
    private val html = Regex("<[^>]+>")
    private val spaces = Regex("\\s+")

    private fun clean(s: String): String =
        s.replace(link, "\$1").replace(html, "").replace("**", "").replace("__", "").replace("`", "")
            .replace(spaces, " ").trim()

    fun parse(body: String): List<NoteLine> {
        val out = mutableListOf<NoteLine>()
        for (raw in body.lineSequence()) {
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("```") || line.all { it == '-' || it == '*' || it == '_' }) continue
            when {
                line.startsWith("#") -> clean(line.trimStart('#')).takeIf { it.isNotEmpty() }
                    ?.let { out += NoteLine(NoteKind.HEADING, it) }
                line.startsWith("- ") || line.startsWith("* ") || line.startsWith("\u2022 ") ->
                    clean(line.drop(2)).takeIf { it.isNotEmpty() }?.let { out += NoteLine(NoteKind.BULLET, it) }
                else -> clean(line).takeIf { it.isNotEmpty() }?.let { out += NoteLine(NoteKind.TEXT, it) }
            }
        }
        return out
    }

    /** One short line for the update card: the first sentence-like line, else the first bullet. */
    fun summary(body: String, max: Int = 120): String {
        val lines = parse(body)
        val pick = lines.firstOrNull { it.kind == NoteKind.TEXT } ?: lines.firstOrNull { it.kind == NoteKind.BULLET }
            ?: lines.firstOrNull()
        val text = pick?.text ?: return ""
        return if (text.length <= max) text else text.take(max - 1).trimEnd() + "\u2026"
    }
}
