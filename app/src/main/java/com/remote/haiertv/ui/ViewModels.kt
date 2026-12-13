package com.remote.haiertv.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.remote.haiertv.core.ControlMode
import com.remote.haiertv.core.RemoteController
import com.remote.haiertv.core.RemoteKey
import com.remote.haiertv.core.TvApp
import com.remote.haiertv.data.SettingsRepository
import com.remote.haiertv.data.ThemeMode
import com.remote.haiertv.data.TvDao
import com.remote.haiertv.data.TvDevice
import com.remote.haiertv.ir.IrCode
import com.remote.haiertv.ir.IrCodeParser
import com.remote.haiertv.ir.IrCodeRepository
import com.remote.haiertv.ir.IrTransmitter
import com.remote.haiertv.wifi.CertManager
import com.remote.haiertv.wifi.DiscoveredTv
import com.remote.haiertv.wifi.PairingClient
import com.remote.haiertv.wifi.TvDiscovery
import com.remote.haiertv.wifi.WifiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val dao: TvDao,
    val controller: RemoteController,
    private val projector: com.remote.haiertv.projector.ProjectorController,
) : ViewModel() {
    val theme = settings.theme.stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.DARK)
    val messages = controller.messages

    init {
        viewModelScope.launch {
            val id = settings.activeTvId.first()
            if (id > 0) dao.get(id)?.let { if (it.isProjector) projector.select(it) else controller.select(it) }
        }
    }
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val dao: TvDao,
    val controller: RemoteController,
    private val projector: com.remote.haiertv.projector.ProjectorController,
) : ViewModel() {
    val tvs = dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val mode = controller.mode
    val activeTv = controller.activeTv

    fun open(tv: TvDevice, then: () -> Unit) = viewModelScope.launch {
        val updated = tv.copy(lastUsed = System.currentTimeMillis())
        dao.upsert(updated)
        if (updated.isProjector) projector.select(updated) else controller.select(updated)
        then()
    }

    fun delete(tv: TvDevice) = viewModelScope.launch { dao.delete(tv) }
    fun setMode(m: ControlMode) = controller.setMode(m)
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class RemoteViewModel @Inject constructor(
    val controller: RemoteController,
    settings: SettingsRepository,
) : ViewModel() {
    val mode = controller.mode
    val activeTv = controller.activeTv
    val autoRepeat = settings.autoRepeat.stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val connection: StateFlow<WifiState> = controller.mode.flatMapLatest { m ->
        when (m) {
            ControlMode.WIFI -> controller.atv.state
            ControlMode.ADB -> controller.adb.state
            ControlMode.IR -> flowOf(WifiState.Disconnected)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, WifiState.Disconnected)

    fun press(key: RemoteKey) = viewModelScope.launch { controller.press(key) }
    fun repeat(key: RemoteKey) = viewModelScope.launch { controller.repeat(key) }
    fun launch(app: TvApp) = viewModelScope.launch { controller.launchApp(app) }
    fun sendText(t: String) = viewModelScope.launch { controller.sendText(t) }

    /** Voice result: open the TV's search (KEYCODE_SEARCH) and type the recognised text into it. */
    fun voiceSearch(t: String) = viewModelScope.launch {
        controller.toast("Searching: \"$t\"")
        if (controller.mode.value == ControlMode.WIFI && controller.atv.isConnected) controller.atv.sendKey(84)
        else if (controller.mode.value == ControlMode.ADB) controller.adb.keyEvent(84)
        kotlinx.coroutines.delay(1500)
        controller.sendText(t)
    }
    fun setMode(m: ControlMode) = controller.setMode(m)
    fun reconnect() {
        val tv = controller.activeTv.value ?: return
        viewModelScope.launch { controller.select(tv) }
    }
}

sealed class PairUi {
    data object Idle : PairUi()
    data class Working(val text: String) : PairUi()
    data class EnterCode(val host: String, val name: String, val error: String? = null) : PairUi()
    data class Failed(val message: String) : PairUi()
    data object Done : PairUi()
}

@HiltViewModel
class WifiSetupViewModel @Inject constructor(
    private val discovery: TvDiscovery,
    private val pairing: PairingClient,
    private val dao: TvDao,
    private val controller: RemoteController,
) : ViewModel() {
    private val _found = MutableStateFlow<List<DiscoveredTv>>(emptyList())
    val found = _found.asStateFlow()
    private val _scanning = MutableStateFlow(false)
    val scanning = _scanning.asStateFlow()
    private val _ui = MutableStateFlow<PairUi>(PairUi.Idle)
    val ui = _ui.asStateFlow()
    private var scanJob: Job? = null

    fun scan() {
        scanJob?.cancel()
        _scanning.value = true
        scanJob = viewModelScope.launch {
            discovery.discover()
                .catch { _ui.value = PairUi.Failed(it.message ?: "Network scan failed"); _scanning.value = false }
                .collect { _found.value = it }
        }
        viewModelScope.launch { kotlinx.coroutines.delay(12_000); _scanning.value = false }
    }

    override fun onCleared() { pairing.close(); super.onCleared() }

    /** Google TV / Android TV: start pairing; TV shows a code. */
    fun pair(host: String, name: String) = viewModelScope.launch {
        _ui.value = PairUi.Working("Connecting to $host…")
        runCatching { pairing.start(host, "Haier TV Remote") }
            .onSuccess { _ui.value = PairUi.EnterCode(host, name) }
            .onFailure {
                _ui.value = PairUi.Failed(
                    if (it is java.net.ConnectException || it is java.net.SocketTimeoutException || it is java.net.NoRouteToHostException)
                        "TV not found at $host. Make sure the TV is on and on the same Wi-Fi network."
                    else "Pairing failed: ${it.message ?: it.javaClass.simpleName}"
                )
            }
    }

    fun submitCode(code: String) = viewModelScope.launch {
        val s = _ui.value as? PairUi.EnterCode ?: return@launch
        _ui.value = PairUi.Working("Verifying code…")
        runCatching { pairing.finish(code) }
            .onSuccess {
                val existing = dao.findByHost(s.host, ControlMode.WIFI.name)
                val tv = (existing ?: TvDevice(name = s.name, host = s.host, mode = ControlMode.WIFI.name)).copy(paired = true, lastUsed = System.currentTimeMillis())
                val id = dao.upsert(tv)
                controller.select(tv.copy(id = if (tv.id == 0L) id else tv.id))
                _ui.value = PairUi.Done
            }
            .onFailure {
                val msg = it.message ?: "Pairing failed"
                if (msg.startsWith("Wrong code") || msg.startsWith("Code must")) _ui.value = s.copy(error = msg)
                else _ui.value = PairUi.Failed(msg)
            }
    }

    /** Older Haier smart TVs: ADB over network. */
    fun addAdb(host: String) = viewModelScope.launch {
        _ui.value = PairUi.Working("Connecting via ADB… accept the prompt on the TV")
        controller.adb.connect(host)
            .onSuccess {
                val tv = TvDevice(name = "Haier TV (ADB)", host = host, mode = ControlMode.ADB.name, paired = true)
                val id = dao.upsert(dao.findByHost(host, ControlMode.ADB.name)?.copy(lastUsed = System.currentTimeMillis()) ?: tv)
                controller.select((dao.get(id) ?: tv.copy(id = id)))
                _ui.value = PairUi.Done
            }
            .onFailure {
                _ui.value = PairUi.Failed((controller.adb.state.value as? WifiState.Error)?.message ?: "ADB connection failed")
            }
    }

    fun dismiss() { pairing.close(); _ui.value = PairUi.Idle }
}

@HiltViewModel
class IrSetupViewModel @Inject constructor(
    private val repo: IrCodeRepository,
    private val ir: IrTransmitter,
    private val settings: SettingsRepository,
    private val dao: TvDao,
    private val controller: RemoteController,
) : ViewModel() {
    val hasEmitter = ir.hasEmitter
    val sets = repo.sets

    enum class Step { POWER, CONFIRM_VOLUME, DONE, ALL_FAILED }

    private val _index = MutableStateFlow(0)
    val index = _index.asStateFlow()
    private val _step = MutableStateFlow(Step.POWER)
    val step = _step.asStateFlow()

    private fun send(key: RemoteKey) = viewModelScope.launch {
        val code = sets.getOrNull(_index.value)?.keys?.get(key)
        if (code == null) { controller.toast("This set has no ${key.label} code"); return@launch }
        ir.send(code).onFailure { controller.toast(it.message ?: "IR failed") }
    }

    fun sendPower() = send(RemoteKey.POWER)
    fun sendVolume() = send(RemoteKey.VOL_UP)

    fun responded() { _step.value = Step.CONFIRM_VOLUME }

    fun notResponded() {
        if (_index.value < sets.lastIndex) { _index.value++; _step.value = Step.POWER }
        else _step.value = Step.ALL_FAILED
    }

    fun confirmed() = viewModelScope.launch {
        val i = _index.value
        settings.setIrSet(i)
        val tv = TvDevice(name = "Haier TV (IR · ${sets[i].name.substringBefore(" ·")})", mode = ControlMode.IR.name, irSetIndex = i)
        val id = dao.upsert(tv)
        controller.select(tv.copy(id = id))
        _step.value = Step.DONE
    }

    fun restart() { _index.value = 0; _step.value = Step.POWER }
}

@HiltViewModel
class CustomCodesViewModel @Inject constructor(
    private val repo: IrCodeRepository,
    private val ir: IrTransmitter,
    private val settings: SettingsRepository,
    private val controller: RemoteController,
) : ViewModel() {
    val codes = repo.effectiveCodes.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    val custom = settings.customCodes.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    fun parse(text: String): IrCode? = IrCodeParser.parse(text)

    fun test(text: String) = viewModelScope.launch {
        val c = IrCodeParser.parse(text) ?: run { controller.toast("Can't read that code"); return@launch }
        ir.send(c).onSuccess { controller.toast("Sent") }.onFailure { controller.toast(it.message ?: "IR failed") }
    }

    fun save(key: RemoteKey, text: String): Boolean {
        val c = IrCodeParser.parse(text) ?: return false
        viewModelScope.launch { settings.setCustomCode(key, c); controller.toast("${key.label} saved") }
        return true
    }

    fun reset(key: RemoteKey) = viewModelScope.launch { settings.setCustomCode(key, null) }
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val dao: TvDao,
    private val certs: CertManager,
    private val controller: RemoteController,
    repo: IrCodeRepository,
) : ViewModel() {
    val vibrate = settings.vibrate.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val autoRepeat = settings.autoRepeat.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val theme = settings.theme.stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.DARK)
    val irSetName = combine(settings.irSetIndex, settings.irConfigured) { i, ok ->
        if (ok) repo.sets.getOrNull(i)?.name ?: "—" else "Not set up"
    }.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    val hasIr = controller.hasIrEmitter

    fun setVibrate(v: Boolean) = viewModelScope.launch { settings.setVibrate(v) }
    fun setAutoRepeat(v: Boolean) = viewModelScope.launch { settings.setAutoRepeat(v) }
    fun setTheme(t: ThemeMode) = viewModelScope.launch { settings.setTheme(t) }
    fun resetIr() = viewModelScope.launch { settings.resetIr(); controller.toast("IR code set reset") }
    fun removeTvs() = viewModelScope.launch {
        dao.deleteAll(); settings.setActiveTv(-1)
        controller.atv.disconnect(); controller.adb.disconnect()
        certs.reset()
        controller.toast("All saved TVs removed")
    }
}
