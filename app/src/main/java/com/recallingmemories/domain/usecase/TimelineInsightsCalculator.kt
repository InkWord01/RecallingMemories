package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.Memory
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.roundToInt

/** 情绪趋势图上的一个节点：按天或按周聚合，点击后打开该节点对应的最近一条记录。 */
data class MoodTrendPoint(
    val slot: Int,
    val score: Int,
    val label: String,
    val memoryId: String,
    val count: Int
)

data class MoodTrendSeries(
    val axisCount: Int = 0,
    val points: List<MoodTrendPoint> = emptyList(),
    val averageScore: Int? = null,
    val totalCount: Int = 0
)

data class TimelineInsights(
    val dayCounts: Map<Int, Int> = emptyMap(),
    val monthMood: MoodTrendSeries = MoodTrendSeries(),
    val weekMood: MoodTrendSeries = MoodTrendSeries(),
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val yearDayCounts: Map<Long, Int> = emptyMap(),
    val yearTotal: Int = 0,
    val yearActiveDays: Int = 0
)

/**
 * 时光页洞察计算：月历每天记录数、情绪趋势（按日/按周）、连续记录天数与年度活跃热力。
 * 全部为纯 Kotlin + java.time，便于单元测试，且不依赖 Android 框架或第三方图表库。
 */
object TimelineInsightsCalculator {

    /** 旧版纯文字心情与新版带 emoji 预设的指数映射，用于把 moodTag 估算成 0..100 的情绪分。 */
    private val SCORE_BY_MOOD: Map<String, Int> = mapOf(
        "🔥激动" to 92,
        "💡顿悟" to 85,
        "🌿温柔" to 72,
        "😌平静" to 50,
        "🌙怅然" to 28,
        "愉悦" to 90,
        "舒畅" to 70,
        "平静" to 50,
        "忧郁" to 30,
        "低落" to 10,
        "激动" to 92,
        "顿悟" to 85,
        "温柔" to 72,
        "怅然" to 28
    )

    fun moodScore(tag: String?): Int? {
        val normalized = tag?.trim().orEmpty()
        if (normalized.isEmpty()) return null
        SCORE_BY_MOOD[normalized]?.let { return it }
        // 兼容「😌 平静」这类带空格写法或自定义描述中包含标准心情词的情况。
        val compact = normalized.replace(" ", "")
        SCORE_BY_MOOD[compact]?.let { return it }
        return SCORE_BY_MOOD.entries
            .firstOrNull { (key, _) -> compact.contains(key) || key.contains(compact) }
            ?.value
    }

    fun dayCountsInMonth(memories: List<Memory>, year: Int, month: Int): Map<Int, Int> =
        memories.asSequence()
            .map { toLocalDate(it.createdAt.time) }
            .filter { it.year == year && it.monthValue == month }
            .groupingBy { it.dayOfMonth }
            .eachCount()

    fun monthMoodSeries(memories: List<Memory>, year: Int, month: Int): MoodTrendSeries {
        val scored = scoredInMonth(memories, year, month)
        val axisCount = YearMonth.of(year, month).lengthOfMonth()
        val points = scored
            .groupBy { it.date.dayOfMonth }
            .toSortedMap()
            .map { (day, items) ->
                val latest = items.maxByOrNull { it.memory.createdAt.time }!!.memory
                MoodTrendPoint(
                    slot = day - 1,
                    score = items.map { it.score }.average().roundToInt(),
                    label = "${month}月${day}日",
                    memoryId = latest.id.toString(),
                    count = items.size
                )
            }
        return MoodTrendSeries(
            axisCount = axisCount,
            points = points,
            averageScore = scored.averageScoreOrNull(),
            totalCount = scored.size
        )
    }

    fun weekMoodSeries(memories: List<Memory>, year: Int, month: Int): MoodTrendSeries {
        val scored = scoredInMonth(memories, year, month)
        val daysInMonth = YearMonth.of(year, month).lengthOfMonth()
        val axisCount = (daysInMonth + 6) / 7
        val points = scored
            .groupBy { (it.date.dayOfMonth - 1) / 7 }
            .toSortedMap()
            .map { (weekSlot, items) ->
                val latest = items.maxByOrNull { it.memory.createdAt.time }!!.memory
                MoodTrendPoint(
                    slot = weekSlot,
                    score = items.map { it.score }.average().roundToInt(),
                    label = "第${weekSlot + 1}周",
                    memoryId = latest.id.toString(),
                    count = items.size
                )
            }
        return MoodTrendSeries(
            axisCount = axisCount,
            points = points,
            averageScore = scored.averageScoreOrNull(),
            totalCount = scored.size
        )
    }

    /**
     * 当前连续记录天数：
     * 今天有记录则从今天往前数；今天还没记录但昨天有记录时，连续状态仍保留并从昨天往前数；
     * 两天都没有记录则为 0。
     */
    fun currentStreak(activeDays: Set<LocalDate>, today: LocalDate): Int {
        val start = when {
            today in activeDays -> today
            today.minusDays(1) in activeDays -> today.minusDays(1)
            else -> return 0
        }
        var count = 0
        var cursor = start
        while (cursor in activeDays) {
            count++
            cursor = cursor.minusDays(1)
        }
        return count
    }

    /** 历史最长连续记录天数（跨月/跨年连续也会正确累计）。 */
    fun longestStreak(activeDays: Collection<LocalDate>): Int {
        if (activeDays.isEmpty()) return 0
        val sorted = activeDays.distinct().sorted()
        var longest = 1
        var run = 1
        for (index in 1 until sorted.size) {
            run = if (sorted[index] == sorted[index - 1].plusDays(1)) run + 1 else 1
            if (run > longest) longest = run
        }
        return longest
    }

    fun yearDayCounts(memories: List<Memory>, year: Int): Map<Long, Int> =
        memories.asSequence()
            .map { toLocalDate(it.createdAt.time) }
            .filter { it.year == year }
            .groupingBy { it.toEpochDay() }
            .eachCount()

    fun calculate(
        memories: List<Memory>,
        year: Int,
        month: Int,
        today: LocalDate = LocalDate.now()
    ): TimelineInsights {
        val activeDays = memories.map { toLocalDate(it.createdAt.time) }.toSet()
        val yearCounts = yearDayCounts(memories, year)
        return TimelineInsights(
            dayCounts = dayCountsInMonth(memories, year, month),
            monthMood = monthMoodSeries(memories, year, month),
            weekMood = weekMoodSeries(memories, year, month),
            currentStreak = currentStreak(activeDays, today),
            longestStreak = longestStreak(activeDays),
            yearDayCounts = yearCounts,
            yearTotal = yearCounts.values.sum(),
            yearActiveDays = yearCounts.size
        )
    }

    private data class ScoredMemory(
        val memory: Memory,
        val date: LocalDate,
        val score: Int
    )

    private fun scoredInMonth(memories: List<Memory>, year: Int, month: Int): List<ScoredMemory> =
        memories.mapNotNull { memory ->
            val date = toLocalDate(memory.createdAt.time)
            if (date.year != year || date.monthValue != month) return@mapNotNull null
            val score = moodScore(memory.moodTag) ?: return@mapNotNull null
            ScoredMemory(memory = memory, date = date, score = score)
        }

    private fun List<ScoredMemory>.averageScoreOrNull(): Int? =
        if (isEmpty()) null else map { it.score }.average().roundToInt()

    private fun toLocalDate(epochMillis: Long): LocalDate =
        Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDate()
}