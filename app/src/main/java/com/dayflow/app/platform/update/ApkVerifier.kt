package com.dayflow.app.platform.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Checks the downloaded file BEFORE Android's installer is opened, so the user gets a clear message:
 * it must be a valid package, the same app (com.dayflow.app), strictly newer, and signed by the same key as
 * the installed app. Android enforces the signature rule again at install time; this is the friendly early check.
 */
@Singleton
class ApkVerifier @Inject constructor(@ApplicationContext private val ctx: Context) {
    sealed interface Verdict {
        data object Ok : Verdict
        /** [permanent] = this exact release can never be installed over the current app (do not offer it again). */
        data class Rejected(val reason: String, val permanent: Boolean) : Verdict
    }

    @Suppress("DEPRECATION")
    fun verify(file: File): Verdict {
        val pm = ctx.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val archive = pm.getPackageArchiveInfo(file.absolutePath, flags)
            ?: return Verdict.Rejected("The downloaded file is not a valid app package.", permanent = false)

        if (archive.packageName != ctx.packageName) {
            return Verdict.Rejected("The downloaded file belongs to a different app (${archive.packageName}).", permanent = true)
        }
        val installed = pm.getPackageInfo(ctx.packageName, flags)
        val newCode = PackageInfoCompat.getLongVersionCode(archive)
        val oldCode = PackageInfoCompat.getLongVersionCode(installed)
        if (newCode <= oldCode) {
            return Verdict.Rejected(
                "This release is not newer than the installed app (version code $newCode, installed $oldCode). It was skipped.",
                permanent = true,
            )
        }
        val a = certDigests(archive)
        val b = certDigests(installed)
        if (a != null && b != null && a != b) {
            return Verdict.Rejected("The update is signed with a different key than the installed app, so Android would refuse it.", permanent = true)
        }
        return Verdict.Ok
    }

    /** SHA-256 of each signing certificate, or null when the platform cannot read them (Android then decides). */
    @Suppress("DEPRECATION")
    private fun certDigests(info: PackageInfo): Set<String>? {
        val sigs = if (Build.VERSION.SDK_INT >= 28) {
            val si = info.signingInfo ?: return null
            si.apkContentsSigners
        } else {
            info.signatures
        }
        if (sigs.isNullOrEmpty()) return null
        return sigs.map { s ->
            MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
        }.toSet()
    }
}
