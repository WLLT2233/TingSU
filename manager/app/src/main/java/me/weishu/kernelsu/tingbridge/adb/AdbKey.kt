package me.weishu.kernelsu.tingbridge.adb

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import android.util.Base64
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.math.BigInteger
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.Principal
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import java.util.Date
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLEngine
import javax.net.ssl.X509ExtendedKeyManager
import javax.net.ssl.X509TrustManager

internal class AdbKey(context: Context) {
    private val alias = "tingbridge.adb"
    private val credential = synchronized(AdbKey::class.java) { loadCredential(context) }

    private val certificate = credential.certificate as X509Certificate
    val adbPublicKey = (certificate.publicKey as RSAPublicKey).adbEncoded("TingBridge")

    val sslContext: SSLContext = SSLContext.getInstance("TLSv1.3").apply {
        val clientKey = object : X509ExtendedKeyManager() {
            override fun chooseClientAlias(
                keyTypes: Array<out String>,
                issuers: Array<out Principal>?,
                socket: Socket?,
            ): String? = alias.takeIf { "RSA" in keyTypes }

            override fun chooseEngineClientAlias(
                keyTypes: Array<out String>,
                issuers: Array<out Principal>?,
                engine: SSLEngine?,
            ): String? = alias.takeIf { "RSA" in keyTypes }

            override fun getClientAliases(keyType: String?, issuers: Array<out Principal>?): Array<String>? =
                if (keyType == "RSA") arrayOf(alias) else null

            override fun getServerAliases(keyType: String?, issuers: Array<out Principal>?) = null

            override fun chooseServerAlias(keyType: String?, issuers: Array<out Principal>?, socket: Socket?) = null

            override fun getCertificateChain(requested: String?): Array<X509Certificate>? =
                if (requested == alias) arrayOf(certificate) else null

            override fun getPrivateKey(requested: String?): PrivateKey? =
                if (requested == alias) credential.privateKey else null
        }
        // Both connections are loopback only. Pairing authenticates adbd through
        // Android's six-digit code and SPAKE2; adbd authorizes this private key.
        val localAdb = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<X509Certificate>?, authType: String?) = Unit
            override fun checkServerTrusted(chain: Array<X509Certificate>?, authType: String?) = Unit
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        init(arrayOf(clientKey), arrayOf(localAdb), null)
    }

    private fun loadCredential(context: Context): KeyStore.PrivateKeyEntry {
        val encryptionKey = wrappingKey()
        val storage = AtomicFile(File(context.noBackupFilesDir, "tingbridge-adb.key"))
        val saved = try {
            storage.readFully()
        } catch (_: FileNotFoundException) {
            null
        }
        val pkcs12 = KeyStore.getInstance("PKCS12")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val password = CharArray(0)
        if (saved != null) {
            require(saved.size > NONCE_BYTES + 16) { "Invalid TingBridge ADB credential" }
            cipher.init(Cipher.DECRYPT_MODE, encryptionKey, GCMParameterSpec(128, saved, 0, NONCE_BYTES))
            val decoded = cipher.doFinal(saved, NONCE_BYTES, saved.size - NONCE_BYTES)
            try {
                pkcs12.load(ByteArrayInputStream(decoded), password)
                return pkcs12.getEntry(alias, KeyStore.PasswordProtection(password)) as KeyStore.PrivateKeyEntry
            } finally {
                decoded.fill(0)
            }
        }

        // A software RSA key can answer Conscrypt's TLS 1.3 signatures on devices
        // whose KeyMint restricts those operations. The file stays encrypted at rest.
        val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val subject = X500Name("CN=TingBridge")
        val certificate = JcaX509CertificateConverter().getCertificate(
            JcaX509v3CertificateBuilder(
                subject, BigInteger(127, SecureRandom()).setBit(0),
                Date(0), Date(2_461_449_600_000L), subject, pair.public,
            ).build(JcaContentSignerBuilder("SHA256withRSA").build(pair.private)),
        )
        val entry = KeyStore.PrivateKeyEntry(pair.private, arrayOf(certificate))
        pkcs12.load(null, password)
        pkcs12.setEntry(alias, entry, KeyStore.PasswordProtection(password))
        val encoded = ByteArrayOutputStream().apply { pkcs12.store(this, password) }.toByteArray()
        cipher.init(Cipher.ENCRYPT_MODE, encryptionKey)
        val sealed = try {
            check(cipher.iv.size == NONCE_BYTES)
            cipher.iv + cipher.doFinal(encoded)
        } finally {
            encoded.fill(0)
        }
        val stream = storage.startWrite()
        try {
            stream.write(sealed)
            storage.finishWrite(stream)
        } catch (e: Exception) {
            storage.failWrite(stream)
            throw e
        }
        return entry
    }

    private fun wrappingKey(): SecretKey {
        val keyAlias = "$alias.wrap"
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(keyAlias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(
                KeyGenParameterSpec.Builder(keyAlias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setKeySize(256)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build(),
            )
        }.generateKey()
    }

    private companion object {
        const val NONCE_BYTES = 12
    }
}

