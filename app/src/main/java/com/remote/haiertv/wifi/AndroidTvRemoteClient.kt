package com.remote.haiertv.wifi

import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import javax.inject.Inject
import javax.inject.Singleton
import javax.net.ssl.SSLException
import javax.net.ssl.SSLSocket

class NotPairedException : Exception("Not paired")

sealed class WifiState {
    data object Disconnected : WifiState()
    data class Connecting(val host: String) : WifiState()
    data class Connected(val host: String, val tvName: String) : WifiState()
    data class NeedsPairing(val host: String) : WifiState()
    data class Error(val message: String) : WifiState()
}

/**
 * Android TV Remote protocol v2 — command channel (TLS port 6466).
 *
 * Handshake: TV sends RemoteConfigure -> we reply RemoteConfigure(code1=622, device info);
 * TV sends RemoteSetActive -> we reply RemoteSetActive(active=622). Afterwards the TV pings us
 * (RemotePingRequest, field 8) every few seconds and we must answer (RemotePingResponse, field 9).
 * If the link drops we reconnect automatically with back-off.
 */
@Singleton
class AndroidTvRemoteClient @Inject constructor(private val certs: CertManager) {
    private val tag = "AtvRemote"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeLock = Mutex()

    private val _state = MutableStateFlow<WifiState>(WifiState.Disconnected)
    val state: StateFlow<WifiState> = _state

    private val _volume = MutableStateFlow<Pair<Int, Int>?>(null) // level, max
    val volume: StateFlow<Pair<Int, Int>?> = _volume

    private var socket: SSLSocket? = null
    private var out: OutputStream? = null
    private var job: Job? = null
    private var host: String? = null
    private var wantConnected = false

    // IME counters, needed to type text into the TV's focused text field.
    private var imeCounter = 0
    private var fieldCounter = 0

    private object F {
        const val CONFIGURE = 1; const val SET_ACTIVE = 2; const val ERROR = 3
        const val PING_REQ = 8; const val PING_RESP = 9; const val KEY_INJECT = 10
        const val IME_KEY_INJECT = 20; const val IME_BATCH_EDIT = 21; const val IME_SHOW = 22
        const val START = 40; const val SET_VOLUME = 50; const val APP_LINK = 90
    }

    enum class Direction(val v: Int) { START_LONG(1), END_LONG(2), SHORT(3) }

    fun connect(host: String) {
        if (this.host == host && (_state.value is WifiState.Connected || _state.value is WifiState.Connecting)) return
        disconnect()
        this.host = host
        wantConnected = true
        job = scope.launch { runLoop(host) }
    }

    fun disconnect() {
        wantConnected = false
        job?.cancel(); job = null
        runCatching { socket?.close() }
        socket = null; out = null
        _state.value = WifiState.Disconnected
    }

    private suspend fun runLoop(host: String) {
        var backoff = 1000L
        while (scope.isActive && wantConnected) {
            _state.value = WifiState.Connecting(host)
            try {
                session(host)
                backoff = 1000L
            } catch (e: NotPairedException) {
                // TLS refused our certificate: this phone is not paired with this TV (yet).
                Log.w(tag, "TLS error", e)
                _state.value = WifiState.NeedsPairing(host)
                wantConnected = false
                return
            } catch (e: Exception) {
                Log.w(tag, "session ended", e)
                if (!wantConnected) return
                _state.value = WifiState.Error(
                    if (e is java.net.SocketTimeoutException || e is java.net.ConnectException || e is java.net.NoRouteToHostException)
                        "TV not found at $host. Is it on and on the same Wi-Fi?"
                    else "Connection lost — reconnecting…"
                )
            } finally {
                runCatching { socket?.close() }
                socket = null; out = null
            }
            if (!wantConnected) return
            delay(backoff)
            backoff = (backoff * 2).coerceAtMost(15_000)
        }
    }

