package com.remote.haiertv.wifi

import android.content.Context
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.DataInputStream
import java.io.File
import java.io.OutputStream
import java.math.BigInteger
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.interfaces.RSAPublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fallback for older Haier smart TVs: ADB over the network (port 5555, "ADB debugging" / developer mode on).
 * Implements the ADB wire protocol (CNXN/AUTH/OPEN/WRTE/OKAY/CLSE) with RSA auth, then runs
 * "input keyevent", "input text" and "monkey" shell commands. The first time, the TV shows
 * "Allow USB debugging?" — tick "Always allow" and press OK.
 */
@Singleton
class AdbClient @Inject constructor(@ApplicationContext private val context: Context) {
    private val lock = Mutex()
    private var socket: Socket? = null
    private var input: DataInputStream? = null
    private var out: OutputStream? = null
    private var localId = 1
    private var maxData = 4096

    private val _state = MutableStateFlow<WifiState>(WifiState.Disconnected)
    val state: StateFlow<WifiState> = _state

    private companion object {
        const val CNXN = 0x4e584e43; const val AUTH = 0x48545541; const val OPEN = 0x4e45504f
        const val OKAY = 0x59414b4f; const val CLSE = 0x45534c43; const val WRTE = 0x45545257
        const val VERSION = 0x01000000
        const val AUTH_TOKEN = 1; const val AUTH_SIGNATURE = 2; const val AUTH_RSAPUBLICKEY = 3
        val SHA1_PREFIX = byteArrayOf(0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e, 0x03, 0x02, 0x1a, 0x05, 0x00, 0x04, 0x14)
    }

    private class Msg(val cmd: Int, val arg0: Int, val arg1: Int, val data: ByteArray)

    private val keyPair: KeyPair by lazy { loadOrCreateKey() }

    private fun loadOrCreateKey(): KeyPair {
        val priv = File(context.filesDir, "adbkey"); val pub = File(context.filesDir, "adbkey.pub.der")
        val kf = KeyFactory.getInstance("RSA")
        if (priv.exists() && pub.exists()) {
            runCatching {
                return KeyPair(
                    kf.generatePublic(X509EncodedKeySpec(pub.readBytes())),
                    kf.generatePrivate(PKCS8EncodedKeySpec(priv.readBytes()))
                )
            }
        }
        val kp = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        priv.writeBytes(kp.private.encoded); pub.writeBytes(kp.public.encoded)
        return kp
    }

    suspend fun connect(host: String, port: Int = 5555): Result<Unit> = lock.withLock {
        withContext(Dispatchers.IO) {
            runCatching {
                closeInternal()
                _state.value = WifiState.Connecting(host)
                val s = Socket()
                s.connect(InetSocketAddress(host, port), 5000)
                s.soTimeout = 30_000 // time for the user to accept the RSA prompt on the TV
                socket = s; input = DataInputStream(s.getInputStream()); out = s.getOutputStream()
                write(CNXN, VERSION, maxData, "host::haier-remote\u0000".toByteArray())
                var sentSignature = false
                while (true) {
                    val m = read()
                    when (m.cmd) {
                        CNXN -> { maxData = m.arg1.coerceAtLeast(1024); break }
                        AUTH -> if (m.arg0 == AUTH_TOKEN) {
                            if (!sentSignature) {
                                write(AUTH, AUTH_SIGNATURE, 0, sign(m.data)); sentSignature = true
                            } else {
                                write(AUTH, AUTH_RSAPUBLICKEY, 0, publicKeyString().toByteArray() + 0)
                            }
                        }
                        else -> {}
                    }
                }
                s.soTimeout = 10_000
                _state.value = WifiState.Connected(host, "ADB $host")
            }.onFailure {
                closeInternal()
                _state.value = WifiState.Error(
                    if (it is java.net.ConnectException || it is java.net.SocketTimeoutException)
                        "Cannot reach $host:5555. Enable ADB/network debugging on the TV."
                    else "ADB connection failed: ${it.message}"
                )
            }
        }
    }

