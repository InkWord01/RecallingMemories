package com.recallingmemories.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Test

class AttachmentOrderPolicyTest {

    @Test
    fun move_forwardShiftsIntermediateItemsLeft() {
        assertEquals(
            listOf("b", "c", "a", "d"),
            AttachmentOrderPolicy.move(listOf("a", "b", "c", "d"), fromIndex = 0, toIndex = 2)
        )
    }

    @Test
    fun move_backwardShiftsIntermediateItemsRight() {
        assertEquals(
            listOf("a", "d", "b", "c"),
            AttachmentOrderPolicy.move(listOf("a", "b", "c", "d"), fromIndex = 3, toIndex = 1)
        )
    }

    @Test
    fun move_clampsTargetAndIgnoresInvalidSourceOrNoop() {
        val ids = listOf("a", "b", "c")
        assertEquals(listOf("b", "c", "a"), AttachmentOrderPolicy.move(ids, 0, 99))
        assertEquals(listOf("c", "a", "b"), AttachmentOrderPolicy.move(ids, 2, -5))
        assertEquals(ids, AttachmentOrderPolicy.move(ids, 5, 0))
        assertEquals(ids, AttachmentOrderPolicy.move(ids, 1, 1))
        assertEquals(emptyList<String>(), AttachmentOrderPolicy.move(emptyList(), 0, 1))
    }

    @Test
    fun ascendingTimes_isStrictlyIncreasingAndKeepsOriginalWhenAlreadySorted() {
        assertEquals(listOf(100L, 200L, 300L), AttachmentOrderPolicy.ascendingTimes(listOf(100L, 200L, 300L)))
        assertEquals(listOf(100L, 101L, 102L), AttachmentOrderPolicy.ascendingTimes(listOf(100L, 100L, 100L)))
        assertEquals(listOf(5L, 10L, 11L), AttachmentOrderPolicy.ascendingTimes(listOf(5L, 10L, 10L)))
        assertEquals(emptyList<Long>(), AttachmentOrderPolicy.ascendingTimes(emptyList()))
    }
}