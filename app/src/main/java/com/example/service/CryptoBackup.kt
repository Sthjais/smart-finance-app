package com.example.service

import android.util.Base64
import org.json.JSONObject
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Password-based encrypted backup helper for Smart Family Finance JSON exports.
 * Output envelope: { encrypted, algorithm, exportedAt, salt, iv, ciphertext }.
 */
object CryptoBackup {
    private const val PBKDF2_ROUNDS = 100_000
    private const val AES_KEY_SIZE = 256
    private const val SALT_LEN = 16
    private const val NONCE_LEN = 12
    private const val TAG_BIT_LEN = 128

    fun encryptJson(payload: String, passphrase: String): String {
        require(passphrase.length >= 4) { "Passphrase must be at least 4 characters" }
        val rng = SecureRandom()
        val saltBytes = ByteArray(SALT_LEN).apply(rng::nextBytes)
        val nonceBytes = ByteArray(NONCE_LEN).apply(rng::nextBytes)
        val secretKey = buildAesKey(passphrase, saltBytes)

        val engine = Cipher.getInstance("AES/GCM/NoPadding")
        engine.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(TAG_BIT_LEN, nonceBytes))
        val sealed = engine.doFinal(payload.encodeToByteArray())

        return JSONObject().apply {
            put("encrypted", true)
            put("algorithm", "AES-256-GCM")
            put("exportedAt", System.currentTimeMillis())
            put("salt", encode(saltBytes))
            put("iv", encode(nonceBytes))
            put("ciphertext", encode(sealed))
        }.toString(2)
    }

    fun decryptJson(envelopeJson: String, passphrase: String): String {
        val doc = JSONObject(envelopeJson)
        require(doc.optBoolean("encrypted", false)) { "Backup file is not encrypted" }
        val saltBytes = decode(doc.getString("salt"))
        val nonceBytes = decode(doc.getString("iv"))
        val sealedBytes = decode(doc.getString("ciphertext"))
        val secretKey = buildAesKey(passphrase, saltBytes)

        val engine = Cipher.getInstance("AES/GCM/NoPadding")
        engine.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(TAG_BIT_LEN, nonceBytes))
        return engine.doFinal(sealedBytes).decodeToString()
    }

    private fun buildAesKey(passphrase: String, saltBytes: ByteArray): SecretKey {
        val keySpec = PBEKeySpec(passphrase.toCharArray(), saltBytes, PBKDF2_ROUNDS, AES_KEY_SIZE)
        val derived = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(keySpec).encoded
        return SecretKeySpec(derived, "AES")
    }

    private fun encode(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)
    private fun decode(text: String): ByteArray = Base64.decode(text, Base64.NO_WRAP)
}
