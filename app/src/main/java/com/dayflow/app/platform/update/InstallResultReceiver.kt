package com.dayflow.app.platform.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.core.content.IntentCompat
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/** Receives the PackageInstaller session result. Internal only (not exported). */
@AndroidEntryPoint
class InstallResultReceiver : BroadcastReceiver() {
    @Inject lateinit var bus: UpdateInstallBus

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ApkInstaller.ACTION_RESULT) return
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val detail = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                // Android's own confirmation screen. The user must approve; DAYFLOW cannot do this silently.
                val confirm = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                if (confirm == null) {
                    bus.emit(InstallEvent.Failed("Android did not provide an install screen."))
                } else {
                    confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    try {
                        context.startActivity(confirm)
                    } catch (e: Exception) {
                        bus.emit(InstallEvent.Failed("Could not open Android's install screen."))
                    }
                }
            }
            PackageInstaller.STATUS_SUCCESS -> Unit   // the app is replaced and restarted by Android
            PackageInstaller.STATUS_FAILURE_ABORTED -> bus.emit(InstallEvent.Aborted)
            else -> bus.emit(InstallEvent.Failed(friendly(status, detail)))
        }
    }

    private fun friendly(status: Int, detail: String?): String {
        val base = when (status) {
            PackageInstaller.STATUS_FAILURE_CONFLICT -> "Android says the update conflicts with the installed app (usually a different signing key)."
            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> "The update is not compatible with this phone."
            PackageInstaller.STATUS_FAILURE_INVALID -> "Android says the update file is invalid."
            PackageInstaller.STATUS_FAILURE_STORAGE -> "There is not enough storage space to install the update."
            PackageInstaller.STATUS_FAILURE_BLOCKED -> "The installation was blocked by the phone or its security settings."
            else -> "The installation failed."
        }
        return if (detail.isNullOrBlank()) base else "$base ($detail)"
    }
}
