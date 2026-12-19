package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.Memory
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.inject.Inject

data class MemoryGroup(
    val title: String,
    val items: List<Memory>,
    val representative: Date
)

class TimelineGroupingUseCase @Inject constructor() {
    // 缓存 SimpleDateFormat，避免每条记忆都 new（原实现在 bucketKey 里循环创建）。
    private val monthFormat = SimpleDateFormat("M 月", Locale.CHINA)
    private val yearMonthFormat = SimpleDateFormat("yyyy 年 M 月", Locale.CHINA)

    operator fun invoke(memories: List<Memory>): List<MemoryGroup> {
        if (memories.isEmpty()) return emptyList()

        // 预先计算「今天/昨天/本周/本月/今年」边界，循环内复用同一个 Calendar，
        // 把每条记忆的多次 Calendar 分配降到 0，万条数据分组仍为毫秒级。
        val nowCal = Calendar.getInstance()
        val todayYear = nowCal.get(Calendar.YEAR)
        val todayDayOfYear = nowCal.get(Calendar.DAY_OF_YEAR)
        val yesterdayCal = (nowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
        val yesterdayYear = yesterdayCal.get(Calendar.YEAR)
        val yesterdayDayOfYear = yesterdayCal.get(Calendar.DAY_OF_YEAR)
        val weekYear = nowCal.getWeekYear()
        val weekOfYear = nowCal.get(Calendar.WEEK_OF_YEAR)
        val month = nowCal.get(Calendar.MONTH)
        val memCal = Calendar.getInstance()

        val buckets = LinkedHashMap<String, Pair<Date, MutableList<Memory>>>()
        for (memory in memories) {
            val date = memory.createdAt
            memCal.time = date
            val y = memCal.get(Calendar.YEAR)
            val day = memCal.get(Calendar.DAY_OF_YEAR)
            val key = when {
                y == todayYear && day == todayDayOfYear -> "今天"
                y == yesterdayYear && day == yesterdayDayOfYear -> "昨天"
                memCal.getWeekYear() == weekYear && memCal.get(Calendar.WEEK_OF_YEAR) == weekOfYear -> "本周"
                y == todayYear && memCal.get(Calendar.MONTH) == month -> "本月"
                y == todayYear -> monthFormat.format(date)
                else -> yearMonthFormat.format(date)
            }
            val existing = buckets[key]
            if (existing != null) {
                existing.second.add(memory)
                if (date > existing.first) {
                    buckets[key] = date to existing.second
                }
            } else {
                buckets[key] = date to mutableListOf(memory)
            }
        }

        return buckets.map { (title, pair) ->
            MemoryGroup(title = title, items = pair.second, representative = pair.first)
        }.sortedByDescending { it.representative }
    }
}