    /** Runs a shell command on the TV and returns its output. */
    suspend fun shell(command: String): Result<String> = lock.withLock {
        withContext(Dispatchers.IO) {
            runCatching {
                if (socket == null) error("Not connected")
                val id = localId++
                write(OPEN, id, 0, "shell:$command\u0000".toByteArray())
                val sb = StringBuilder()
                var remote = 0
                while (true) {
                    val m = read()
                    if (m.arg1 != id) continue
                    when (m.cmd) {
                        OKAY -> remote = m.arg0
                        WRTE -> { sb.append(String(m.data)); write(OKAY, id, m.arg0, ByteArray(0)) }
                        CLSE -> { write(CLSE, id, m.arg0.takeIf { it != 0 } ?: remote, ByteArray(0)); break }
                    }
                }
                sb.toString()
            }.onFailure {
                closeInternal()
                _state.value = WifiState.Error("ADB connection lost")
            }
        }
    }

    suspend fun keyEvent(code: Int) = shell("input keyevent $code")
    suspend fun text(t: String) = shell("input text '" + t.replace("'", "").replace(" ", "%s") + "'")
    suspend fun launch(pkg: String) = shell("monkey -p $pkg -c android.intent.category.LEANBACK_LAUNCHER 1 || monkey -p $pkg 1")

    fun disconnect() { closeInternal(); _state.value = WifiState.Disconnected }

    private fun closeInternal() {
        runCatching { socket?.close() }
        socket = null; input = null; out = null
    }

    private fun write(cmd: Int, a0: Int, a1: Int, data: ByteArray) {
        val bb = ByteBuffer.allocate(24 + data.size).order(ByteOrder.LITTLE_ENDIAN)
        bb.putInt(cmd).putInt(a0).putInt(a1).putInt(data.size)
        bb.putInt(data.fold(0) { acc, b -> acc + (b.toInt() and 0xFF) })
        bb.putInt(cmd.inv())
        bb.put(data)
        out!!.write(bb.array()); out!!.flush()
    }

    private fun read(): Msg {
        val header = ByteArray(24); input!!.readFully(header)
        val bb = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        val cmd = bb.int; val a0 = bb.int; val a1 = bb.int; val len = bb.int
        val data = ByteArray(len); input!!.readFully(data)
        return Msg(cmd, a0, a1, data)
    }

    /** ADB signs the 20-byte token as if it were a SHA-1 digest (PKCS#1 v1.5). */
    private fun sign(token: ByteArray): ByteArray {
        val c = Cipher.getInstance("RSA/ECB/PKCS1Padding")
        c.init(Cipher.ENCRYPT_MODE, keyPair.private as PrivateKey)
        return c.doFinal(SHA1_PREFIX + token)
    }

    /** Android's custom RSA public-key format (mincrypt), base64 + " user@host". */
    private fun publicKeyString(): String {
        val pub = keyPair.public as RSAPublicKey
        val words = 2048 / 32
        val n = pub.modulus
        val r32 = BigInteger.ONE.shiftLeft(32)
        val n0inv = n.mod(r32).modInverse(r32).negate().mod(r32).toInt()
        val rr = BigInteger.ONE.shiftLeft(4096).mod(n)
        val bb = ByteBuffer.allocate(4 + 4 + words * 4 * 2 + 4).order(ByteOrder.LITTLE_ENDIAN)
        bb.putInt(words).putInt(n0inv)
        putLe(bb, n, words); putLe(bb, rr, words)
        bb.putInt(pub.publicExponent.toInt())
        return Base64.encodeToString(bb.array(), Base64.NO_WRAP) + " haier-remote@android"
    }

    private fun putLe(bb: ByteBuffer, v: BigInteger, words: Int) {
        val mask = BigInteger.valueOf(0xFFFFFFFFL)
        var x = v
        repeat(words) { bb.putInt(x.and(mask).toLong().toInt()); x = x.shiftRight(32) }
    }
}
