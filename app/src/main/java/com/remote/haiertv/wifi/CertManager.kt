package com.remote.haiertv.wifi

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import java.util.Calendar
import javax.net.ssl.KeyManager
import javax.net.ssl.X509KeyManager
import java.net.Socket
import java.security.Principal
import java.security.PrivateKey
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager
import javax.security.auth.x500.X500Principal
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Generates (once) and stores the client RSA-2048 key + self-signed certificate in the Android Keystore.
 * The private key never leaves the secure hardware. The same identity is reused for every TV,
 * so a TV paired once stays paired.
 */
@Singleton
class CertManager @Inject constructor() {
    private val alias = "atvremote_client"
    private val ks: KeyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    @Synchronized
    fun ensureCertificate() {
        if (ks.containsAlias(alias)) return
        val start = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val end = Calendar.getInstance().apply { add(Calendar.YEAR, 10) }
        val spec = KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_DECRYPT)
            .setKeySize(2048)
            .setCertificateSubject(X500Principal("CN=atvremote/haier, O=HaierTVRemote, C=US"))
            .setCertificateSerialNumber(BigInteger.valueOf(SecureRandom().nextLong() and Long.MAX_VALUE))
            .setCertificateNotBefore(start.time)
            .setCertificateNotAfter(end.time)
            .setDigests(KeyProperties.DIGEST_NONE, KeyProperties.DIGEST_SHA1, KeyProperties.DIGEST_SHA256,
                KeyProperties.DIGEST_SHA384, KeyProperties.DIGEST_SHA512)
            .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1, KeyProperties.SIGNATURE_PADDING_RSA_PSS)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE, KeyProperties.ENCRYPTION_PADDING_RSA_PKCS1)
            .setUserAuthenticationRequired(false)
            .build()
        KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA, "AndroidKeyStore").apply {
            initialize(spec)
            generateKeyPair()
        }
    }

    fun clientCertificate(): X509Certificate {
        ensureCertificate()
        return ks.getCertificate(alias) as X509Certificate
    }

    fun clientPublicKey(): RSAPublicKey = clientCertificate().publicKey as RSAPublicKey

    /** TLS socket factory presenting our client certificate and accepting the TV's self-signed one. */
    fun socketFactory(): SSLSocketFactory {
        ensureCertificate()
        val cert = ks.getCertificate(alias) as X509Certificate
        val key = ks.getKey(alias, null) as PrivateKey
        val km = object : X509KeyManager {
            override fun getClientAliases(keyType: String?, issuers: Array<out Principal>?) = arrayOf(alias)
            override fun chooseClientAlias(keyType: Array<out String>?, issuers: Array<out Principal>?, socket: Socket?) = alias
            override fun getServerAliases(keyType: String?, issuers: Array<out Principal>?): Array<String>? = null
            override fun chooseServerAlias(keyType: String?, issuers: Array<out Principal>?, socket: Socket?): String? = null
            override fun getCertificateChain(a: String?) = arrayOf(cert)
            override fun getPrivateKey(a: String?) = key
        }
        val trustAll = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {}
            override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {}
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        val ctx = SSLContext.getInstance("TLS")
        ctx.init(arrayOf<KeyManager>(km), arrayOf<TrustManager>(trustAll), SecureRandom())
        return ctx.socketFactory
    }

    fun reset() { if (ks.containsAlias(alias)) ks.deleteEntry(alias) }
}
