package com.example.data.security

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Cryptographic password hashing helper using PBKDF2WithHmacSHA256 with per-user 16-byte random salt.
 * Never stores or compares plaintext passwords.
 */
object PasswordHasher {
    private const val ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private val secureRandom = SecureRandom()

    data class HashedPassword(
        val hashBase64: String,
        val saltBase64: String
    )

    fun hashPassword(password: CharArray): HashedPassword {
        val salt = ByteArray(SALT_BYTES)
        secureRandom.nextBytes(salt)
        val derived = deriveKey(password, salt)
        return HashedPassword(
            hashBase64 = Base64.encodeToString(derived, Base64.NO_WRAP),
            saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        )
    }

    fun hashPassword(password: String): HashedPassword {
        val chars = password.toCharArray()
        return try {
            hashPassword(chars)
        } finally {
            chars.fill('\u0000')
        }
    }

    fun verifyPassword(password: String, expectedHashBase64: String, saltBase64: String): Boolean {
        if (password.isEmpty() || expectedHashBase64.isBlank() || saltBase64.isBlank()) return false
        val chars = password.toCharArray()
        return try {
            val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
            val expected = Base64.decode(expectedHashBase64, Base64.NO_WRAP)
            val actual = deriveKey(chars, salt)
            MessageDigest.isEqual(actual, expected)
        } catch (_: Exception) {
            false
        } finally {
            chars.fill('\u0000')
        }
    }

    private fun deriveKey(password: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password, salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            factory.generateSecret(spec).encoded
        } catch (_: Exception) {
            // Fallback for older JVM test providers if PBKDF2WithHmacSHA256 is unavailable
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
