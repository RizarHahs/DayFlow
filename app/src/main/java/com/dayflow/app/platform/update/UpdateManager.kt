package com.dayflow.app.platform.update

import com.dayflow.app.data.prefs.AppPrefs
import com.dayflow.app.data.update.UpdateRepository
import com.dayflow.app.domain.update.InstalledVersion
import com.dayflow.app.domain.update.ReleaseInfo
import com.dayflow.app.domain.update.UpdateConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

enum class UpdatePhase { IDLE, CHECKING, UP_TO_DATE, AVAILABLE, DOWNLOADING, VERIFYING, NEEDS_PERMISSION, AWAITING_APPROVAL, FAILED }

data class UpdateUiState(
    val installed: InstalledVersion,
    val phase: UpdatePhase = UpdatePhase.IDLE,
    val release: ReleaseInfo? = null,
    val bytesRead: Long = 0,
    val bytesTotal: Long = 0,
    val message: String? = null,
    /** After a failure: true = tapping Update again can work (network trouble, user cancelled). */
    val retryable: Boolean = true,
    val lastCheckedAt: Long = 0,
    val postponed: Boolean = false,
) {
    val progress: Float get() = if (bytesTotal > 0) (bytesRead.toFloat() / bytesTotal).coerceIn(0f, 1f) else 0f

    /** The non-intrusive card on Home. Hidden while postponed and whenever there is no release to talk about. */
    val bannerVisible: Boolean
        get() = release != null && !postponed && phase in BANNER_PHASES

    private companion object {
        val BANNER_PHASES = setOf(
            UpdatePhase.AVAILABLE, UpdatePhase.DOWNLOADING, UpdatePhase.VERIFYING,
            UpdatePhase.NEEDS_PERMISSION, UpdatePhase.AWAITING_APPROVAL, UpdatePhase.FAILED,
        )
    }
}

/**
 * Process-wide update coordinator: check -> download -> verify -> install. It owns its coroutine scope, so a
 * download keeps going while the user moves between screens. Never installs anything silently.
 */
