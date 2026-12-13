package com.remote.haiertv.projector

import com.remote.haiertv.core.ControlMode
import com.remote.haiertv.core.Haptics
import com.remote.haiertv.core.RemoteController
import com.remote.haiertv.data.SettingsRepository
import com.remote.haiertv.data.TvDevice
import com.remote.haiertv.ir.IrTransmitter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Routes Epson projector buttons to IR (phone IR blaster) or LAN (ESC/VP.net).
 * In LAN mode, keys with no network command fall back to IR when the phone has a blaster.
 */
@Singleton
class ProjectorController @Inject constructor(
    private val ir: IrTransmitter,
    val net: EscVpNetClient,
    private val settings: SettingsRepository,
    private val haptics: Haptics,
    private val remote: RemoteController,
) {
    private val _mode = MutableStateFlow(if (ir.hasEmitter) ControlMode.IR else ControlMode.WIFI)
    val mode: StateFlow<ControlMode> = _mode
    val hasIrEmitter get() = ir.hasEmitter

    private var device: TvDevice? = null

    suspend fun select(tv: TvDevice) {
        device = tv
        remote.select(tv)
        _mode.value = if (tv.mode == ControlMode.WIFI.name && tv.host.isNotBlank()) ControlMode.WIFI else ControlMode.IR
        if (_mode.value == ControlMode.WIFI) net.connect(tv.host, tv.password)
    }

    suspend fun setMode(m: ControlMode) {
        _mode.value = m
        val tv = device
        if (m == ControlMode.WIFI) {
            if (tv == null || tv.host.isBlank()) remote.toast("Add the projector's IP address first (Home → Add device → Epson projector)")
            else net.connect(tv.host, tv.password)
        } else net.disconnect()
    }

    suspend fun press(key: EpsonKey, repeat: Boolean = false) {
        if (!repeat && settings.vibrate.first()) haptics.tick(key == EpsonKey.POWER)
        when (_mode.value) {
            ControlMode.WIFI -> {
                val cmd = key.net
                when {
                    cmd != null -> net.send(cmd).onFailure { if (!repeat) remote.toast(it.message ?: "Projector command failed") }
                    ir.hasEmitter -> sendIr(key, repeat)
                    !repeat -> remote.toast("${key.label} works over IR only — switch to IR mode")
                }
            }
            else -> sendIr(key, repeat)
        }
    }

    private suspend fun sendIr(key: EpsonKey, repeat: Boolean) {
        if (!ir.hasEmitter) { if (!repeat) remote.toast("No IR blaster on this phone — use LAN mode"); return }
        val code = key.irCode ?: run { if (!repeat) remote.toast("${key.label} has no known IR code for this remote"); return }
        // Send a full frame on every press and every hold-repeat (each one counts as a key press).
        ir.send(code).onFailure { remote.toast(it.message ?: "IR transmit failed") }
    }
}
