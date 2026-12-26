package com.recallingmemories.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MentionPolicyTest {

    private val now = 1_800_000_000_000L
    private val day = 24L * 60 * 60 * 1000

    private fun person(id: String, name: String) = PersonStub(id, name)

    private data class PersonStub(val id: String, val name: String)

    @Test
    fun `findActiveMention detects bare at sign`() {
        val mention = MentionPolicy.findActiveMention("@", 1)
        assertEquals(MentionPolicy.ActiveMention(0, 1, ""), mention)
    }

    @Test
    fun `findActiveMention reads query after whitespace prefix`() {
        val text = "今天和 @林"
        val mention = MentionPolicy.findActiveMention(text, text.length)
        assertEquals(MentionPolicy.ActiveMention(4, text.length, "林"), mention)
    }

    @Test
    fun `findActiveMention stops at whitespace`() {
        val text = "@林夏 今天"
        assertNull(MentionPolicy.findActiveMention(text, text.length))
    }

    @Test
    fun `findActiveMention stops at punctuation`() {
        val text = "@林夏，"
        assertNull(MentionPolicy.findActiveMention(text, text.length))
    }

    @Test
    fun `findActiveMention ignores ascii email addresses`() {
        val text = "test@example"
        assertNull(MentionPolicy.findActiveMention(text, text.length))
    }

    @Test
    fun `findActiveMention works before cursor in middle of text`() {
        val text = "@林夏"
        val mention = MentionPolicy.findActiveMention(text, 2)
        assertEquals(MentionPolicy.ActiveMention(0, 2, "林"), mention)
    }

    @Test
    fun `findActiveMention rejects overly long query`() {
        val text = "@" + "a".repeat(25)
        assertNull(MentionPolicy.findActiveMention(text, text.length))
    }

    @Test
    fun `combinedScore applies recency bonus buckets`() {
        assertEquals(4, MentionPolicy.combinedScore(MentionUsage("a", 1, now), now))
        assertEquals(4, MentionPolicy.combinedScore(MentionUsage("a", 1, now - day), now))
        assertEquals(3, MentionPolicy.combinedScore(MentionUsage("a", 1, now - day - 1), now))
        assertEquals(3, MentionPolicy.combinedScore(MentionUsage("a", 1, now - 7 * day), now))
        assertEquals(2, MentionPolicy.combinedScore(MentionUsage("a", 1, now - 8 * day), now))
        assertEquals(2, MentionPolicy.combinedScore(MentionUsage("a", 1, now - 30 * day), now))
        assertEquals(1, MentionPolicy.combinedScore(MentionUsage("a", 1, now - 31 * day), now))
        assertEquals(0, MentionPolicy.combinedScore(null, now))
        assertEquals(0, MentionPolicy.combinedScore(MentionUsage("a", 0, now), now))
    }

    @Test
    fun `suggest default returns top three by frequency and recency`() {
        val people = listOf(
            person("1", "张三"),
            person("2", "李四"),
            person("3", "王五"),
            person("4", "赵六")
        )
        val usages = listOf(
            MentionUsage("4", 5, now - 10 * day), // 6
            MentionUsage("1", 2, now - 60 * day), // 2
            MentionUsage("2", 1, now) // 4
        )
        val result = MentionPolicy.suggest(
            people = people,
            idOf = { it.id },
            nameOf = { it.name },
            usages = usages,
            query = "",
            now = now
        )
        assertEquals(listOf("赵六", "李四", "张三"), result.map { it.name })
    }

    @Test
    fun `suggest fills default list with unused people when fewer than three used`() {
        val people = listOf(
            person("1", "张三"),
            person("2", "李四"),
            person("3", "王五"),
            person("4", "赵六")
        )
        val usages = listOf(
            MentionUsage("4", 1, now),
            MentionUsage("2", 2, now - 2 * day)
        )
        val result = MentionPolicy.suggest(
            people = people,
            idOf = { it.id },
            nameOf = { it.name },
            usages = usages,
            query = "",
            now = now
        )
        // 李四 2+2=4 分；赵六 1+3=4 分；同分时最近使用的赵六排在前面，再补未用过的张三。
        assertEquals(listOf("赵六", "李四", "张三"), result.map { it.name })
    }

    @Test
    fun `suggest breaks score ties by recent use`() {
        val people = listOf(person("a", "阿明"), person("b", "阿青"))
        val usages = listOf(
            MentionUsage("a", 1, now),
            MentionUsage("b", 2, now - 2 * day)
        )
        val result = MentionPolicy.suggest(
            people = people,
            idOf = { it.id },
            nameOf = { it.name },
            usages = usages,
            query = "",
            now = now
        )
        assertEquals(listOf("阿明", "阿青"), result.map { it.name })
    }

    @Test
    fun `suggest filters by name and prioritize used people`() {
        val people = listOf(
            person("1", "林夏"),
            person("2", "小林"),
            person("3", "陈林"),
            person("4", "林冬")
        )
        val usages = listOf(MentionUsage("3", 3, now - 100 * day))
        val result = MentionPolicy.suggest(
            people = people,
            idOf = { it.id },
            nameOf = { it.name },
            usages = usages,
            query = "林",
            now = now
        )
        assertEquals(listOf("陈林", "林夏", "小林", "林冬"), result.map { it.name })
    }

    @Test
    fun `suggest matches english names case insensitively`() {
        val people = listOf(person("1", "Alice"), person("2", "Bob"))
        val result = MentionPolicy.suggest(
            people = people,
            idOf = { it.id },
            nameOf = { it.name },
            usages = emptyList(),
            query = "ali",
            now = now
        )
        assertEquals(listOf("Alice"), result.map { it.name })
    }

    @Test
    fun `suggest limits filtered results to eight`() {
        val people = (1..12).map { person(it.toString(), "好友$it") }
        val result = MentionPolicy.suggest(
            people = people,
            idOf = { it.id },
            nameOf = { it.name },
            usages = emptyList(),
            query = "好友",
            now = now
        )
        assertEquals(MentionPolicy.SEARCH_LIMIT, result.size)
        assertEquals("好友1", result.first().name)
    }

    @Test
    fun `recordUse increments count and updates last used time`() {
        val existing = listOf(
            MentionUsage("1", 2, now - 5 * day),
            MentionUsage("2", 1, now - day)
        )
        val updated = MentionPolicy.recordUse(existing, "1", now)
        val first = updated.first { it.personId == "1" }
        assertEquals(3, first.useCount)
        assertEquals(now, first.lastUsedAt)
        assertEquals(2, updated.size)
        assertEquals("1", updated.first().personId)
    }

    @Test
    fun `recordUse adds new person and ignores blank id`() {
        val added = MentionPolicy.recordUse(emptyList(), " p1 ", now)
        assertEquals(listOf(MentionUsage("p1", 1, now)), added)
        assertEquals(added, MentionPolicy.recordUse(added, "  ", now))
    }

    @Test
    fun `complete replaces query and appends one trailing space`() {
        val text = "@林"
        val trigger = MentionPolicy.findActiveMention(text, text.length)!!
        val result = MentionPolicy.complete(text, trigger, "林夏")
        assertEquals("@林夏 ", result.text)
        assertEquals(4, result.cursor)
        assertNull(MentionPolicy.findActiveMention(result.text, result.cursor))
    }

    @Test
    fun `complete keeps following text separated by a space`() {
        val text = "今天和@林去买菜"
        val trigger = MentionPolicy.findActiveMention(text, 5)!!
        val result = MentionPolicy.complete(text, trigger, "林夏")
        assertEquals("今天和@林夏 去买菜", result.text)
        assertEquals("@林夏 ".length + 3, result.cursor)
    }

    @Test
    fun `complete reuses existing whitespace without doubling it`() {
        val text = "@林 今天"
        val trigger = MentionPolicy.findActiveMention(text, 2)!!
        val result = MentionPolicy.complete(text, trigger, "林夏")
        assertEquals("@林夏 今天", result.text)
        assertEquals(4, result.cursor)
        assertNull(MentionPolicy.findActiveMention(result.text, result.cursor))
    }

    @Test
    fun `complete ignores blank person name`() {
        val text = "@林"
        val trigger = MentionPolicy.findActiveMention(text, text.length)!!
        val result = MentionPolicy.complete(text, trigger, "  ")
        assertEquals("@林", result.text)
        assertEquals(2, result.cursor)
    }
}