@Singleton
class UpdateManager @Inject constructor(
    private val repo: UpdateRepository,
    private val prefs: AppPrefs,
    private val downloader: ApkDownloader,
    private val verifier: ApkVerifier,
    private val installer: ApkInstaller,
    bus: UpdateInstallBus,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _state = MutableStateFlow(UpdateUiState(installed = repo.installed()))
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    private var job: Job? = null
    private var verifiedFile: File? = null

    init {
        scope.launch { bus.events.collect(::onInstallEvent) }
    }

    /** Called once per app start. Does nothing when automatic checks are off or a check ran recently. */
    fun onAppStart() { scope.launch { runCheck(manual = false) } }

    /** "Check for updates" button. */
    fun checkNow() { scope.launch { runCheck(manual = true) } }

    /** Back from system settings: continue the install if the user just allowed it. */
    fun onResume() {
        val s = _state.value
        if (s.phase == UpdatePhase.NEEDS_PERMISSION && installer.canInstall()) {
            val file = verifiedFile
            if (file != null && file.isFile) scope.launch { installNow(file) }
        }
    }

    fun startUpdate() {
        val release = _state.value.release ?: return
        if (job?.isActive == true) return
        job = scope.launch { downloadAndInstall(release) }
    }

    fun cancelDownload() {
        job?.cancel()
        _state.update { it.copy(phase = UpdatePhase.AVAILABLE, message = null, bytesRead = 0) }
    }

    /** "Later": hide the card for 24 hours. The Settings screen still shows the update. */
    fun postpone() {
        val tag = _state.value.release?.tag ?: return
        _state.update { it.copy(postponed = true) }
        scope.launch { prefs.postponeUpdate(tag, System.currentTimeMillis() + UpdateConfig.POSTPONE_MS) }
    }

    fun dismissFailure() {
        _state.update {
            if (it.release != null && it.retryable) it.copy(phase = UpdatePhase.AVAILABLE, message = null)
            else it.copy(phase = UpdatePhase.UP_TO_DATE, release = null, message = null)
        }
    }

    fun installSettingsIntent() = installer.settingsIntent()

    // ---- internals ----

    private suspend fun runCheck(manual: Boolean) {
        when (_state.value.phase) {
            UpdatePhase.CHECKING, UpdatePhase.DOWNLOADING, UpdatePhase.VERIFYING, UpdatePhase.AWAITING_APPROVAL,
            UpdatePhase.NEEDS_PERMISSION -> return
            else -> Unit
        }
        if (manual) {
            prefs.postponeUpdate(null, 0L)
            _state.update { it.copy(phase = UpdatePhase.CHECKING, message = null, postponed = false) }
        }
        val outcome = repo.check(manual)
        val p = prefs.updatePrefsNow()
        val installed = repo.installed()
        when (outcome) {
            is UpdateRepository.Outcome.Available -> {
                val postponed = !manual && p.postponedTag == outcome.release.tag && System.currentTimeMillis() < p.postponedUntil
                _state.update {
                    it.copy(installed = installed, phase = UpdatePhase.AVAILABLE, release = outcome.release, message = null,
                        retryable = true, postponed = postponed, lastCheckedAt = p.lastCheckAt)
                }
            }
            UpdateRepository.Outcome.UpToDate -> {
                downloader.cleanup()
                _state.update {
                    it.copy(installed = installed, phase = UpdatePhase.UP_TO_DATE, release = null, message = null, lastCheckedAt = p.lastCheckAt)
                }
            }
            UpdateRepository.Outcome.Skipped -> Unit
            is UpdateRepository.Outcome.Failed -> {
                // Automatic checks fail silently (offline, rate limit); only a manual check reports it.
                if (manual) {
                    _state.update {
                        it.copy(installed = installed, phase = UpdatePhase.FAILED, release = null, message = outcome.reason, lastCheckedAt = p.lastCheckAt)
                    }
                } else if (_state.value.phase == UpdatePhase.CHECKING) {
                    _state.update { it.copy(phase = UpdatePhase.IDLE) }
                }
            }
        }
    }

    private suspend fun downloadAndInstall(release: ReleaseInfo) {
        _state.update { it.copy(phase = UpdatePhase.DOWNLOADING, bytesRead = 0, bytesTotal = release.apkSize, message = null, postponed = false) }
        var file: File? = null
        var failure: String? = null
        downloader.download(release).collect { p ->
            when (p) {
                is ApkDownloader.Progress.Downloading ->
                    _state.update { it.copy(bytesRead = p.read, bytesTotal = if (p.total > 0) p.total else it.bytesTotal) }
                is ApkDownloader.Progress.Done -> file = p.file
                is ApkDownloader.Progress.Failed -> failure = p.reason
            }
        }
        failure?.let { fail(it, retryable = true); return }
        val apk = file ?: return

        _state.update { it.copy(phase = UpdatePhase.VERIFYING, message = null) }
        when (val verdict = withContext(Dispatchers.IO) { verifier.verify(apk) }) {
            is ApkVerifier.Verdict.Rejected -> {
                apk.delete()
                if (verdict.permanent) prefs.rejectUpdate(release.tag)
                fail(verdict.reason, retryable = !verdict.permanent)
            }
            ApkVerifier.Verdict.Ok -> {
                verifiedFile = apk
                if (installer.canInstall()) installNow(apk) else _state.update { it.copy(phase = UpdatePhase.NEEDS_PERMISSION, message = null) }
            }
        }
    }

    private suspend fun installNow(apk: File) {
        _state.update { it.copy(phase = UpdatePhase.AWAITING_APPROVAL, message = null) }
        when (val r = withContext(Dispatchers.IO) { installer.install(apk) }) {
            ApkInstaller.Start.Started -> Unit   // Android now shows its confirmation screen
            is ApkInstaller.Start.Error -> fail(r.message, retryable = true)
        }
    }

    private fun onInstallEvent(e: InstallEvent) {
        if (_state.value.phase != UpdatePhase.AWAITING_APPROVAL) return
        when (e) {
            InstallEvent.Aborted -> _state.update { it.copy(phase = UpdatePhase.AVAILABLE, message = "The installation was cancelled. You can try again any time.") }
            is InstallEvent.Failed -> fail(e.message, retryable = false)
        }
    }

    private fun fail(reason: String, retryable: Boolean) {
        _state.update { it.copy(phase = UpdatePhase.FAILED, message = reason, retryable = retryable) }
    }
}
