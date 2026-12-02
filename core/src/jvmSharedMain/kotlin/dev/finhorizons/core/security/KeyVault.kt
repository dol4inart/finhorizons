package dev.finhorizons.core.security

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object KeyVault {
    private const val ITERATIONS = 50_000
    private const val SALT_LEN = 16
    private const val IV_LEN = 12

    fun newKey(): ByteArray = ByteArray(32).also { SecureRandom().nextBytes(it) }

    private fun derive(secret: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(secret.toCharArray(), salt, ITERATIONS, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return factory.generateSecret(spec).encoded
    }

    fun wrap(key: ByteArray, secret: String): String {
        val salt = ByteArray(SALT_LEN).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(derive(secret, salt), "AES"), GCMParameterSpec(128, iv))
        val ct = cipher.doFinal(key)
        val b64 = Base64.getEncoder()
        return b64.encodeToString(salt) + "$" + b64.encodeToString(iv) + "$" + b64.encodeToString(ct)
    }

    fun unwrap(blob: String, secret: String): ByteArray? {
        val parts = blob.split("$")
        if (parts.size != 3) return null
        val b64 = Base64.getDecoder()
        return try {
            val salt = b64.decode(parts[0])
            val iv = b64.decode(parts[1])
            val ct = b64.decode(parts[2])
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(derive(secret, salt), "AES"), GCMParameterSpec(128, iv))
            cipher.doFinal(ct)
        } catch (e: Exception) {
            null
        }
    }
}
