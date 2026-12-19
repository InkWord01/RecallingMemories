package com.recallingmemories.service

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * 应用锁密码哈希工具（纯 JVM，可在本地单元测试中验证）。
 * 仅接受 4～6 位数字密码，使用 PBKDF2-HmacSHA256 + 随机盐存储哈希，不保存明文。
 */
object AppLockPassword {
    const val MIN_LENGTH = 4
    const val MAX_LENGTH = 6
    const val DEFAULT_ITERATIONS = 100_000
    private const val SALT_BYTES = 16

    fun isValidPassword(password: String): Boolean =
        password.length in MIN_LENGTH..MAX_LENGTH && password.all { it in '0'..'9' }

    fun generateSalt(): ByteArray = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }

    fun hash(password: String, salt: ByteArray, iterations: Int = DEFAULT_ITERATIONS): String {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, 256)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            factory.generateSecret(spec).encoded.toHex()
        } finally {
            spec.clearPassword()
        }
    }

    fun verify(
        password: String,
        saltHex: String,
        expectedHashHex: String,
        iterations: Int
    ): Boolean {
        if (!isValidPassword(password)) return false
        val salt = saltHex.hexToBytesOrNull() ?: return false
        val expected = expectedHashHex.hexToBytesOrNull() ?: return false
        val actual = hash(password, salt, iterations).hexToBytesOrNull() ?: return false
        return MessageDigest.isEqual(actual, expected)
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun String.hexToBytesOrNull(): ByteArray? {
        if (isEmpty() || length % 2 != 0) return null
        val out = ByteArray(length / 2)
        for (i in out.indices) {
            val high = Character.digit(this[i * 2], 16)
            val low = Character.digit(this[i * 2 + 1], 16)
            if (high < 0 || low < 0) return null
            out[i] = ((high shl 4) or low).toByte()
        }
        return out
    }
}