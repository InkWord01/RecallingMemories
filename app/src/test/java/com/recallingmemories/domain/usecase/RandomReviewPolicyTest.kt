package com.recallingmemories.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class RandomReviewPolicyTest {

    @Test
    fun candidates_excludesLastIdOnlyWhenMultipleMemoriesExist() {
        val ids = listOf("a", "b", "c")
        assertEquals(listOf("b", "c"), RandomReviewPolicy.candidates(ids, "a"))
        assertEquals(ids, RandomReviewPolicy.candidates(ids, null))
        assertEquals(ids, RandomReviewPolicy.candidates(ids, "missing"))
        assertEquals(listOf("a"), RandomReviewPolicy.candidates(listOf("a"), "a"))
        assertEquals(emptyList<String>(), RandomReviewPolicy.candidates(emptyList(), "a"))
    }

    @Test
    fun pick_neverRepeatsLastIdUntilOnlyOneMemoryRemains() {
        val ids = listOf("a", "b", "c")
        val random = Random(42)
        repeat(50) {
            val picked = RandomReviewPolicy.pick(ids, "a", random)
            assertTrue(picked != null && picked != "a")
        }
        assertEquals("only", RandomReviewPolicy.pick(listOf("only"), "only", random))
        assertNull(RandomReviewPolicy.pick(emptyList(), null, random))
    }
}