package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.Attachment
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.Person
import com.recallingmemories.domain.model.SearchSortOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Date
import java.util.UUID

class SearchMemoriesUseCaseTest {
    private val useCase = SearchMemoriesUseCase()

    private fun memory(text: String, tags: List<String> = emptyList(), people: List<Person> = emptyList()) =
        Memory(text = text, tags = tags, people = people)

    @Test
    fun filtersByAllTokensAndRanksTextMatchesFirst() {
        val first = memory("海边日落", tags = listOf("旅行"))
        val second = memory("普通记录", tags = listOf("海边"))
        val results = useCase(listOf(second, first), keyword = "海边")
        assertEquals(2, results.size)
        assertEquals(first.id, results.first().id)
    }

    @Test
    fun supportsPersonAndDateFilters() {
        val person = Person(id = UUID.randomUUID(), name = "小明")
        val day = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 1, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val inRange = Memory(text = "和小明吃饭", createdAt = Date(day), people = listOf(person))
        val outRange = Memory(text = "和小明散步", createdAt = Date(day - 86_400_000L), people = listOf(person))
        val results = useCase(
            memories = listOf(outRange, inRange),
            personIds = setOf(person.id.toString()),
            dateRange = day..(day + 3_600_000L)
        )
        assertEquals(listOf(inRange.id), results.map { it.id })
    }

    @Test
    fun keywordSearchMatchesWeatherLabelAndIgnoresUnknownCodes() {
        val sunny = Memory(text = "公园散步", weatherIcon = "sunny")
        val rainy = Memory(text = "公园散步", weatherIcon = "rain")
        val unknown = Memory(text = "公园散步", weatherIcon = "storm-code")
        val results = useCase(listOf(rainy, unknown, sunny), keyword = "晴")
        assertEquals(listOf(sunny.id), results.map { it.id })

        val thunder = Memory(text = "下午", weatherIcon = "thunder")
        val rainResults = useCase(listOf(rainy, thunder), keyword = "雷阵雨")
        assertEquals(listOf(thunder.id), rainResults.map { it.id })
    }

    @Test
    fun filtersByMoodAttachmentAndLocation() {
        val withPhoto = Memory(
            text = "湖边日落",
            locationName = "玄武湖",
            moodTag = "平静",
            attachments = listOf(Attachment(path = "photo.jpg"))
        )
        val noPhoto = Memory(text = "湖边散步", locationName = "玄武湖", moodTag = "平静")
        val noLocation = Memory(text = "家里看书", moodTag = "平静")
        val results = useCase(
            memories = listOf(withPhoto, noPhoto, noLocation),
            moodTag = "平静",
            requireAttachments = true,
            requireLocation = true
        )
        assertEquals(listOf(withPhoto.id), results.map { it.id })
    }

    @Test
    fun multiMoodUsesOrAndPersonMoodCrossDimensionUsesAnd() {
        val xiaoming = Person(id = UUID.randomUUID(), name = "小明")
        val xiaohong = Person(id = UUID.randomUUID(), name = "小红")
        val calmWithMing = Memory(text = "a", moodTag = "平静", people = listOf(xiaoming))
        val excitedWithHong = Memory(text = "b", moodTag = "激动", people = listOf(xiaohong))
        val sadWithMing = Memory(text = "c", moodTag = "怅然", people = listOf(xiaoming))
        val calmAlone = Memory(text = "d", moodTag = "平静")
        val all = listOf(calmWithMing, excitedWithHong, sadWithMing, calmAlone)

        val moods = useCase(memories = all, moodTags = setOf("平静", "激动"))
        assertEquals(setOf(calmWithMing.id, excitedWithHong.id, calmAlone.id), moods.map { it.id }.toSet())

        val crossDimension = useCase(
            memories = all,
            moodTags = setOf("平静", "激动"),
            personIds = setOf(xiaoming.id.toString(), xiaohong.id.toString())
        )
        assertEquals(setOf(calmWithMing.id, excitedWithHong.id), crossDimension.map { it.id }.toSet())
    }

