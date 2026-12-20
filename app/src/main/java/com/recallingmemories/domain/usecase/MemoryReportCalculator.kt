package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.Attachment
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.MemoryReport
import com.recallingmemories.domain.model.ReportCountItem
import com.recallingmemories.domain.model.ReportMoodPoint
import com.recallingmemories.domain.model.ReportPeriodType
import com.recallingmemories.domain.model.ReportPhoto
import com.recallingmemories.domain.model.WeatherOptions
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * 年度 / 月度回忆报告计算：纯 Kotlin + java.time，可在 Default 线程执行并做单元测试。
 * 月度口径与时光页月度统计保持一致：按本地时区自然月统计记录数、记录天数与标签种类。
 */
object MemoryReportCalculator {

    private const val MAX_TOP_ITEMS = 5
    private const val MAX_PHOTOS = 9

    private data class TimeBucket(
        val label: String,
        val range: String,
        val startHour: Int,
        val endHour: Int
    )

    private val TIME_BUCKETS = listOf(
        TimeBucket("清晨", "05:00–09:00", 5, 9),
        TimeBucket("上午", "09:00–12:00", 9, 12),
        TimeBucket("下午", "12:00–18:00", 12, 18),
        TimeBucket("夜晚", "18:00–24:00", 18, 24),
        TimeBucket("深夜", "00:00–05:00", 0, 5)
    )

    private data class StampedMemory(
        val memory: Memory,
        val dateTime: LocalDateTime
    ) {
        val date: LocalDate get() = dateTime.toLocalDate()
    }

    fun calculate(
        memories: List<Memory>,
        periodType: ReportPeriodType,
        year: Int,
        month: Int? = null
    ): MemoryReport {
        val effectiveMonth = if (periodType == ReportPeriodType.MONTH) month else null
        val periodTitle = when (periodType) {
            ReportPeriodType.YEAR -> "${year} 年度"
            ReportPeriodType.MONTH -> "${year} 年 ${effectiveMonth ?: 1} 月"
        }
        val summaryTitle = when (periodType) {
            ReportPeriodType.YEAR -> "写给这一年的一句话"
            ReportPeriodType.MONTH -> "写给这个月的一句话"
        }
        val stamped = memories.mapNotNull { memory ->
            val dateTime = toLocalDateTime(memory.createdAt.time)
            val matches = when (periodType) {
                ReportPeriodType.YEAR -> dateTime.year == year
                ReportPeriodType.MONTH -> dateTime.year == year && dateTime.monthValue == effectiveMonth
            }
            if (matches) StampedMemory(memory, dateTime) else null
        }
        if (stamped.isEmpty()) {
            return MemoryReport(
                periodType = periodType,
                year = year,
                month = effectiveMonth,
                moodAxisCount = when (periodType) {
                    ReportPeriodType.YEAR -> 12
                    ReportPeriodType.MONTH -> effectiveMonth?.let { YearMonth.of(year, it).lengthOfMonth() } ?: 0
                },
                summaryTitle = summaryTitle,
                periodTitle = periodTitle
            )
        }

        val activeDays = stamped.map { it.date.toEpochDay() }.distinct().size
        val photoAttachments = stamped.flatMap { item ->
            item.memory.attachments.filter {
                (it.kind == Attachment.Kind.PHOTO || it.kind == Attachment.Kind.LIVE_PHOTO) &&
                    it.path.isNotBlank()
            }
        }
        val audioCount = stamped.sumOf { item ->
            item.memory.attachments.count { it.kind == Attachment.Kind.AUDIO }
        }
        val topTags = topTagItems(stamped.map { it.memory })
        val topPeople = topPeopleItems(stamped.map { it.memory })
        val topWeather = topWeatherItems(stamped.map { it.memory })
        val activeBucket = dominantTimeBucket(stamped)
        val mood = buildMoodSeries(stamped, periodType, year, effectiveMonth)
        val photos = buildPhotoWall(stamped)

        val baseReport = MemoryReport(
            periodType = periodType,
            year = year,
            month = effectiveMonth,
            memoryCount = stamped.size,
            activeDays = activeDays,
            photoCount = photoAttachments.size,
            audioCount = audioCount,
            activePeriodLabel = activeBucket?.first?.label,
            activePeriodRange = activeBucket?.first?.range,
            activePeriodShare = activeBucket?.let { (it.second * 100.0 / stamped.size).roundToInt() } ?: 0,
            topTags = topTags,
            topPeople = topPeople,
            topWeather = topWeather,
            moodPoints = mood.points,
            moodAxisCount = mood.axisCount,
            moodAverage = mood.averageScore,
            moodTotalCount = mood.totalCount,
            photos = photos,
            summaryTitle = summaryTitle,
            periodTitle = periodTitle
        )
        return baseReport.copy(
            summary = buildSummary(baseReport)
        )
    }

