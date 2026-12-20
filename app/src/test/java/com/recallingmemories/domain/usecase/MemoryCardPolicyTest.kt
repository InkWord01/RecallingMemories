package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.Attachment
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.Person
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryCardPolicyTest {

    @Test
    fun summarize_cleanBlankValuesLimitsListsAndIgnoresUnknownWeather() {
        val memory = Memory(
            text = "正文",
            locationName = "  南京  ",
            weatherIcon = "rain",
            moodTag = " 😌平静 ",
            isFavorite = true,
            people = listOf(
                Person(name = " 小明 "),
                Person(name = "小红"),
                Person(name = "小刚"),
                Person(name = "小美"),
                Person(name = "小明")
            ),
            tags = listOf(" 旅行 ", "", "旅行", "美食", "朋友", "夜景"),
            attachments = listOf(
                Attachment(kind = Attachment.Kind.PHOTO, path = "a.jpg"),
                Attachment(kind = Attachment.Kind.AUDIO, path = "b.m4a")
            )
        )

        val summary = MemoryCardPolicy.summarize(memory)

        assertEquals("🌧️ 雨", summary.weatherText)
        assertEquals("😌平静", summary.moodText)
        assertTrue(summary.isFavorite)
        assertEquals("南京", summary.locationText)
        assertEquals("小明、小红、小刚等4人", summary.peopleText)
        assertEquals(listOf("旅行", "美食", "朋友"), summary.visibleTags)
        assertEquals("2 个附件", summary.attachmentLabel)
        assertTrue(summary.hasMeta)
    }

    @Test
    fun summarize_blankMemoryHasNoMetaAndUnknownWeatherIsHidden() {
        val summary = MemoryCardPolicy.summarize(
            Memory(
                text = "只有文字",
                locationName = "   ",
                weatherIcon = "unknown",
                moodTag = " ",
                people = listOf(Person(name = " ")),
                tags = listOf(" ", "")
            )
        )

        assertNull(summary.weatherText)
        assertNull(summary.moodText)
        assertNull(summary.locationText)
        assertNull(summary.peopleText)
        assertNull(summary.attachmentLabel)
        assertFalse(summary.isFavorite)
        assertTrue(summary.visibleTags.isEmpty())
        assertFalse(summary.hasMeta)
    }
}