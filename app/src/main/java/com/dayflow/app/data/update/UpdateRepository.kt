package com.dayflow.app.data.update

import android.content.Context
import androidx.core.content.pm.PackageInfoCompat
import com.dayflow.app.data.prefs.AppPrefs
import com.dayflow.app.domain.update.InstalledVersion
import com.dayflow.app.domain.update.ReleaseInfo
import com.dayflow.app.domain.update.UpdateConfig
import com.dayflow.app.domain.update.UpdatePolicy
import com.dayflow.app.domain.update.Versions
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Decides whether to ask GitHub (throttled), caches the answer, and says whether it is a real update. */
@Singleton
class UpdateRepository @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val prefs: AppPrefs,
    private val client: GitHubReleaseClient,
) {
    sealed interface Outcome {
        data class Available(val release: ReleaseInfo) : Outcome
        data object UpToDate : Outcome
        data class Failed(val reason: String) : Outcome
        /** Automatic checks are switched off. */
        data object Skipped : Outcome
    }

    fun installed(): InstalledVersion {
        val info = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        return InstalledVersion(info.versionName ?: "0", PackageInfoCompat.getLongVersionCode(info))
    }

    /** [manual] = the user pressed "Check for updates": ignores the throttle and the automatic-check switch. */
    suspend fun check(manual: Boolean): Outcome {
        val now = System.currentTimeMillis()
        val p = prefs.updatePrefsNow()
        if (!manual && !p.auto) return Outcome.Skipped
        if (!manual && !UpdatePolicy.isDue(now, p.lastCheckAt)) return evaluate(p.cachedJson, p.rejectedTags)

        return when (val r = client.latest(if (p.cachedJson != null) p.etag else null)) {
            is GitHubReleaseClient.Result.Fresh -> {
                prefs.saveUpdateCheck(now, r.etag, r.json)
                evaluate(r.json, p.rejectedTags)
            }
            GitHubReleaseClient.Result.NotModified -> {
                prefs.touchUpdateCheck(now)
                evaluate(p.cachedJson, p.rejectedTags)
            }
            is GitHubReleaseClient.Result.Failed -> {
                // Automatic checks retry soon instead of waiting the full interval (e.g. phone was offline).
                if (!manual) prefs.touchUpdateCheck(now - UpdateConfig.CHECK_INTERVAL_MS + UpdateConfig.RETRY_AFTER_FAILURE_MS)
                Outcome.Failed(r.reason)
            }
        }
    }

    private fun evaluate(json: String?, rejected: Set<String>): Outcome {
        if (json == null) return Outcome.UpToDate
        return when (val parsed = ReleaseParser.parse(json)) {
            ParsedRelease.Malformed -> Outcome.Failed("GitHub sent a release description DAYFLOW could not read.")
            is ParsedRelease.Unusable -> Outcome.Failed(parsed.reason)
            is ParsedRelease.Usable ->
                if (parsed.release.tag !in rejected && Versions.isNewer(parsed.release.tag, installed().name)) {
                    Outcome.Available(parsed.release)
                } else {
                    Outcome.UpToDate
                }
        }
    }
}
