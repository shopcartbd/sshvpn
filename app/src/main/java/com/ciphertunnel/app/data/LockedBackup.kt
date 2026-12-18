package com.ciphertunnel.app.data

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Password-locked profile file. The payload is encrypted with AES-256-GCM, and the key is derived
 * from the password with PBKDF2. Without the password the file reveals nothing.
 *
 * Layout (text): header line, then base64 salt, iv and ciphertext, one per line.
 */
object LockedBackup {
    const val HEADER = "CIPHER-SHIELD-LOCKED v1"
    private const val ITERATIONS = 200_000
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    const val MIN_PASSWORD_LENGTH = 8

    fun isLocked(content: String): Boolean = content.trimStart().startsWith(HEADER)

    fun encrypt(plain: String, password: String): String {
        require(password.length >= MIN_PASSWORD_LENGTH) {
            "Password must be at least $MIN_PASSWORD_LENGTH characters."
        }
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(password, salt), GCMParameterSpec(128, iv))
        val data = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val encoder = Base64.getEncoder()
        return listOf(
            HEADER,
            encoder.encodeToString(salt),
            encoder.encodeToString(iv),
            encoder.encodeToString(data)
        ).joinToString("\n")
    }

    /** Throws when the password is wrong or the file was changed. */
    fun decrypt(content: String, password: String): String {
        val lines = content.trim().lines()
        require(lines.size == 4 && lines[0] == HEADER) { "Not a locked profile file." }
        val decoder = Base64.getDecoder()
        val salt = decoder.decode(lines[1])
        val iv = decoder.decode(lines[2])
        val data = decoder.decode(lines[3])
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, deriveKey(password, salt), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(data), Charsets.UTF_8)
    }

    private fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, 256)
        try {
            val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            return SecretKeySpec(bytes, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}
