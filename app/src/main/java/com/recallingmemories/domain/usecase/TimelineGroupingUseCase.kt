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

        val cal = Calendar.getInstance()
        val now = Date()
        val buckets = mutableMapOf<String, Pair<Date, MutableList<Memory>>>()

        for (memory in memories) {
            val key = bucketKey(memory.createdAt, now, cal)
            val existing = buckets[key]
            if (existing != null) {
                existing.second.add(memory)
                if (memory.createdAt > existing.first) {
                    buckets[key] = memory.createdAt to existing.second
                }
            } else {
                buckets[key] = memory.createdAt to mutableListOf(memory)
            }
        }

        return buckets.map { (title, pair) ->
            MemoryGroup(title = title, items = pair.second, representative = pair.first)
        }.sortedByDescending { it.representative }
    }

    private fun bucketKey(date: Date, now: Date, cal: Calendar): String {
        if (cal.isSameDay(date, now)) return "今天"

        val yesterday = Calendar.getInstance().apply { time = now; add(Calendar.DAY_OF_MONTH, -1) }
        if (cal.isSameDay(date, yesterday.time)) return "昨天"

        if (isSameWeek(date, now, cal)) return "本周"

        val memCal = Calendar.getInstance().apply { time = date }
        val nowCal = Calendar.getInstance().apply { time = now }
        if (memCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
            memCal.get(Calendar.MONTH) == nowCal.get(Calendar.MONTH)) {
            return "本月"
        }

        if (memCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR)) {
            return monthFormat.format(date)
        }

        return yearMonthFormat.format(date)
    }

    private fun Calendar.isSameDay(date1: Date, date2: Date): Boolean {
        val cal1 = Calendar.getInstance().apply { time = date1 }
        val cal2 = Calendar.getInstance().apply { time = date2 }
        return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
            cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR)
    }

    private fun isSameWeek(date1: Date, date2: Date, cal: Calendar): Boolean {
        val cal1 = Calendar.getInstance().apply { time = date1 }
        val cal2 = Calendar.getInstance().apply { time = date2 }
        // 用 weekYear（周所属年）而非 Calendar.YEAR，避免跨年同一周
        // （如 12/30 与次年 1/1）被拆成两组。
        return cal1.get(Calendar.WEEK_OF_YEAR) == cal2.get(Calendar.WEEK_OF_YEAR) &&
            cal1.getWeekYear() == cal2.getWeekYear()
    }
}
