package com.example.util

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Lightweight salted SHA-256 PIN hasher using only standard JDK crypto APIs.
 * Stores credentials as "saltHex:hashHex" and verifies in constant time.
 */
object PinHasher {
    private const val SALT_BYTES = 16
    private const val ITERATIONS = 1000 // Fast on low-end devices while adding work factor

    fun hashPin(pin: String): String {
        val salt = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(salt)
        val digest = computeDigest(salt, pin)
        return "${salt.toHex()}:${digest.toHex()}"
    }

    fun verifyPin(pin: String, storedValue: String?): Boolean {
        if (storedValue.isNullOrBlank()) return false
        val parts = storedValue.split(':')
        if (parts.size != 2) return false
        val salt = parts[0].fromHexOrNull() ?: return false
        val expectedHash = parts[1].fromHexOrNull() ?: return false
        val actualHash = computeDigest(salt, pin)
        return MessageDigest.isEqual(actualHash, expectedHash)
    }

    private fun computeDigest(salt: ByteArray, pin: String): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(salt)
        var current = md.digest(pin.toByteArray(Charsets.UTF_8))
        repeat(ITERATIONS - 1) {
            md.reset()
            md.update(salt)
            current = md.digest(current)
        }
        return current
    }

    private fun ByteArray.toHex(): String {
        val hexChars = CharArray(size * 2)
        val digits = "0123456789abcdef"
        for (i in indices) {
            val v = this[i].toInt() and 0xFF
            hexChars[i * 2] = digits[v ushr 4]
            hexChars[i * 2 + 1] = digits[v and 0x0F]
        }
        return String(hexChars)
    }

    private fun String.fromHexOrNull(): ByteArray? {
        if (length % 2 != 0) return null
        return try {
            ByteArray(length / 2) { index ->
                val high = Character.digit(this[index * 2], 16)
                val low = Character.digit(this[index * 2 + 1], 16)
                if (high == -1 || low == -1) return null
                ((high shl 4) + low).toByte()
            }
        } catch (_: Exception) {
            null
        }
    }
}