    private suspend fun session(host: String) = withContext(Dispatchers.IO) {
        val s = certs.socketFactory().createSocket() as SSLSocket
        s.connect(InetSocketAddress(host, 6466), 6000)
        s.soTimeout = 20_000 // TV pings every ~5 s; a 20 s silence means the link is dead
        try {
            s.startHandshake()
        } catch (e: SSLException) {
            runCatching { s.close() }
            throw NotPairedException()
        }
        socket = s
        out = s.outputStream
        val input: InputStream = s.inputStream
        var tvName = host
        var gotMessage = false
        while (isActive) {
            val raw = try {
                ProtoWriter.readDelimited(input)
            } catch (e: Exception) {
                // An unpaired client is accepted by TLS but dropped right away.
                if (!gotMessage && (e is java.io.EOFException || e is SSLException)) throw NotPairedException()
                throw e
            }
            gotMessage = true
            val m = ProtoMessage(raw)
            when {
                m.has(F.CONFIGURE) -> {
                    m.msg(F.CONFIGURE)?.msg(2)?.let { info ->
                        val vendor = info.string(2).orEmpty(); val model = info.string(1).orEmpty()
                        if (model.isNotBlank()) tvName = "$vendor $model".trim()
                    }
                    send {
                        msg(F.CONFIGURE) {
                            int(1, 622)
                            msg(2) {
                                string(1, Build.MODEL ?: "Phone")
                                string(2, Build.MANUFACTURER ?: "Android")
                                int(3, 1)
                                string(4, "1")
                                string(5, "com.remote.haiertv")
                                string(6, "1.0.0")
                            }
                        }
                    }
                }
                m.has(F.SET_ACTIVE) -> {
                    send { msg(F.SET_ACTIVE) { int(1, 622) } }
                    _state.value = WifiState.Connected(host, tvName)
                }
                m.has(F.PING_REQ) -> {
                    val v = m.msg(F.PING_REQ)?.int(1) ?: 0
                    send { msg(F.PING_RESP) { int(1, v) } }
                }
                m.has(F.START) -> if (_state.value !is WifiState.Connected) _state.value = WifiState.Connected(host, tvName)
                m.has(F.SET_VOLUME) -> m.msg(F.SET_VOLUME)?.let { _volume.value = it.int(9) to it.int(8) }
                m.has(F.IME_KEY_INJECT) -> m.msg(F.IME_KEY_INJECT)?.msg(2)?.let { fieldCounter = it.int(1, fieldCounter) }
                m.has(F.IME_BATCH_EDIT) -> m.msg(F.IME_BATCH_EDIT)?.let {
                    imeCounter = it.int(1, imeCounter); fieldCounter = it.int(2, fieldCounter)
                }
                m.has(F.IME_SHOW) -> m.msg(F.IME_SHOW)?.msg(2)?.let { fieldCounter = it.int(1, fieldCounter) }
                m.has(F.ERROR) -> Log.w(tag, "TV reported error")
            }
        }
    }

    private suspend fun send(block: ProtoWriter.() -> Unit): Boolean = writeLock.withLock {
        val o = out ?: return false
        withContext(Dispatchers.IO) {
            runCatching { ProtoWriter.writeDelimited(o, ProtoWriter.build(block)) }.isSuccess
        }
    }

    val isConnected get() = _state.value is WifiState.Connected

    suspend fun sendKey(keyCode: Int, direction: Direction = Direction.SHORT): Boolean =
        send { msg(F.KEY_INJECT) { int(1, keyCode); int(2, direction.v) } }

    suspend fun launchApp(link: String): Boolean = send { msg(F.APP_LINK) { string(1, link) } }

    /** Replaces the focused text field's content with [text] (TV search box, etc.). */
    suspend fun sendText(text: String): Boolean {
        val ok = send {
            msg(F.IME_BATCH_EDIT) {
                int(1, imeCounter)
                int(2, fieldCounter)
                msg(3) {
                    int(1, 1)
                    msg(2) { int(1, text.length - 1); int(2, text.length - 1); string(3, text) }
                }
            }
        }
        imeCounter++
        return ok
    }
}