    private fun dominantTimeBucket(stamped: List<StampedMemory>): Pair<TimeBucket, Int>? {
        if (stamped.isEmpty()) return null
        val counts = IntArray(TIME_BUCKETS.size)
        stamped.forEach { item ->
            val hour = item.dateTime.hour
            val index = TIME_BUCKETS.indexOfFirst { hour >= it.startHour && hour < it.endHour }
            if (index >= 0) counts[index]++
        }
        var bestIndex = -1
        var bestCount = 0
        TIME_BUCKETS.indices.forEach { index ->
            if (counts[index] > bestCount) {
                bestIndex = index
                bestCount = counts[index]
            }
        }
        return if (bestIndex >= 0) TIME_BUCKETS[bestIndex] to bestCount else null
    }

    private fun topTagItems(memories: List<Memory>): List<ReportCountItem> {
        val counts = mutableMapOf<String, Int>()
        memories.forEach { memory ->
            memory.tags
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .forEach { tag -> counts[tag] = (counts[tag] ?: 0) + 1 }
        }
        return rankCounts(counts)
    }

    private fun topPeopleItems(memories: List<Memory>): List<ReportCountItem> {
        val counts = mutableMapOf<String, Int>()
        memories.forEach { memory ->
            memory.people
                .map { it.name.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .forEach { name -> counts[name] = (counts[name] ?: 0) + 1 }
        }
        return rankCounts(counts)
    }

    private fun topWeatherItems(memories: List<Memory>): List<ReportCountItem> {
        val counts = mutableMapOf<String, Int>()
        memories.forEach { memory ->
            val label = WeatherOptions.fromCode(memory.weatherIcon)?.displayText ?: return@forEach
            counts[label] = (counts[label] ?: 0) + 1
        }
        return rankCounts(counts)
    }

    private fun rankCounts(counts: Map<String, Int>): List<ReportCountItem> =
        counts.entries
            .sortedWith(
                compareByDescending<Map.Entry<String, Int>> { it.value }
                    .thenBy { it.key }
            )
            .take(MAX_TOP_ITEMS)
            .map { ReportCountItem(it.key, it.value) }

    private data class MoodResult(
        val points: List<ReportMoodPoint>,
        val axisCount: Int,
        val averageScore: Int?,
        val totalCount: Int
    )

    private fun buildMoodSeries(
        stamped: List<StampedMemory>,
        periodType: ReportPeriodType,
        year: Int,
        month: Int?
    ): MoodResult {
        val axisCount = when (periodType) {
            ReportPeriodType.YEAR -> 12
            ReportPeriodType.MONTH -> YearMonth.of(year, month ?: 1).lengthOfMonth()
        }
        val scored = stamped.mapNotNull { item ->
            val score = TimelineInsightsCalculator.moodScore(item.memory.moodTag)
                ?: return@mapNotNull null
            item to score
        }
        val grouped = when (periodType) {
            ReportPeriodType.YEAR -> scored.groupBy { it.first.dateTime.monthValue }
            ReportPeriodType.MONTH -> scored.groupBy { it.first.dateTime.dayOfMonth }
        }
        val points = grouped.toSortedMap().map { (key, items) ->
            val slot = when (periodType) {
                ReportPeriodType.YEAR -> key - 1
                ReportPeriodType.MONTH -> key - 1
            }
            ReportMoodPoint(
                slot = slot,
                score = items.map { it.second }.average().roundToInt(),
                label = when (periodType) {
                    ReportPeriodType.YEAR -> "${key}月"
                    ReportPeriodType.MONTH -> "${key}日"
                },
                count = items.size
            )
        }
        return MoodResult(
            points = points,
            axisCount = axisCount,
            averageScore = if (scored.isEmpty()) null else scored.map { it.second }.average().roundToInt(),
            totalCount = scored.size
        )
    }

    /**
     * 代表照片墙最多 9 张：优先为每条记忆挑 1 张封面（按记录时间倒序，保证照片来自不同回忆），
     * 仍有空位时再补充同一条记忆里的其他照片。
     */
    private fun buildPhotoWall(stamped: List<StampedMemory>): List<ReportPhoto> {
        val sorted = stamped.sortedByDescending { it.memory.createdAt.time }
        val selected = mutableListOf<ReportPhoto>()
        val extras = mutableListOf<ReportPhoto>()
        sorted.forEach { item ->
            val photos = item.memory.attachments
                .filter {
                    (it.kind == Attachment.Kind.PHOTO || it.kind == Attachment.Kind.LIVE_PHOTO) &&
                        it.path.isNotBlank()
                }
                .sortedBy { it.createdAt.time }
            if (photos.isEmpty()) return@forEach
            val coverPhoto = photos.first()
            if (selected.size < MAX_PHOTOS) {
                selected += ReportPhoto(
                    path = coverPhoto.path,
                    memoryId = item.memory.id.toString(),
                    createdAtMillis = item.memory.createdAt.time
                )
            }
            photos.drop(1).forEach { extra ->
                extras += ReportPhoto(
                    path = extra.path,
                    memoryId = item.memory.id.toString(),
                    createdAtMillis = item.memory.createdAt.time
                )
            }
        }
        if (selected.size < MAX_PHOTOS) {
            for (extra in extras) {
                if (selected.size >= MAX_PHOTOS) break
                selected += extra
            }
        }
        return selected.take(MAX_PHOTOS)
    }

    private fun buildSummary(report: MemoryReport): String {
        if (report.memoryCount == 0) return ""
        val periodWord = when (report.periodType) {
            ReportPeriodType.YEAR -> "${report.year} 年"
            ReportPeriodType.MONTH -> "${report.month ?: 1} 月"
        }
        val opening = "${periodWord}，你写下了 ${report.memoryCount} 条回忆，走过 ${report.activeDays} 个有记录的日子。"
        val details = buildList {
            report.topTags.firstOrNull()?.let { add("最常出现的关键词是「${it.name}」") }
            report.topPeople.firstOrNull()?.let { add("和「${it.name}」同行的时刻最多") }
            report.moodAverage?.let { add("平均心情 ${it} 分，${moodPhrase(it)}") }
            report.topWeather.firstOrNull()?.let { add("最常在「${it.name}」的日子提笔") }
            report.activePeriodLabel?.let { label ->
                val range = report.activePeriodRange?.let { "（$it）" }.orEmpty()
                add("最常在${label}${range}提笔")
            }
            if (report.photoCount > 0) add("收进了 ${report.photoCount} 张照片")
        }.take(5)
        val detailLine = if (details.isEmpty()) "" else details.joinToString("，") + "。"
        val closing = when (report.periodType) {
            ReportPeriodType.YEAR -> "愿这些被写下的瞬间，继续陪你往前走。"
            ReportPeriodType.MONTH -> "愿这个月的微光，照亮接下来的日子。"
        }
        return listOf(opening, detailLine, closing).filter { it.isNotEmpty() }.joinToString("")
    }

    private fun moodPhrase(average: Int): String = when {
        average >= 80 -> "明亮而热烈"
        average >= 65 -> "温柔而充实"
        average >= 45 -> "平和而踏实"
        average >= 30 -> "有些怅然，也被好好记下"
        else -> "带着一点低落，但你仍在认真生活"
    }

    private fun toLocalDateTime(epochMillis: Long): LocalDateTime =
        Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDateTime()
}