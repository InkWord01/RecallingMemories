package com.recallingmemories.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockPasswordTest {

    private val iterations = 1_000

    @Test
    fun isValidPassword_acceptsOnlyFourToSixDigits() {
        assertTrue(AppLockPassword.isValidPassword("1234"))
        assertTrue(AppLockPassword.isValidPassword("12345"))
        assertTrue(AppLockPassword.isValidPassword("123456"))
        assertFalse(AppLockPassword.isValidPassword("123"))
        assertFalse(AppLockPassword.isValidPassword("1234567"))
        assertFalse(AppLockPassword.isValidPassword("12a4"))
        assertFalse(AppLockPassword.isValidPassword(""))
    }

    @Test
    fun hashAndVerify_roundTrip() {
        val salt = AppLockPassword.generateSalt()
        val hash = AppLockPassword.hash("246810", salt, iterations)
        assertTrue(AppLockPassword.verify("246810", salt.toHex(), hash, iterations))
        assertFalse(AppLockPassword.verify("246811", salt.toHex(), hash, iterations))
    }

    @Test
    fun hash_samePasswordDifferentSalt_isDifferent() {
        val saltA = AppLockPassword.generateSalt()
        val saltB = AppLockPassword.generateSalt()
        val hashA = AppLockPassword.hash("1357", saltA, iterations)
        val hashB = AppLockPassword.hash("1357", saltB, iterations)
        assertNotEquals(hashA, hashB)
        assertTrue(AppLockPassword.verify("1357", saltB.toHex(), hashB, iterations))
    }

    @Test
    fun verify_tamperedHashOrMalformedStorage_fails() {
        val salt = AppLockPassword.generateSalt()
        val hash = AppLockPassword.hash("123456", salt, iterations)
        val tampered = hash.dropLast(1) + if (hash.last() == '0') '1' else '0'
        assertFalse(AppLockPassword.verify("123456", salt.toHex(), tampered, iterations))
        assertFalse(AppLockPassword.verify("123456", "not-hex", hash, iterations))
        assertFalse(AppLockPassword.verify("123456", salt.toHex(), "xyz", iterations))
        assertFalse(AppLockPassword.verify("12a456", salt.toHex(), hash, iterations))
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}