package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.Attachment
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.Person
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