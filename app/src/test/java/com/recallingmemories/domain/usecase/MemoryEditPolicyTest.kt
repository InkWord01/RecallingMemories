package com.recallingmemories.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryEditPolicyTest {

    @Test
    fun removeReturnsPathOnlyWhenPendingListContainsIt() {
        val paths = listOf("a.jpg", "b.jpg")
        assertEquals("a.jpg", MemoryEditPolicy.pathToDeleteOnRemove(paths, "a.jpg"))
        assertNull(MemoryEditPolicy.pathToDeleteOnRemove(paths, "saved.jpg"))
        assertNull(MemoryEditPolicy.pathToDeleteOnRemove(paths, ""))
    }

    @Test
    fun discardDeletesAllPendingPathsDeduplicatedAndNonBlank() {
        assertEquals(
            listOf("a.jpg", "b.jpg"),
            MemoryEditPolicy.pathsToDeleteOnDiscard(listOf("a.jpg", "", "b.jpg", "a.jpg", "  "))
        )
        assertTrue(MemoryEditPolicy.pathsToDeleteOnDiscard(emptyList()).isEmpty())
    }

    @Test
    fun pendingClearedOnlyAfterSuccessfulSave() {
        assertTrue(MemoryEditPolicy.shouldClearPendingAfterSave(true))
        assertFalse(MemoryEditPolicy.shouldClearPendingAfterSave(false))
    }
}