const val ANDROID_PUBKEY_MODULUS_SIZE = 2048 / 8
const val ANDROID_PUBKEY_MODULUS_SIZE_WORDS = ANDROID_PUBKEY_MODULUS_SIZE / 4
const val RSAPublicKey_Size = 524

private fun BigInteger.toAdbEncoded(): IntArray {
    // little-endian integer with padding zeros in the end

    val endcoded = IntArray(ANDROID_PUBKEY_MODULUS_SIZE_WORDS)
    val r32 = BigInteger.ZERO.setBit(32)

    var tmp = this.add(BigInteger.ZERO)
    for (i in 0 until ANDROID_PUBKEY_MODULUS_SIZE_WORDS) {
        val out = tmp.divideAndRemainder(r32)
        tmp = out[0]
        endcoded[i] = out[1].toInt()
    }
    return endcoded
}

private fun RSAPublicKey.adbEncoded(name: String): ByteArray {
    // https://cs.android.com/android/platform/superproject/+/android-10.0.0_r30:system/core/libcrypto_utils/android_pubkey.c

    /*
    typedef struct RSAPublicKey {
        uint32_t modulus_size_words; // ANDROID_PUBKEY_MODULUS_SIZE
        uint32_t n0inv; // n0inv = -1 / N[0] mod 2^32
        uint8_t modulus[ANDROID_PUBKEY_MODULUS_SIZE];
        uint8_t rr[ANDROID_PUBKEY_MODULUS_SIZE]; // rr = (2^(rsa_size)) ^ 2 mod N
        uint32_t exponent;
    } RSAPublicKey;
    */

    val r32 = BigInteger.ZERO.setBit(32)
    val n0inv = modulus.remainder(r32).modInverse(r32).negate()
    val r = BigInteger.ZERO.setBit(ANDROID_PUBKEY_MODULUS_SIZE * 8)
    val rr = r.modPow(BigInteger.valueOf(2), modulus)

    val buffer = ByteBuffer.allocate(RSAPublicKey_Size).order(ByteOrder.LITTLE_ENDIAN)
    buffer.putInt(ANDROID_PUBKEY_MODULUS_SIZE_WORDS)
    buffer.putInt(n0inv.toInt())
    modulus.toAdbEncoded().forEach { buffer.putInt(it) }
    rr.toAdbEncoded().forEach { buffer.putInt(it) }
    buffer.putInt(publicExponent.toInt())

    val base64Bytes = Base64.encode(buffer.array(), Base64.NO_WRAP)
    val nameBytes = " $name\u0000".toByteArray()
    val bytes = ByteArray(base64Bytes.size + nameBytes.size)
    base64Bytes.copyInto(bytes)
    nameBytes.copyInto(bytes, base64Bytes.size)
    return bytes
}
