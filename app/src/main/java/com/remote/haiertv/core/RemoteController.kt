package com.remote.haiertv.core

import com.remote.haiertv.data.SettingsRepository
import com.remote.haiertv.data.TvDevice
import com.remote.haiertv.ir.IrCodeRepository
import com.remote.haiertv.ir.IrTransmitter
import com.remote.haiertv.wifi.AdbClient
import com.remote.haiertv.wifi.AndroidTvRemoteClient
import com.remote.haiertv.wifi.WifiState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single entry point for every button: routes the key to IR (ConsumerIrManager),
 * Wi-Fi (Android TV Remote v2) or ADB, depending on the selected [ControlMode].
 */
@Singleton
class RemoteController @Inject constructor(
    private val ir: IrTransmitter,
    private val irCodes: IrCodeRepository,
    val atv: AndroidTvRemoteClient,
    val adb: AdbClient,
    private val settings: SettingsRepository,
    private val haptics: Haptics,
) {
    private val _mode = MutableStateFlow(if (ir.hasEmitter) ControlMode.IR else ControlMode.WIFI)
    val mode: StateFlow<ControlMode> = _mode

    private val _activeTv = MutableStateFlow<TvDevice?>(null)
    val activeTv: StateFlow<TvDevice?> = _activeTv

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages

    val hasIrEmitter get() = ir.hasEmitter

    fun setMode(m: ControlMode) {
        _mode.value = m
        val tv = _activeTv.value?.takeUnless { it.isProjector }
        when (m) {
            ControlMode.WIFI -> { adb.disconnect(); if (tv != null && tv.host.isNotBlank()) atv.connect(tv.host) }
            ControlMode.ADB -> atv.disconnect()
            ControlMode.IR -> {}
        }
    }

    suspend fun select(tv: TvDevice) {
        _activeTv.value = tv
        settings.setActiveTv(tv.id)
        if (tv.isProjector) {
            // Projectors are driven by ProjectorController; stop any TV network session.
            atv.disconnect(); adb.disconnect()
            return
        }
        val m = runCatching { ControlMode.valueOf(tv.mode) }.getOrDefault(ControlMode.IR)
        if (m == ControlMode.IR) settings.setIrSet(tv.irSetIndex)
        _mode.value = m
        when (m) {
            ControlMode.WIFI -> { adb.disconnect(); atv.connect(tv.host) }
            ControlMode.ADB -> { atv.disconnect(); adb.connect(tv.host) }
            ControlMode.IR -> {}
        }
    }

    private suspend fun feedback(strong: Boolean = false) {
        if (settings.vibrate.first()) haptics.tick(strong)
    }

    /** Short press. */
    suspend fun press(key: RemoteKey) {
        feedback(key == RemoteKey.POWER)
        when (_mode.value) {
            ControlMode.IR -> sendIr(key, repeat = false)
            ControlMode.WIFI -> {
                appFor(key)?.let { launchApp(it); return }
                if (!atv.isConnected) { notConnected(); return }
                atv.sendKey(key.androidKeyCode)
            }
            ControlMode.ADB -> {
                appFor(key)?.let { launchApp(it); return }
                if (adb.state.value !is WifiState.Connected) { notConnected(); return }
                adb.keyEvent(key.androidKeyCode)
            }
        }
    }

    /** Called repeatedly (every ~110 ms) while a repeatable key is held. */
    suspend fun repeat(key: RemoteKey) {
        when (_mode.value) {
            ControlMode.IR -> sendIr(key, repeat = true)
            ControlMode.WIFI -> if (atv.isConnected) atv.sendKey(key.androidKeyCode)
            ControlMode.ADB -> adb.keyEvent(key.androidKeyCode)
        }
    }

    private suspend fun sendIr(key: RemoteKey, repeat: Boolean) {
        if (!ir.hasEmitter) { _messages.tryEmit("No IR blaster on this phone — use Wi-Fi mode"); return }
        val code = irCodes.codeFor(key)
        if (code == null) {
            if (!repeat) _messages.tryEmit(
                if (appFor(key) != null) "${key.label} has no IR code in this set — use Wi-Fi mode or add a custom code"
                else "${key.label} has no IR code in this set. Add one in Custom codes."
            )
            return
        }
        val r = if (repeat) ir.sendRepeat(code) else ir.send(code)
        r.onFailure { _messages.tryEmit(it.message ?: "IR transmit failed") }
    }

    private fun appFor(key: RemoteKey) = TV_APPS.firstOrNull { it.key == key }

    suspend fun launchApp(app: TvApp) {
        feedback()
        when (_mode.value) {
            ControlMode.WIFI -> if (atv.isConnected) atv.launchApp(app.deepLink) else notConnected()
            ControlMode.ADB -> if (adb.state.value is WifiState.Connected) adb.launch(app.packageName) else notConnected()
            ControlMode.IR -> {
                val k = app.key
                if (k != null && irCodes.codeFor(k) != null) sendIr(k, false)
                else _messages.tryEmit("Launching apps needs Wi-Fi mode")
            }
        }
    }

    suspend fun sendText(text: String) {
        when (_mode.value) {
            ControlMode.WIFI -> if (atv.isConnected) atv.sendText(text) else notConnected()
            ControlMode.ADB -> if (adb.state.value is WifiState.Connected) adb.text(text) else notConnected()
            ControlMode.IR -> _messages.tryEmit("Typing text needs Wi-Fi mode")
        }
    }

    private fun notConnected() {
        _messages.tryEmit(
            if (_activeTv.value?.host.isNullOrBlank()) "No Wi-Fi TV selected — add one from Home"
            else "TV not connected — reconnecting…"
        )
        val tv = _activeTv.value ?: return
        if (_mode.value == ControlMode.WIFI && tv.host.isNotBlank()) atv.connect(tv.host)
    }

    fun toast(msg: String) { _messages.tryEmit(msg) }
}
