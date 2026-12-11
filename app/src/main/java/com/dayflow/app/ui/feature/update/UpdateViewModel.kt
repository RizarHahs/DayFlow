package com.dayflow.app.ui.feature.update

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dayflow.app.data.prefs.AppPrefs
import com.dayflow.app.platform.update.UpdateManager
import com.dayflow.app.platform.update.UpdateUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Thin UI face of [UpdateManager], which is a singleton, so every screen sees the same state. */
@HiltViewModel
class UpdateViewModel @Inject constructor(
    private val manager: UpdateManager,
    private val prefs: AppPrefs,
) : ViewModel() {
    val state: StateFlow<UpdateUiState> = manager.state
    val autoCheck: StateFlow<Boolean> = prefs.updatePrefs.map { it.auto }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    fun onAppStart() = manager.onAppStart()
    fun onResume() = manager.onResume()
    fun check() = manager.checkNow()
    fun update() = manager.startUpdate()
    fun cancel() = manager.cancelDownload()
    fun later() = manager.postpone()
    fun dismissFailure() = manager.dismissFailure()
    fun installSettingsIntent(): Intent = manager.installSettingsIntent()
    fun setAuto(v: Boolean) { viewModelScope.launch { prefs.setUpdateAuto(v) } }
}
