package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.Person
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class MemoryPlainTextPolicyTest {

    @Test
    fun format_includesMetadataAndBodyInOrder() {
        val memory = Memory(
            text = "  今天去了玄武湖  ",
            createdAt = Date(1_767_300_000_000L),
            locationName = " 南京 · 玄武湖 ",
            latitude = 32.0,
            longitude = 118.8,
            weatherIcon = "sunny",
            moodTag = " 😌平静 ",
            tags = listOf(" 旅行 ", "旅行", "", "朋友"),
            people = listOf(Person(name = " 小明 "), Person(name = "小红"), Person(name = "小明"))
        )

        val text = MemoryPlainTextPolicy.format(memory)
        val lines = text.lines()

        assertTrue(lines[0].contains("年") && lines[0].contains(":"))
        assertTrue(text.contains("天气：☀️ 晴 · 心情：😌平静"))
        assertTrue(text.contains("地点：南京 · 玄武湖"))
        assertTrue(text.contains("和谁在一起：小明、小红"))
        assertTrue(text.contains("#旅行 #朋友"))
        assertTrue(text.endsWith("\n\n今天去了玄武湖"))
    }

    @Test
    fun format_omitsBlankUnknownAndMissingOptionalFields() {
        val memory = Memory(
            text = "  ",
            createdAt = Date(1_767_300_000_000L),
            locationName = "   ",
            weatherIcon = "unknown",
            moodTag = " ",
            tags = listOf(" ", ""),
            people = listOf(Person(name = " "))
        )

        val text = MemoryPlainTextPolicy.format(memory)

        assertFalse(text.contains("天气"))
        assertFalse(text.contains("心情"))
        assertFalse(text.contains("地点"))
        assertFalse(text.contains("和谁在一起"))
        assertFalse(text.contains("#"))
        assertTrue(text.lines().size == 1)
    }
}