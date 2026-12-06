package com.remote.haiertv.wifi

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.math.BigInteger
import java.net.InetSocketAddress
import java.security.MessageDigest
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import javax.inject.Inject
import javax.net.ssl.SSLSocket

class PairingException(msg: String) : Exception(msg)

/**
 * Android TV Remote protocol v2 — pairing ("polo") over TLS port 6467.
 *
 * 1. PairingRequest  -> PairingRequestAck
 * 2. Options (input: HEXADECIMAL, 6 symbols, role INPUT) -> Options
 * 3. Configuration -> ConfigurationAck   (TV now shows a 6-character hex code)
 * 4. Secret = SHA-256(clientMod, clientExp, serverMod, serverExp, codeBytes[1..2]) -> SecretAck
 *    The first code byte must equal hash[0] — that is how we verify the user typed the right code.
 */
class PairingClient @Inject constructor(private val certs: CertManager) {
    private var socket: SSLSocket? = null
    private var input: InputStream? = null
    private var output: OutputStream? = null

    private object F { // OuterMessage fields
        const val VERSION = 1; const val STATUS = 2
        const val PAIRING_REQUEST = 10; const val PAIRING_REQUEST_ACK = 11
        const val OPTIONS = 20; const val CONFIGURATION = 30; const val CONFIGURATION_ACK = 31
        const val SECRET = 40; const val SECRET_ACK = 41
    }
    private val statusOk = 200
    private val encodingHex = 3
    private val roleInput = 1

    /** Opens the pairing channel; after this returns the TV is displaying the code. */
    suspend fun start(host: String, clientName: String) = withContext(Dispatchers.IO) {
        close()
        val s = certs.socketFactory().createSocket() as SSLSocket
        s.connect(InetSocketAddress(host, 6467), 7000)
        s.soTimeout = 15000
        s.startHandshake()
        socket = s; input = s.inputStream; output = s.outputStream

        send { msg(F.PAIRING_REQUEST) { string(1, "atvremote"); string(2, clientName) } }
        expect(F.PAIRING_REQUEST_ACK)

        send {
            msg(F.OPTIONS) {
                msg(1) { int(1, encodingHex); int(2, 6) }  // input_encodings
                int(3, roleInput)                          // preferred_role
            }
        }
        expect(F.OPTIONS)

        send {
            msg(F.CONFIGURATION) {
                msg(1) { int(1, encodingHex); int(2, 6) }
                int(2, roleInput)
            }
        }
        expect(F.CONFIGURATION_ACK)
        s.soTimeout = 0
    }

    /** Sends the code shown on the TV. Returns normally on success. */
    suspend fun finish(code: String) = withContext(Dispatchers.IO) {
        val s = socket ?: throw PairingException("Pairing session not started")
        val clean = code.trim().uppercase()
        if (!clean.matches(Regex("[0-9A-F]{6}"))) throw PairingException("Code must be 6 characters (0-9, A-F)")
        val codeBytes = clean.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

        val client = certs.clientPublicKey()
        val server = (s.session.peerCertificates.first() as X509Certificate).publicKey as RSAPublicKey

        val md = MessageDigest.getInstance("SHA-256")
        md.update(unsigned(client.modulus)); md.update(unsigned(client.publicExponent))
        md.update(unsigned(server.modulus)); md.update(unsigned(server.publicExponent))
        md.update(codeBytes, 1, 2)
        val hash = md.digest()
        if (hash[0] != codeBytes[0]) throw PairingException("Wrong code — check the code on the TV and try again")

        s.soTimeout = 15000
        send { msg(F.SECRET) { bytes(1, hash) } }
        expect(F.SECRET_ACK)
        close()
    }

    fun close() {
        runCatching { socket?.close() }
        socket = null; input = null; output = null
    }

    /** Big-endian bytes without the sign byte (matches the reference implementation's hex conversion). */
    private fun unsigned(v: BigInteger): ByteArray {
        val b = v.toByteArray()
        return if (b.size > 1 && b[0] == 0.toByte()) b.copyOfRange(1, b.size) else b
    }

    private fun send(block: ProtoWriter.() -> Unit) {
        val msg = ProtoWriter.build { int(F.VERSION, 2); int(F.STATUS, statusOk); block() }
        ProtoWriter.writeDelimited(output!!, msg)
    }

    private fun expect(field: Int): ProtoMessage {
        val m = ProtoMessage(ProtoWriter.readDelimited(input!!))
        val status = m.int(F.STATUS, statusOk)
        if (status != statusOk) {
            close()
            throw PairingException(
                when (status) {
                    402 -> "Pairing failed: wrong code"
                    401 -> "Pairing failed: TV rejected the configuration"
                    else -> "Pairing failed (TV status $status)"
                }
            )
        }
        if (!m.has(field)) throw PairingException("Pairing failed: unexpected reply from TV")
        return m
    }
}
