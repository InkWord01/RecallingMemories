package com.recallingmemories.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class AutoBackupPolicyTest {

    @Test
    fun buildFileName_usesAsciiTimestampAndIsRecognized() {
        val timestamp = java.time.Instant.parse("2026-12-20T03:04:05Z").toEpochMilli()
        val name = AutoBackupPolicy.buildFileName(timestamp, ZoneOffset.UTC)
        assertEquals("RecallingMemories_auto_20261220_030405.zip", name)
        assertTrue(AutoBackupPolicy.isAutoBackupName(name))
    }

    @Test
    fun isAutoBackupName_rejectsManualAndMalformedFiles() {
        assertFalse(AutoBackupPolicy.isAutoBackupName("拾忆备份_20261220_030405_加密.zip"))
        assertFalse(AutoBackupPolicy.isAutoBackupName("RecallingMemories_auto_20261220.zip"))
        assertFalse(AutoBackupPolicy.isAutoBackupName("RecallingMemories_auto_20261220_030405_加密.zip"))
        assertFalse(AutoBackupPolicy.isAutoBackupName("notes.txt"))
    }

    @Test
    fun obsoleteNames_keepsNewestSevenAndIgnoresOtherFiles() {
        val names = (1..10).map { day ->
            AutoBackupPolicy.buildFileName(
                java.time.Instant.parse("2026-12-%02dT03:00:00Z".format(day)).toEpochMilli(),
                ZoneOffset.UTC
            )
        } + listOf("user-note.txt", "RecallingMemories_auto_manual.zip")
        val obsolete = AutoBackupPolicy.obsoleteNames(names)
        assertEquals(
            listOf(
                "RecallingMemories_auto_20261203_030000.zip",
                "RecallingMemories_auto_20261202_030000.zip",
                "RecallingMemories_auto_20261201_030000.zip"
            ),
            obsolete
        )
        assertFalse(obsolete.any { it == "user-note.txt" })
    }

    @Test
    fun obsoleteNames_handlesFewerThanKeepCountAndMinimumOne() {
        val a = "RecallingMemories_auto_20261201_030000.zip"
        val b = "RecallingMemories_auto_20261202_030000.zip"
        assertEquals(emptyList<String>(), AutoBackupPolicy.obsoleteNames(listOf(a, b)))
        assertEquals(listOf(a), AutoBackupPolicy.obsoleteNames(listOf(a, b), keepCount = 1))
        assertEquals(listOf(a), AutoBackupPolicy.obsoleteNames(listOf(a, b), keepCount = 0))
    }
}