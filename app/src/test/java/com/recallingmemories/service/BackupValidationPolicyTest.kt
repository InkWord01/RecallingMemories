package com.recallingmemories.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BackupValidationPolicyTest {

    @Test
    fun resolveSafeTargetAllowsNormalEntries() {
        val root = File("/tmp/restore_staging")
        val target = BackupValidationPolicy.resolveSafeTarget(root, "db/recalling_memories.db")
        assertNotNull(target)
        assertEquals(
            File(root, "db/recalling_memories.db").canonicalPath,
            target!!.canonicalPath
        )
        assertNotNull(BackupValidationPolicy.resolveSafeTarget(root, "Attachments/photo.jpg"))
    }

    @Test
    fun resolveSafeTargetRejectsTraversalAndAbsoluteEscapes() {
        val root = File("/tmp/restore_staging")
        assertNull(BackupValidationPolicy.resolveSafeTarget(root, "../evil.txt"))
        assertNull(BackupValidationPolicy.resolveSafeTarget(root, "db/../../evil.txt"))
        assertNull(BackupValidationPolicy.resolveSafeTarget(root, "/etc/passwd"))
        assertNull(BackupValidationPolicy.resolveSafeTarget(root, "   "))
    }

    @Test
    fun sizeLimitRejectsOversizedEntryOrTotal() {
        assertFalse(BackupValidationPolicy.exceedsSizeLimit(1024, 1024))
        assertTrue(
            BackupValidationPolicy.exceedsSizeLimit(
                BackupValidationPolicy.MAX_ENTRY_BYTES + 1,
                1024
            )
        )
        assertTrue(
            BackupValidationPolicy.exceedsSizeLimit(
                1024,
                BackupValidationPolicy.MAX_TOTAL_BYTES + 1
            )
        )
    }

    @Test
    fun checksumAndSqliteHeaderValidation() {
        assertTrue(BackupValidationPolicy.checksumMatches("", "abc"))
        assertTrue(BackupValidationPolicy.checksumMatches("ABCDEF", "abcdef"))
        assertFalse(BackupValidationPolicy.checksumMatches("abcdef", "123456"))

        val header = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)
        assertTrue(BackupValidationPolicy.hasValidSqliteHeader(header))
        assertFalse(BackupValidationPolicy.hasValidSqliteHeader("not a database".toByteArray()))
        assertFalse(BackupValidationPolicy.hasValidSqliteHeader(ByteArray(4)))
    }
}
