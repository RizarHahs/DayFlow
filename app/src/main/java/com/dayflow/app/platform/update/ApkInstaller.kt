package com.dayflow.app.platform.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Hands the verified APK to Android's PackageInstaller. The file is streamed into an install session,
 * so no FileProvider and no shared file is needed. Android shows its own confirmation screen; the user must approve.
 */
@Singleton
class ApkInstaller @Inject constructor(@ApplicationContext private val ctx: Context) {
    sealed interface Start {
        data object Started : Start
        data class Error(val message: String) : Start
    }

    /** False until the user allows "Install unknown apps" for DAYFLOW in system settings. */
    fun canInstall(): Boolean = ctx.packageManager.canRequestPackageInstalls()

    fun settingsIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun install(file: File): Start {
        val installer = ctx.packageManager.packageInstaller
        return try {
            // A previous attempt that was never finished would otherwise keep a stale session around.
            installer.mySessions.forEach { runCatching { installer.abandonSession(it.sessionId) } }

            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(ctx.packageName)
                setSize(file.length())
                if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
            }
            val id = installer.createSession(params)
            installer.openSession(id).use { session ->
                file.inputStream().use { input ->
                    session.openWrite("dayflow-update.apk", 0, file.length()).use { out ->
                        input.copyTo(out)
                        session.fsync(out)
                    }
                }
                val intent = Intent(ctx, InstallResultReceiver::class.java).setAction(ACTION_RESULT).setPackage(ctx.packageName)
                // Must be mutable: the system adds the session status and the confirmation intent as extras.
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                val pending = PendingIntent.getBroadcast(ctx, REQUEST_CODE, intent, flags)
                session.commit(pending.intentSender)
            }
            Start.Started
        } catch (e: IOException) {
            Start.Error("Could not hand the update to Android (${e.message ?: "I/O error"}).")
        } catch (e: SecurityException) {
            Start.Error("Android did not allow DAYFLOW to install updates. Check \"Install unknown apps\" for DAYFLOW.")
        } catch (e: IllegalStateException) {
            Start.Error("Android could not start the installation.")
        } catch (e: IllegalArgumentException) {
            Start.Error("Android could not start the installation.")
        }
    }

    companion object {
        const val ACTION_RESULT = "com.dayflow.app.UPDATE_INSTALL_RESULT"
        private const val REQUEST_CODE = 7001
    }
}
