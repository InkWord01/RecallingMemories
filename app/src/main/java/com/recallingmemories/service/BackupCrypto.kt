package com.recallingmemories.service

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** 加密备份口令错误或文件损坏时抛出。 */
class BackupCryptoException(message: String, cause: Throwable? = null) : IOException(message, cause)

/**
 * 加密备份文件格式（纯 JVM，可在本地单元测试中验证）：
 *
 * [magic 8B "RMENC001"] [version 4B] [PBKDF2 iterations 4B] [salt 16B] [GCM iv 12B] [AES-256-GCM 密文 + 16B tag]
 *
 * 整个文件头作为 AAD 参与 GCM 认证，修改文件头或密文都会导致解密失败。
 */
object BackupCrypto {
    const val MAGIC = "RMENC001"
    const val FORMAT_VERSION = 1
    const val DEFAULT_ITERATIONS = 120_000

    private const val MIN_ITERATIONS = 10_000
    private const val MAX_ITERATIONS = 1_000_000
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val HEADER_BYTES = 8 + 4 + 4 + SALT_BYTES + IV_BYTES
    private const val TAG_BITS = 128
    private const val BUFFER_SIZE = 64 * 1024
    private val MAGIC_BYTES = MAGIC.toByteArray(Charsets.US_ASCII)

    /** 读取流开头判断是否为加密备份；会消费输入流，调用方需自行关闭/重新打开。 */
    fun looksEncrypted(input: InputStream): Boolean {
        val prefix = ByteArray(MAGIC_BYTES.size)
        var offset = 0
        while (offset < prefix.size) {
            val read = try {
                input.read(prefix, offset, prefix.size - offset)
            } catch (_: IOException) {
                return false
            }
            if (read < 0) return false
            offset += read
        }
        return prefix.contentEquals(MAGIC_BYTES)
    }

    fun encrypt(
        plainInput: InputStream,
        encryptedOutput: OutputStream,
        password: CharArray,
        iterations: Int = DEFAULT_ITERATIONS
    ) {
        require(password.isNotEmpty()) { "口令不能为空" }
        require(iterations in MIN_ITERATIONS..MAX_ITERATIONS) { "迭代次数不合法" }
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { SecureRandom().nextBytes(it) }
        val header = buildHeader(iterations, salt, iv)
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.ENCRYPT_MODE,
                deriveKey(password, salt, iterations),
                GCMParameterSpec(TAG_BITS, iv)
            )
            cipher.updateAAD(header)
            encryptedOutput.write(header)
            val buffer = ByteArray(BUFFER_SIZE)
            while (true) {
                val read = plainInput.read(buffer)
                if (read < 0) break
                if (read == 0) continue
                val chunk = cipher.update(buffer, 0, read)
                if (chunk != null && chunk.isNotEmpty()) encryptedOutput.write(chunk)
            }
            val tail = cipher.doFinal()
            if (tail.isNotEmpty()) encryptedOutput.write(tail)
            encryptedOutput.flush()
        } catch (e: GeneralSecurityException) {
            throw BackupCryptoException("加密备份失败", e)
        }
    }

    fun decrypt(encryptedInput: InputStream, plainOutput: OutputStream, password: CharArray) {
        val header = readExactly(encryptedInput, HEADER_BYTES)
        val buffer = ByteBuffer.wrap(header)
        val magic = ByteArray(MAGIC_BYTES.size)
        buffer.get(magic)
        if (!magic.contentEquals(MAGIC_BYTES)) {
            throw BackupCryptoException("不是受支持的加密备份文件")
        }
        val version = buffer.int
        if (version != FORMAT_VERSION) {
            throw BackupCryptoException("暂不支持该备份加密版本")
        }
        val iterations = buffer.int
        if (iterations !in MIN_ITERATIONS..MAX_ITERATIONS) {
            throw BackupCryptoException("备份文件头无效")
        }
        val salt = ByteArray(SALT_BYTES).also { buffer.get(it) }
        val iv = ByteArray(IV_BYTES).also { buffer.get(it) }
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                deriveKey(password, salt, iterations),
                GCMParameterSpec(TAG_BITS, iv)
            )
            cipher.updateAAD(header)
            val buf = ByteArray(BUFFER_SIZE)
            while (true) {
                val read = encryptedInput.read(buf)
                if (read < 0) break
                if (read == 0) continue
                val chunk = cipher.update(buf, 0, read)
                if (chunk != null && chunk.isNotEmpty()) plainOutput.write(chunk)
            }
            val tail = cipher.doFinal()
            if (tail.isNotEmpty()) plainOutput.write(tail)
            plainOutput.flush()
        } catch (e: GeneralSecurityException) {
            throw BackupCryptoException("口令不正确或备份已损坏", e)
        }
    }

    private fun buildHeader(iterations: Int, salt: ByteArray, iv: ByteArray): ByteArray {
        val buffer = ByteBuffer.allocate(HEADER_BYTES)
        buffer.put(MAGIC_BYTES)
        buffer.putInt(FORMAT_VERSION)
        buffer.putInt(iterations)
        buffer.put(salt)
        buffer.put(iv)
        return buffer.array()
    }

    private fun deriveKey(password: CharArray, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, iterations, 256)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    private fun readExactly(input: InputStream, count: Int): ByteArray {
        val out = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val read = try {
                input.read(out, offset, count - offset)
            } catch (e: IOException) {
                throw BackupCryptoException("无法读取备份文件", e)
            }
            if (read < 0) throw BackupCryptoException("备份文件不完整或已损坏")
            offset += read
        }
        return out
    }
}