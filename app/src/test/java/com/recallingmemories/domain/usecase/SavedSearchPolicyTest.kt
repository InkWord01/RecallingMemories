package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.SavedSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SavedSearchPolicyTest {

    @Test
    fun renameTrimsAndRejectsBlankDuplicateMissingOrUnchangedNames() {
        val travel = SavedSearch(id = "a", name = "旅行", keyword = "旅行")
        val food = SavedSearch(id = "b", name = "美食", keyword = "美食")
        val list = listOf(travel, food)

        val renamed = SavedSearchPolicy.rename(list, "a", "  南京  ")!!
        assertEquals("南京", renamed.first { it.id == "a" }.name)
        assertEquals("美食", renamed.first { it.id == "b" }.name)
        assertEquals(food, renamed.first { it.id == "b" })

        assertNull(SavedSearchPolicy.rename(list, "a", "美食"))
        assertNull(SavedSearchPolicy.rename(list, "a", "   "))
        assertNull(SavedSearchPolicy.rename(list, "missing", "新名字"))
        assertEquals(list, SavedSearchPolicy.rename(list, "a", "旅行"))
    }
}