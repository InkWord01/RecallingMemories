package com.recallingmemories.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class StoragePolicyTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun formatBytes_handlesUnitsAndRounding() {
        assertEquals("0 B", StoragePolicy.formatBytes(0))
        assertEquals("0 B", StoragePolicy.formatBytes(-10))
        assertEquals("1023 B", StoragePolicy.formatBytes(1023))
        assertEquals("1.0 KB", StoragePolicy.formatBytes(1024))
        assertEquals("1.5 KB", StoragePolicy.formatBytes(1536))
        assertEquals("2.0 MB", StoragePolicy.formatBytes(2L * 1024 * 1024))
        assertEquals("1.0 GB", StoragePolicy.formatBytes(1024L * 1024 * 1024))
        assertEquals("120 KB", StoragePolicy.formatBytes(120L * 1024))
    }

    @Test
    fun breakdown_totalSumsAllCategories() {
        val breakdown = StorageBreakdown(
            attachmentsBytes = 100,
            thumbnailsBytes = 20,
            exportsBytes = 30,
            cacheBytes = 40,
            otherBytes = 10
        )
        assertEquals(200L, breakdown.totalBytes)
    }

    @Test
    fun sizeOf_countsFilesRecursivelyAndMissingReturnsZero() {
        val root = tempFolder.newFolder("root")
        val nested = File(root, "nested").apply { mkdirs() }
        File(root, "a.bin").writeBytes(ByteArray(100))
        File(nested, "b.bin").writeBytes(ByteArray(50))
        assertEquals(150L, StoragePolicy.sizeOf(root))
        assertEquals(0L, StoragePolicy.sizeOf(File(root, "missing")))
        assertEquals(0L, StoragePolicy.sizeOf(null))
    }

    @Test
    fun clearDirectoryContents_removesFilesButKeepsDirectory() {
        val dir = tempFolder.newFolder("exports")
        val nested = File(dir, "nested").apply { mkdirs() }
        File(dir, "a.txt").writeBytes(ByteArray(64))
        File(nested, "b.txt").writeBytes(ByteArray(36))
        val freed = StoragePolicy.clearDirectoryContents(dir)
        assertEquals(100L, freed)
        assertTrue(dir.exists())
        assertEquals(0, dir.listFiles()?.size ?: 0)
        assertEquals(0L, StoragePolicy.clearDirectoryContents(File(dir, "missing")))
    }

    @Test
    fun clearDirectoryContents_refusesFileArgument() {
        val file = tempFolder.newFile("single.txt")
        file.writeBytes(ByteArray(10))
        assertEquals(0L, StoragePolicy.clearDirectoryContents(file))
        assertTrue(file.exists())
        assertFalse(file.isDirectory)
    }
}