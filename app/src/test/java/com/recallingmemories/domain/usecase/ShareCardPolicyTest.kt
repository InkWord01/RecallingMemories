package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.Attachment
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.Person
import com.recallingmemories.domain.model.ShareCardAspect
import com.recallingmemories.domain.model.ShareCardOptions
import com.recallingmemories.domain.model.ShareDateStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class ShareCardPolicyTest {

    @Test
    fun privacySwitchesHideLocationAndPeople() {
        val memory = Memory(
            text = "海边的一天",
            locationName = "青岛 · 栈桥",
            people = listOf(Person(name = "小明"), Person(name = "小红"))
        )

        val visible = ShareCardPolicy.visibleLocation(memory, ShareCardOptions())
        assertEquals("青岛 · 栈桥", visible)
        assertEquals(2, ShareCardPolicy.visiblePeople(memory, ShareCardOptions()).size)

        val hidden = ShareCardOptions(hideLocation = true, hidePeople = true)
        assertNull(ShareCardPolicy.visibleLocation(memory, hidden))
        assertTrue(ShareCardPolicy.visiblePeople(memory, hidden).isEmpty())
    }

    @Test
    fun metaLineCombinesLocationAndWeatherAndHonorsPrivacySwitches() {
        val memory = Memory(locationName = "南京 · 玄武湖", weatherIcon = "sunny")
        assertEquals("📍 南京 · 玄武湖 · ☀️ 晴", ShareCardPolicy.metaLine(memory, ShareCardOptions()))
        assertEquals("☀️ 晴", ShareCardPolicy.visibleWeather(memory, ShareCardOptions()))
        assertEquals("📍 南京 · 玄武湖", ShareCardPolicy.metaLine(memory, ShareCardOptions(hideWeather = true)))
        assertEquals("☀️ 晴", ShareCardPolicy.metaLine(memory, ShareCardOptions(hideLocation = true)))
        assertNull(ShareCardPolicy.metaLine(memory, ShareCardOptions(hideLocation = true, hideWeather = true)))
        assertNull(ShareCardPolicy.visibleWeather(Memory(weatherIcon = "unknown"), ShareCardOptions()))
        assertEquals("📍 南京", ShareCardPolicy.metaLine(Memory(locationName = "南京", weatherIcon = "unknown"), ShareCardOptions()))
        assertNull(ShareCardPolicy.metaLine(Memory(), ShareCardOptions()))
    }

    @Test
    fun dateFormatRespectsStyleAndHiddenTime() {
        val date = Date(1_767_300_000_000L) // 2026-01-01 08:00:00 +08:00
        val full = ShareCardPolicy.formatDate(date, ShareDateStyle.YEAR_MONTH_DAY, hideSpecificTime = false)
        val dateOnly = ShareCardPolicy.formatDate(date, ShareDateStyle.YEAR_MONTH_DAY, hideSpecificTime = true)
        val yearOnly = ShareCardPolicy.formatDate(date, ShareDateStyle.YEAR_ONLY, hideSpecificTime = false)
        val monthDay = ShareCardPolicy.formatDate(date, ShareDateStyle.MONTH_DAY, hideSpecificTime = true)

        assertTrue(full.contains("2026 年") && full.contains(":"))
        assertTrue(dateOnly.contains("2026 年") && !dateOnly.contains(":"))
        assertTrue(yearOnly.contains("2026 年") && !yearOnly.contains("月"))
        assertTrue(monthDay.contains("月") && !monthDay.contains("年") && !monthDay.contains(":"))
    }

    @Test
    fun coverPhotoSelectionSupportsExplicitChoiceAutoFallbackAndGradient() {
        val photo1 = Attachment(path = "first.jpg", createdAt = Date(1_000L))
        val photo2 = Attachment(path = "second.jpg", createdAt = Date(2_000L))
        val audio = Attachment(kind = Attachment.Kind.AUDIO, path = "voice.m4a", createdAt = Date(500L))
        val memory = Memory(attachments = listOf(photo2, audio, photo1))

        assertEquals(listOf(photo1.id, photo2.id), ShareCardPolicy.coverPhotos(memory).map { it.id })
        assertEquals(photo1.id, ShareCardPolicy.coverPhoto(memory, ShareCardOptions())?.id)
        assertEquals(
            photo2.id,
            ShareCardPolicy.coverPhoto(memory, ShareCardOptions(coverPhotoId = photo2.id.toString()))?.id
        )
        assertEquals(photo1.id, ShareCardPolicy.coverPhoto(memory, ShareCardOptions(coverPhotoId = "missing"))?.id)
        assertNull(ShareCardPolicy.coverPhoto(memory, ShareCardOptions(usePhotoCover = false)))
        assertNull(ShareCardPolicy.coverPhoto(Memory(), ShareCardOptions()))
    }

    @Test
    fun aspectRatiosMatchRequestedCanvasSizes() {
        assertEquals(3f / 4f, ShareCardAspect.RATIO_3_4.ratio, 0.0001f)
        assertEquals(9f / 16f, ShareCardAspect.RATIO_9_16.ratio, 0.0001f)
        assertEquals(1f, ShareCardAspect.RATIO_1_1.ratio, 0.0001f)
        assertEquals(1080, ShareCardAspect.RATIO_9_16.width)
        assertEquals(1920, ShareCardAspect.RATIO_9_16.height)
    }

    @Test
    fun peopleSummaryTruncatesLongLists() {
        val people = listOf(
            Person(name = "小明"),
            Person(name = "小红"),
            Person(name = "小刚"),
            Person(name = "小美")
        )
        assertEquals("与 小明、小红、小刚 等 4 人", ShareCardPolicy.peopleSummary(people))
        assertEquals("与 小明", ShareCardPolicy.peopleSummary(people.take(1)))
    }
}