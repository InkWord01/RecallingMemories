package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.Attachment
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.Person
import com.recallingmemories.domain.model.ReportPeriodType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.UUID

class MemoryReportCalculatorTest {

    private fun millis(date: LocalDate, hour: Int = 12, minute: Int = 0): Long =
        date.atTime(hour, minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun memory(
        date: LocalDate,
        hour: Int = 12,
        minute: Int = 0,
        id: String = UUID.randomUUID().toString(),
        text: String = "测试记忆",
        mood: String? = null,
        weather: String? = null,
        tags: List<String> = emptyList(),
        people: List<Person> = emptyList(),
        attachments: List<Attachment> = emptyList()
    ) = Memory(
        id = UUID.fromString(id),
        text = text,
        createdAt = Date(millis(date, hour, minute)),
        moodTag = mood,
        weatherIcon = weather,
        tags = tags,
        people = people,
        attachments = attachments
    )

    private fun photo(path: String, kind: Attachment.Kind = Attachment.Kind.PHOTO) =
        Attachment(kind = kind, path = path)

    private fun audio(path: String) = Attachment(kind = Attachment.Kind.AUDIO, path = path)

    @Test
    fun monthlyReportMatchesTimelineStatsAndBuildsRankingsAndSummary() {
        val day19 = LocalDate.of(2026, 12, 19)
        val day20 = LocalDate.of(2026, 12, 20)
        val otherMonth = LocalDate.of(2026, 11, 2)
        val xiaolin = Person(name = "小林")
        val ajie = Person(name = "阿杰")
        val mom = Person(name = "妈妈")
        val memories = listOf(
            memory(
                date = day19,
                hour = 20,
                text = "晚上散步",
                mood = "愉悦",
                weather = "sunny",
                tags = listOf("旅行", "朋友", "旅行"),
                people = listOf(xiaolin, ajie),
                attachments = listOf(
                    photo("cover-a.jpg"),
                    photo("live-a.heic", Attachment.Kind.LIVE_PHOTO),
                    audio("voice-a.m4a")
                )
            ),
            memory(
                date = day19,
                hour = 21,
                text = "夜宵",
                mood = "平静",
                weather = "sunny",
                tags = listOf("旅行", "美食"),
                people = listOf(xiaolin),
                attachments = listOf(photo("cover-b.jpg"))
            ),
            memory(
                date = day20,
                hour = 10,
                text = "上午整理照片",
                mood = null,
                weather = "cloudy",
                tags = listOf("旅行"),
                people = listOf(mom),
                attachments = listOf(audio("voice-b.m4a"))
            ),
            memory(
                date = otherMonth,
                hour = 11,
                mood = "低落",
                weather = "sunny",
                tags = listOf("旧月份"),
                attachments = listOf(photo("old.jpg"))
            )
        )

        val report = MemoryReportCalculator.calculate(
            memories = memories,
            periodType = ReportPeriodType.MONTH,
            year = 2026,
            month = 12
        )

        assertFalse(report.isEmpty)
        assertEquals(3, report.memoryCount)
        assertEquals(2, report.activeDays)
        assertEquals(3, report.photoCount)
        assertEquals(2, report.audioCount)
        assertEquals("夜晚", report.activePeriodLabel)
        assertEquals("18:00–24:00", report.activePeriodRange)
        assertEquals(67, report.activePeriodShare)
        assertEquals(listOf("旅行", "朋友", "美食"), report.topTags.map { it.name })
        assertEquals(listOf(3, 1, 1), report.topTags.map { it.count })
        assertEquals("小林", report.topPeople.first().name)
        assertEquals(2, report.topPeople.first().count)
        assertEquals(setOf("小林", "阿杰", "妈妈"), report.topPeople.map { it.name }.toSet())
        assertEquals(listOf("☀️ 晴", "⛅ 多云"), report.topWeather.map { it.name })
        assertEquals(listOf(2, 1), report.topWeather.map { it.count })
        assertEquals(31, report.moodAxisCount)
        assertEquals(1, report.moodPoints.size)
        val moodPoint = report.moodPoints.first()
        assertEquals(18, moodPoint.slot)
        assertEquals("19日", moodPoint.label)
        assertEquals(70, moodPoint.score)
        assertEquals(2, moodPoint.count)
        assertEquals(70, report.moodAverage)
        assertEquals(2, report.moodTotalCount)
        assertEquals(3, report.photos.size)
        assertEquals("cover-b.jpg", report.photos.first().path)
        assertEquals("2026 年 12 月", report.periodTitle)
        assertEquals("写给这个月的一句话", report.summaryTitle)
        assertTrue(report.summary.contains("12 月，你写下了 3 条回忆，走过 2 个有记录的日子。"))
        assertTrue(report.summary.contains("最常出现的关键词是「旅行」"))
        assertTrue(report.summary.contains("和「小林」同行的时刻最多"))
        assertTrue(report.summary.contains("平均心情 70 分，温柔而充实"))
        assertTrue(report.summary.contains("最常在「☀️ 晴」的日子提笔"))
        assertTrue(report.summary.endsWith("愿这个月的微光，照亮接下来的日子。"))
    }

    @Test
    fun yearlyReportAggregatesMonthsAndMoodByMonth() {
        val memories = listOf(
            memory(
                date = LocalDate.of(2026, 1, 5),
                hour = 8,
                mood = "低落",
                tags = listOf("开始")
            ),
            memory(
                date = LocalDate.of(2026, 6, 18),
                hour = 14,
                mood = "平静",
                tags = listOf("年中")
            ),
            memory(
                date = LocalDate.of(2026, 12, 19),
                hour = 22,
                mood = "激动",
                tags = listOf("开始", "收官")
            ),
            memory(
                date = LocalDate.of(2025, 12, 19),
                hour = 9,
                mood = "愉悦",
                tags = listOf("去年")
            )
        )

        val report = MemoryReportCalculator.calculate(
            memories = memories,
            periodType = ReportPeriodType.YEAR,
            year = 2026
        )

        assertEquals(3, report.memoryCount)
        assertEquals(3, report.activeDays)
        assertEquals(12, report.moodAxisCount)
        assertEquals(listOf(0, 5, 11), report.moodPoints.map { it.slot })
        assertEquals(listOf("1月", "6月", "12月"), report.moodPoints.map { it.label })
        assertEquals(listOf(10, 50, 92), report.moodPoints.map { it.score })
        assertEquals(51, report.moodAverage)
        assertEquals("2026 年度", report.periodTitle)
        assertEquals("写给这一年的一句话", report.summaryTitle)
        assertTrue(report.summary.contains("2026 年，你写下了 3 条回忆，走过 3 个有记录的日子。"))
        assertTrue(report.summary.contains("最常出现的关键词是「开始」"))
        assertTrue(report.summary.endsWith("愿这些被写下的瞬间，继续陪你往前走。"))
    }

    @Test
    fun photoWallLimitsToNineAndPrefersOneCoverPerMemory() {
        val memories = (1..12).map { index ->
            memory(
                date = LocalDate.of(2026, 12, index),
                hour = 12,
                attachments = listOf(
                    photo("photo-$index-a.jpg"),
                    photo("photo-$index-b.jpg")
                )
            )
        }

        val report = MemoryReportCalculator.calculate(
            memories = memories,
            periodType = ReportPeriodType.MONTH,
            year = 2026,
            month = 12
        )

        assertEquals(9, report.photos.size)
        // 12 条记忆各有一张封面，先取最近 9 条记忆的封面（12 日到 4 日），不会重复来自同一条记忆。
        assertEquals(
            listOf(
                "photo-12-a.jpg", "photo-11-a.jpg", "photo-10-a.jpg",
                "photo-9-a.jpg", "photo-8-a.jpg", "photo-7-a.jpg",
                "photo-6-a.jpg", "photo-5-a.jpg", "photo-4-a.jpg"
            ),
            report.photos.map { it.path }
        )
    }

    @Test
    fun emptyPeriodReturnsEmptyReportWithPeriodMetadata() {
        val monthReport = MemoryReportCalculator.calculate(
            memories = emptyList(),
            periodType = ReportPeriodType.MONTH,
            year = 2026,
            month = 2
        )
        assertTrue(monthReport.isEmpty)
        assertEquals(0, monthReport.memoryCount)
        assertEquals(28, monthReport.moodAxisCount)
        assertEquals("2026 年 2 月", monthReport.periodTitle)
        assertEquals("写给这个月的一句话", monthReport.summaryTitle)
        assertEquals("", monthReport.summary)
        assertTrue(monthReport.topTags.isEmpty())
        assertTrue(monthReport.topPeople.isEmpty())
        assertTrue(monthReport.topWeather.isEmpty())
        assertTrue(monthReport.photos.isEmpty())

        val yearReport = MemoryReportCalculator.calculate(
            memories = emptyList(),
            periodType = ReportPeriodType.YEAR,
            year = 2026
        )
        assertTrue(yearReport.isEmpty)
        assertEquals(12, yearReport.moodAxisCount)
        assertEquals("2026 年度", yearReport.periodTitle)
    }

    @Test
    fun activePeriodDetectsDeepNightAndBoundaryHours() {
        val date = LocalDate.of(2026, 12, 19)
        val deepNight = MemoryReportCalculator.calculate(
            memories = listOf(memory(date, hour = 0, minute = 10)),
            periodType = ReportPeriodType.MONTH,
            year = 2026,
            month = 12
        )
        assertEquals("深夜", deepNight.activePeriodLabel)
        assertEquals("00:00–05:00", deepNight.activePeriodRange)

        val earlyMorning = MemoryReportCalculator.calculate(
            memories = listOf(memory(date, hour = 5, minute = 0)),
            periodType = ReportPeriodType.MONTH,
            year = 2026,
            month = 12
        )
        assertEquals("清晨", earlyMorning.activePeriodLabel)
        assertEquals("05:00–09:00", earlyMorning.activePeriodRange)

        val evening = MemoryReportCalculator.calculate(
            memories = listOf(memory(date, hour = 23, minute = 59)),
            periodType = ReportPeriodType.MONTH,
            year = 2026,
            month = 12
        )
        assertEquals("夜晚", evening.activePeriodLabel)
        assertEquals("18:00–24:00", evening.activePeriodRange)
    }

    @Test
    fun tagsAndPeopleAreDeduplicatedPerMemoryAndLimitedToTopFive() {
        val date = LocalDate.of(2026, 12, 19)
        val duplicatePerson = Person(name = "阿青")
        val memories = listOf(
            memory(
                date = date,
                tags = listOf("t1", "t1", "t2", "t3", "t4", "t5", "t6"),
                people = listOf(duplicatePerson, Person(name = "阿青"), Person(name = " "))
            ),
            memory(
                date = date.plusDays(1),
                tags = listOf("t6", "t5", "t4", "t3", "t2"),
                people = listOf(duplicatePerson)
            )
        )

        val report = MemoryReportCalculator.calculate(
            memories = memories,
            periodType = ReportPeriodType.MONTH,
            year = 2026,
            month = 12
        )

        assertEquals(5, report.topTags.size)
        assertEquals(
            listOf("t2", "t3", "t4", "t5", "t6"),
            report.topTags.map { it.name }
        )
        assertTrue(report.topTags.all { it.count == 2 })
        assertEquals(listOf("阿青"), report.topPeople.map { it.name })
        assertEquals(2, report.topPeople.first().count)
    }

    @Test
    fun weatherRankingIgnoresUnknownCodesAndLimitsToTopFive() {
        val date = LocalDate.of(2026, 12, 19)
        val weathers = listOf("sunny", "cloudy", "overcast", "rain", "snow", "wind", "fog", "thunder", "unknown")
        val report = MemoryReportCalculator.calculate(
            memories = weathers.mapIndexed { index, weather ->
                memory(date = date.plusDays(index.toLong()), weather = weather)
            },
            periodType = ReportPeriodType.MONTH,
            year = 2026,
            month = 12
        )

        assertEquals(5, report.topWeather.size)
        assertTrue(report.topWeather.all { it.count == 1 })
        assertTrue(report.topWeather.none { it.name.contains("unknown") })
        assertEquals(9, report.memoryCount)
        assertTrue(report.summary.contains("最常在「"))
    }

    @Test
    fun summaryWithoutMoodOrTagsStillReadsNaturally() {
        val report = MemoryReportCalculator.calculate(
            memories = listOf(
                memory(
                    date = LocalDate.of(2026, 12, 19),
                    hour = 10,
                    text = "只写了一点文字"
                )
            ),
            periodType = ReportPeriodType.MONTH,
            year = 2026,
            month = 12
        )

        assertTrue(report.summary.contains("写下了 1 条回忆，走过 1 个有记录的日子。"))
        assertTrue(report.summary.contains("最常在上午（09:00–12:00）提笔"))
        assertFalse(report.summary.contains("平均心情"))
        assertFalse(report.summary.contains("关键词"))
    }
}