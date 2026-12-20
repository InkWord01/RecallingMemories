package com.recallingmemories.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchSelectionPolicyTest {

    @Test
    fun toggle_addsThenRemovesId() {
        val first = SearchSelectionPolicy.toggle(emptySet(), "a")
        val second = SearchSelectionPolicy.toggle(first, "b")
        assertEquals(setOf("a", "b"), second)
        assertEquals(setOf("b"), SearchSelectionPolicy.toggle(second, "a"))
    }

    @Test
    fun prune_dropsIdsMissingFromVisibleResults() {
        val selected = setOf("a", "b", "stale")
        assertEquals(setOf("a"), SearchSelectionPolicy.prune(selected, listOf("a", "c")))
        assertEquals(emptySet<String>(), SearchSelectionPolicy.prune(selected, emptyList()))
    }

    @Test
    fun allSelected_requiresNonEmptyVisibleResults() {
        assertTrue(SearchSelectionPolicy.allSelected(setOf("a", "b"), listOf("a", "b")))
        assertFalse(SearchSelectionPolicy.allSelected(setOf("a"), listOf("a", "b")))
        assertFalse(SearchSelectionPolicy.allSelected(emptySet(), emptyList()))
    }

    @Test
    fun allFavorite_requiresNonEmptySelectionAndEveryIdFavorited() {
        assertTrue(SearchSelectionPolicy.allFavorite(setOf("a", "b"), setOf("a", "b", "c")))
        assertFalse(SearchSelectionPolicy.allFavorite(setOf("a", "b"), setOf("a")))
        assertFalse(SearchSelectionPolicy.allFavorite(emptySet(), setOf("a")))
    }
}