    @Test
    fun multiPersonUsesOrWithinDimension() {
        val xiaoming = Person(id = UUID.randomUUID(), name = "小明")
        val xiaohong = Person(id = UUID.randomUUID(), name = "小红")
        val xiaogang = Person(id = UUID.randomUUID(), name = "小刚")
        val withMing = Memory(text = "和明明", people = listOf(xiaoming))
        val withHong = Memory(text = "和红红", people = listOf(xiaohong))
        val withGang = Memory(text = "和刚刚", people = listOf(xiaogang))

        val results = useCase(
            memories = listOf(withMing, withHong, withGang),
            personIds = setOf(xiaoming.id.toString(), xiaohong.id.toString())
        )

        assertEquals(setOf(withMing.id, withHong.id), results.map { it.id }.toSet())
    }

    @Test
    fun sortOrdersSupportNewestOldestAndMostAttachments() {
        val oldest = Memory(
            text = "最早",
            createdAt = Date(1_000L),
            attachments = listOf(Attachment(path = "1.jpg"))
        )
        val middle = Memory(
            text = "中间",
            createdAt = Date(2_000L),
            attachments = listOf(Attachment(path = "1.jpg"), Attachment(path = "2.jpg"))
        )
        val newest = Memory(
            text = "最新",
            createdAt = Date(3_000L),
            attachments = listOf(Attachment(path = "1.jpg"))
        )
        val all = listOf(oldest, middle, newest)

        assertEquals(
            listOf(newest.id, middle.id, oldest.id),
            useCase(memories = all, sortOrder = SearchSortOrder.NEWEST).map { it.id }
        )
        assertEquals(
            listOf(oldest.id, middle.id, newest.id),
            useCase(memories = all, sortOrder = SearchSortOrder.OLDEST).map { it.id }
        )
        assertEquals(
            listOf(middle.id, newest.id, oldest.id),
            useCase(memories = all, sortOrder = SearchSortOrder.MOST_ATTACHMENTS).map { it.id }
        )
    }
}

class OnThisDayUseCaseTest {
    private val useCase = OnThisDayUseCase()

    private fun date(year: Int, month: Int, day: Int, hour: Int = 12): Date =
        Calendar.getInstance().apply {
            set(year, month, day, hour, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.time

    @Test
    fun matchesSameMonthDayFromPreviousYearsOnly() {
        val today = date(2026, Calendar.DECEMBER, 19)
        val old = Memory(text = "去年今日", createdAt = date(2025, Calendar.DECEMBER, 19))
        val todayMemory = Memory(text = "今天", createdAt = date(2026, Calendar.DECEMBER, 19, 9))
        val other = Memory(text = "别的日子", createdAt = date(2025, Calendar.DECEMBER, 18))
        val results = useCase(listOf(old, todayMemory, other), today.time)
        assertEquals(listOf(old.id), results.map { it.id })
    }

    @Test
    fun matchesFeb29MemoryOnFeb28InNonLeapYear() {
        val target = date(2026, Calendar.FEBRUARY, 28)
        val feb29 = Memory(text = "四年前的今天", createdAt = date(2024, Calendar.FEBRUARY, 29))
        val results = useCase(listOf(feb29), target.time)
        assertEquals(listOf(feb29.id), results.map { it.id })
    }

    @Test
    fun excludesFutureTimestampsOnSameDay() {
        val target = date(2026, Calendar.DECEMBER, 19, 8)
        val laterToday = Memory(text = "稍后", createdAt = date(2026, Calendar.DECEMBER, 19, 9))
        assertTrue(useCase(listOf(laterToday), target.time).isEmpty())
        assertFalse(useCase(listOf(laterToday), target.time + 86_400_000L).contains(laterToday))
    }
}