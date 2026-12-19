package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.Memory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TagOperationsTest {

    private fun memory(tags: List<String>) = Memory(tags = tags)

    @Test
    fun `rename preserves other tags order and replaces source`() {
        val result = TagOperations.renameTag(listOf("工作", "旅行", "美食"), "旅行", "出游")

        assertEquals(listOf("工作", "出游", "美食"), result)
    }

    @Test
    fun `rename to existing tag merges without duplicates and keeps unrelated tags`() {
        val result = TagOperations.renameTag(listOf("工作", "旅行", "美食", "出游"), "旅行", "出游")

        assertEquals(listOf("工作", "出游", "美食"), result)
        assertEquals(result.size, result.distinct().size)
        assertTrue("工作" in result)
        assertTrue("美食" in result)
        assertFalse("旅行" in result)
    }

    @Test
    fun `merge removes source and keeps target once across lists`() {
        val merged = TagOperations.mergeTag(listOf("a", "b", "c", "a"), "a", "b")
        assertEquals(listOf("b", "c"), merged)

        val unchanged = TagOperations.mergeTag(listOf("a", "b"), "b", "b")
        assertEquals(listOf("a", "b"), unchanged)
    }

    @Test
    fun `remove tag only removes target and leaves others`() {
        assertEquals(listOf("工作", "美食"), TagOperations.removeTag(listOf("工作", "旅行", "美食"), "旅行"))
        assertEquals(listOf("工作", "旅行"), TagOperations.removeTag(listOf("工作", "旅行"), "不存在"))
    }

    @Test
    fun `extract usage counts each memory once per tag and sorts by count then name`() {
        val memories = listOf(
            memory(listOf("工作", "工作", "AI")),
            memory(listOf("工作", "旅行")),
            memory(listOf("AI", "旅行")),
            memory(listOf(" 独处 ", "AI"))
        )

        val usage = TagOperations.extractUsage(memories)

        assertEquals(
            listOf(
                TagUsage("AI", 3),
                TagUsage("工作", 2),
                TagUsage("旅行", 2),
                TagUsage("独处", 1)
            ),
            usage
        )
    }

    @Test
    fun `quick tags puts pinned first excludes selected and respects limit`() {
        val result = TagOperations.quickTags(
            pinned = listOf("工作", "旅行", "已选"),
            defaults = listOf("午后", "工作", "平静", "怅然"),
            selected = listOf("已选"),
            limit = 4
        )

        assertEquals(listOf("工作", "旅行", "午后", "平静"), result)
    }

    @Test
    fun `normalize and validation handle whitespace and commas`() {
        assertEquals("工作，学习", TagOperations.normalizeTag("  工作,学习  "))
        assertNull(TagOperations.normalizeTag("   "))
        assertTrue(TagOperations.isValidNewName("旅行"))
        assertFalse(TagOperations.isValidNewName("a".repeat(TagOperations.MAX_TAG_LENGTH + 1)))
        assertFalse(TagOperations.isValidNewName(" "))
    }
}