package com.recallingmemories.service

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class BackupCryptoTest {

    private val password = "123456".toCharArray()
    private val iterations = 10_000

    private fun encrypt(plain: ByteArray, pass: CharArray = password): ByteArray {
        val out = ByteArrayOutputStream()
        BackupCrypto.encrypt(ByteArrayInputStream(plain), out, pass, iterations)
        return out.toByteArray()
    }

    private fun decrypt(encrypted: ByteArray, pass: CharArray = password): ByteArray {
        val out = ByteArrayOutputStream()
        BackupCrypto.decrypt(ByteArrayInputStream(encrypted), out, pass)
        return out.toByteArray()
    }

    @Test
    fun encryptAndDecrypt_roundTrip() {
        val plain = ByteArray(200_000) { (it % 251).toByte() }
        val encrypted = encrypt(plain)

        assertTrue(encrypted.size > plain.size)
        assertTrue(encrypted.copyOfRange(0, 8).contentEquals("RMENC001".toByteArray(Charsets.US_ASCII)))
        assertTrue(BackupCrypto.looksEncrypted(ByteArrayInputStream(encrypted)))
        assertArrayEquals(plain, decrypt(encrypted))
    }

    @Test
    fun encryptAndDecrypt_emptyPayload() {
        val encrypted = encrypt(ByteArray(0))
        assertArrayEquals(ByteArray(0), decrypt(encrypted))
    }

    @Test
    fun decrypt_wrongPassword_fails() {
        val encrypted = encrypt("secret memory".toByteArray())
        var failed = false
        try {
            decrypt(encrypted, "654321".toCharArray())
        } catch (_: BackupCryptoException) {
            failed = true
        }
        assertTrue(failed)
    }

    @Test
    fun decrypt_tamperedCiphertext_fails() {
        val encrypted = encrypt("secret memory".toByteArray())
        encrypted[encrypted.lastIndex] = (encrypted.last().toInt() xor 0xFF).toByte()
        var failed = false
        try {
            decrypt(encrypted)
        } catch (_: BackupCryptoException) {
            failed = true
        }
        assertTrue(failed)
    }

    @Test
    fun decrypt_tamperedHeader_fails() {
        val encrypted = encrypt("secret memory".toByteArray())
        // 修改格式版本号，应被拒绝
        encrypted[11] = 2
        var failed = false
        try {
            decrypt(encrypted)
        } catch (_: BackupCryptoException) {
            failed = true
        }
        assertTrue(failed)
    }

    @Test
    fun decrypt_truncatedFile_fails() {
        val encrypted = encrypt("secret memory".toByteArray())
        var failed = false
        try {
            decrypt(encrypted.copyOfRange(0, 20))
        } catch (_: BackupCryptoException) {
            failed = true
        }
        assertTrue(failed)
    }

    @Test
    fun looksEncrypted_plainZipAndText_false() {
        assertFalse(BackupCrypto.looksEncrypted(ByteArrayInputStream("PK\u0003\u0004zip".toByteArray())))
        assertFalse(BackupCrypto.looksEncrypted(ByteArrayInputStream("hello".toByteArray())))
        assertFalse(BackupCrypto.looksEncrypted(ByteArrayInputStream(ByteArray(0))))
    }
}