package com.dayflow.app.data.update

import com.dayflow.app.domain.update.ReleaseInfo
import com.dayflow.app.domain.update.UpdateConfig
import com.dayflow.app.domain.update.Versions
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class GhAsset(
    val name: String = "",
    val size: Long = 0,
    val state: String? = null,
    val digest: String? = null,
    @SerialName("browser_download_url") val url: String = "",
)

@Serializable
private data class GhRelease(
    @SerialName("tag_name") val tag: String = "",
    val name: String? = null,
    val body: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    @SerialName("published_at") val publishedAt: String? = null,
    @SerialName("html_url") val htmlUrl: String? = null,
    val assets: List<GhAsset> = emptyList(),
)

sealed interface ParsedRelease {
    data class Usable(val release: ReleaseInfo) : ParsedRelease
    /** Valid JSON, but this release cannot be offered (draft, prerelease, odd tag, no APK ...). */
    data class Unusable(val reason: String) : ParsedRelease
    data object Malformed : ParsedRelease
}

/** Pure JSON -> release logic, unit-tested without Android. */
object ReleaseParser {
    private val json = Json { ignoreUnknownKeys = true }
    private val hex64 = Regex("^[0-9a-fA-F]{64}$")

    fun parse(text: String): ParsedRelease {
        val r = try {
            json.decodeFromString(GhRelease.serializer(), text)
        } catch (e: IllegalArgumentException) {   // SerializationException is a subclass
            return ParsedRelease.Malformed
        }
        if (r.tag.isBlank()) return ParsedRelease.Malformed
        if (r.draft) return ParsedRelease.Unusable("The latest release is a draft.")
        if (r.prerelease) return ParsedRelease.Unusable("The latest release is a pre-release.")
        if (Versions.parse(r.tag) == null) return ParsedRelease.Unusable("Release tag \"${r.tag}\" is not a plain version number.")

        val apks = r.assets.filter {
            it.name.endsWith(".apk", ignoreCase = true) &&
                (it.state == null || it.state == "uploaded") &&
                it.url.startsWith(UpdateConfig.DOWNLOAD_PREFIX) && UpdateConfig.isAllowedUrl(it.url)
        }
        val apk = apks.firstOrNull { it.name == "app-release.apk" } ?: apks.firstOrNull()
            ?: return ParsedRelease.Unusable("Release ${r.tag} has no APK file attached.")
        if (apk.size <= 0L) return ParsedRelease.Unusable("Release ${r.tag} has an empty APK.")
        if (apk.size > UpdateConfig.MAX_APK_BYTES) return ParsedRelease.Unusable("Release ${r.tag} has an unexpectedly large APK.")

        val digest = apk.digest
        val sha = if (digest != null && digest.startsWith("sha256:")) {
            digest.removePrefix("sha256:").takeIf { hex64.matches(it) }?.lowercase()
        } else null
        return ParsedRelease.Usable(
            ReleaseInfo(
                tag = r.tag.trim(),
                title = r.name?.takeIf { it.isNotBlank() } ?: r.tag,
                notes = r.body.orEmpty(),
                publishedAt = r.publishedAt,
                pageUrl = r.htmlUrl,
                apkName = apk.name,
                apkUrl = apk.url,
                apkSize = apk.size,
                sha256 = sha,
            )
        )
    }
}
