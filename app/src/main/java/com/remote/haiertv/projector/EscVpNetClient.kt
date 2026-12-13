package com.remote.haiertv.projector

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import javax.inject.Inject
import javax.inject.Singleton

sealed class ProjectorNetState {
    data object Disconnected : ProjectorNetState()
    data class Connecting(val host: String) : ProjectorNetState()
    data class Connected(val host: String) : ProjectorNetState()
    data class Error(val message: String) : ProjectorNetState()
}

/**
 * Epson projector control over the LAN: ESC/VP.net (TCP 3629) carrying ESC/VP21 commands.
 *
 * Handshake: client sends the 16-byte header "ESC/VP.net" + version 0x10 + type 0x03 (CONNECT)
 * + 2 reserved + status + header count. With a password, one 18-byte header follows
 * (id 0x01, attribute 0x01, 16-byte password). The projector answers with a 16-byte header whose
 * status byte is 0x20 when accepted (0x43 = wrong/missing password, 0x53 = busy).
 * Then each command is ASCII ending in CR; the projector answers "...\r:" (or "ERR\r:").
 */
@Singleton
class EscVpNetClient @Inject constructor() {
    private val lock = Mutex()
    private var socket: Socket? = null
    private var input: InputStream? = null
    private var out: OutputStream? = null
    private var host: String? = null
    private var password: String = ""
    /** TCP port; 3629 on every Epson projector (overridable for tests). */
    internal var port: Int = PORT

    private val _state = MutableStateFlow<ProjectorNetState>(ProjectorNetState.Disconnected)
    val state: StateFlow<ProjectorNetState> = _state

    val isConnected get() = _state.value is ProjectorNetState.Connected

    suspend fun connect(host: String, password: String = ""): Result<Unit> = lock.withLock {
        this.host = host; this.password = password
        withContext(Dispatchers.IO) { openLocked() }
    }

    private fun openLocked(): Result<Unit> {
        val h = host ?: return Result.failure(IllegalStateException("No projector address"))
        closeLocked()
        _state.value = ProjectorNetState.Connecting(h)
        return runCatching {
            val s = Socket()
            s.connect(InetSocketAddress(h, port), 4000)
            s.soTimeout = 6000
            socket = s; input = s.getInputStream(); out = s.getOutputStream()
            out!!.write(helloPacket(password)); out!!.flush()
            val resp = readExactly(16)
            if (String(resp, 0, 10, Charsets.US_ASCII) != "ESC/VP.net") error("Not an Epson projector (no ESC/VP.net reply)")
            when (val status = resp[14].toInt() and 0xFF) {
                0x20 -> {}
                0x43 -> error("Projector password is wrong or required (Network settings → Projector password / Monitor password)")
                0x53 -> error("Projector is busy — try again in a moment")
                else -> error("Projector refused the connection (status 0x%02X)".format(status))
            }
            _state.value = ProjectorNetState.Connected(h)
        }.onFailure {
            closeLocked()
            _state.value = ProjectorNetState.Error(
                when (it) {
                    is java.net.ConnectException, is java.net.SocketTimeoutException, is java.net.NoRouteToHostException ->
                        "Projector not found at $h. Check it is on the same network and LAN control is enabled."
                    else -> it.message ?: "Connection failed"
                }
            )
        }
    }

    /** Sends one ESC/VP21 command and returns the projector's reply (without the ':' prompt). */
    suspend fun command(cmd: String): Result<String> = lock.withLock {
        withContext(Dispatchers.IO) {
            if (socket == null) openLocked().onFailure { return@withContext Result.failure(it) }
            val first = runCatching { exchange(cmd) }
            if (first.isSuccess) first
            else {
                // Connection may have dropped (projector closes idle links): reconnect once and retry.
                openLocked().fold({ runCatching { exchange(cmd) } }, { Result.failure(it) })
            }
        }
    }

    private fun exchange(cmd: String): String {
        out!!.write((cmd + "\r").toByteArray(Charsets.US_ASCII)); out!!.flush()
        val sb = StringBuilder()
        while (true) {
            val b = input!!.read()
            if (b < 0) throw java.io.EOFException("Projector closed the connection")
            if (b == ':'.code) break
            sb.append(b.toChar())
        }
        val reply = sb.toString().trim()
        if (reply.contains("ERR")) error("Projector rejected \"$cmd\" (not available in the current state)")
        return reply
    }

    /** Runs a [NetCmd]; toggles query the current state first. */
    suspend fun send(cmd: NetCmd): Result<String> = when (cmd) {
        is NetCmd.Plain -> command(cmd.command)
        is NetCmd.Toggle -> command("${cmd.name}?").fold({ reply ->
            // e.g. "PWR=01" (on), "PWR=00"/"PWR=04" (standby), "MUTE=ON", "FREEZE=OFF"
            val value = reply.substringAfter('=', "").trim()
            val isOn = when (cmd.name) { "PWR" -> value == "01" || value == "02"; else -> value == "ON" }
            command("${cmd.name} ${if (isOn) cmd.offValue else cmd.onValue}")
        }, { Result.failure(it) })
    }

    fun disconnect() { closeLocked(); _state.value = ProjectorNetState.Disconnected }

    private fun closeLocked() {
        runCatching { socket?.close() }
        socket = null; input = null; out = null
    }

    private fun readExactly(n: Int): ByteArray {
        val buf = ByteArray(n); var r = 0
        while (r < n) { val k = input!!.read(buf, r, n - r); if (k < 0) throw java.io.EOFException("Projector closed the connection"); r += k }
        return buf
    }

    companion object {
        const val PORT = 3629

        fun helloPacket(password: String): ByteArray {
            val head = "ESC/VP.net".toByteArray(Charsets.US_ASCII) + byteArrayOf(0x10, 0x03, 0, 0, 0, if (password.isEmpty()) 0 else 1)
            if (password.isEmpty()) return head
            val pw = ByteArray(16); password.toByteArray(Charsets.US_ASCII).copyInto(pw, endIndex = minOf(16, password.length))
            return head + byteArrayOf(0x01, 0x01) + pw
        }

        /** Scans the phone's /24 Wi-Fi subnet for devices with port 3629 open. */
        suspend fun scanLan(): List<String> = withContext(Dispatchers.IO) {
            val local = NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.inetAddresses.toList() }
                .filterIsInstance<Inet4Address>()
                .firstOrNull { it.isSiteLocalAddress } ?: return@withContext emptyList()
            val p = local.address
            val prefix = "${p[0].toInt() and 0xFF}.${p[1].toInt() and 0xFF}.${p[2].toInt() and 0xFF}."
            val gate = Semaphore(48)
            coroutineScope {
                (1..254).map { i ->
                    async {
                        gate.withPermit {
                            val ip = prefix + i
                            runCatching { Socket().use { it.connect(InetSocketAddress(ip, PORT), 350) }; ip }.getOrNull()
                        }
                    }
                }.awaitAll().filterNotNull()
            }
        }
    }
}
