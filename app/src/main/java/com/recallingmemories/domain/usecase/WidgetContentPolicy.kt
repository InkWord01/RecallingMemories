package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.Memory
import java.time.Instant
import java.time.ZoneId
import java.util.Date

/** Widget 展示用纯计算：最近一条记忆、日期标签与年份差。 */
object WidgetContentPolicy {

    fun latest(memories: List<Memory>): Memory? =
        memories.maxByOrNull { it.createdAt.time }

    fun todayLabel(nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val date = Instant.ofEpochMilli(nowMillis).atZone(zone)
        return "${date.monthValue}月${date.dayOfMonth}日"
    }

    fun yearsAgo(createdAt: Date, nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Int {
        val createdYear = Instant.ofEpochMilli(createdAt.time).atZone(zone).year
        val nowYear = Instant.ofEpochMilli(nowMillis).atZone(zone).year
        return (nowYear - createdYear).coerceAtLeast(0)
    }
}
