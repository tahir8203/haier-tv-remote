package com.remote.haiertv.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.remote.haiertv.core.ControlMode
import com.remote.haiertv.core.RemoteController
import com.remote.haiertv.data.SettingsRepository
import com.remote.haiertv.data.TvDao
import com.remote.haiertv.data.TvDevice
import com.remote.haiertv.projector.EpsonKey
import com.remote.haiertv.projector.EscVpNetClient
import com.remote.haiertv.projector.ProjectorController
import com.remote.haiertv.projector.ProjectorNetState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProjectorViewModel @Inject constructor(
    val controller: ProjectorController,
    remote: RemoteController,
    settings: SettingsRepository,
) : ViewModel() {
    val mode = controller.mode
    val netState = controller.net.state
    val device = remote.activeTv
    val autoRepeat = settings.autoRepeat.stateIn(viewModelScope, SharingStarted.Eagerly, true)

    private val _numMode = MutableStateFlow(false)
    /** Mirrors the "Num" key: when on, 0/All sends the digit 0 instead of Auto. */
    val numMode = _numMode.asStateFlow()

    fun press(key: EpsonKey) = viewModelScope.launch { controller.press(key) }
    fun repeat(key: EpsonKey) = viewModelScope.launch { controller.press(key, repeat = true) }
    fun toggleNum() { _numMode.value = !_numMode.value }
    fun zeroOrAuto() = press(if (_numMode.value) EpsonKey.NUM_0 else EpsonKey.AUTO)
    fun setMode(m: ControlMode) = viewModelScope.launch { controller.setMode(m) }
    fun reconnect() = viewModelScope.launch { controller.setMode(ControlMode.WIFI) }
}

@HiltViewModel
class ProjectorSetupViewModel @Inject constructor(
    private val dao: TvDao,
    private val controller: ProjectorController,
    private val net: EscVpNetClient,
) : ViewModel() {
    val hasIr = controller.hasIrEmitter

    private val _scanning = MutableStateFlow(false)
    val scanning = _scanning.asStateFlow()
    private val _found = MutableStateFlow<List<String>>(emptyList())
    val found = _found.asStateFlow()
    private val _busy = MutableStateFlow<String?>(null)
    val busy = _busy.asStateFlow()
    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()
    private val _done = MutableStateFlow(false)
    val done = _done.asStateFlow()

    fun scan() = viewModelScope.launch {
        _scanning.value = true
        _found.value = runCatching { EscVpNetClient.scanLan() }.getOrDefault(emptyList())
        _scanning.value = false
        if (_found.value.isEmpty()) _error.value = "No projector found on this Wi-Fi. Make sure it is on the same network, then type its IP address."
    }

    /** Test-fires Power over IR so the user can check the phone reaches the projector. */
    fun testIr() = viewModelScope.launch {
        val before = controller.mode.value
        controller.setMode(ControlMode.IR)
        controller.press(EpsonKey.POWER)
        if (before != ControlMode.IR) controller.setMode(before)
    }

    fun saveIr(name: String) = viewModelScope.launch {
        save(TvDevice(name = name.ifBlank { "Epson projector" }, mode = ControlMode.IR.name, kind = TvDevice.KIND_PROJECTOR))
    }

    fun connectLan(name: String, host: String, password: String) = viewModelScope.launch {
        _busy.value = "Connecting to $host…"
        net.connect(host.trim(), password)
            .onSuccess {
                val existing = dao.findByHost(host.trim(), ControlMode.WIFI.name)?.takeIf { it.isProjector }
                save(
                    (existing ?: TvDevice(name = name.ifBlank { "Epson projector" }, host = host.trim(), mode = ControlMode.WIFI.name, kind = TvDevice.KIND_PROJECTOR))
                        .copy(password = password, paired = true)
                )
            }
            .onFailure { _error.value = (net.state.value as? ProjectorNetState.Error)?.message ?: it.message }
        _busy.value = null
    }

    private suspend fun save(tv: TvDevice) {
        val updated = tv.copy(lastUsed = System.currentTimeMillis())
        val id = dao.upsert(updated)
        controller.select(updated.copy(id = if (updated.id == 0L) id else updated.id))
        _done.value = true
    }

    fun clearError() { _error.value = null }
}
