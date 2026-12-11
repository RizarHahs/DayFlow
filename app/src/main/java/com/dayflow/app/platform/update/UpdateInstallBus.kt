package com.dayflow.app.platform.update

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

sealed interface InstallEvent {
    /** The user closed Android's install dialog without installing. */
    data object Aborted : InstallEvent
    data class Failed(val message: String) : InstallEvent
}

/** Carries the PackageInstaller result from [InstallResultReceiver] to the update manager. */
@Singleton
class UpdateInstallBus @Inject constructor() {
    private val _events = MutableSharedFlow<InstallEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<InstallEvent> = _events.asSharedFlow()
    fun emit(event: InstallEvent) { _events.tryEmit(event) }
}
