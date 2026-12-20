package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.WeatherOptions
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

    fun weatherLabel(memory: Memory): String? = WeatherOptions.displayText(memory.weatherIcon)

    /** 那年今日 Widget 元信息行：地点、天气与收藏标记合并展示，均为空时返回 null。 */
    fun detailLine(memory: Memory): String? = buildList {
        memory.locationName?.trim()?.takeIf { it.isNotEmpty() }?.let { add("📍 $it") }
        weatherLabel(memory)?.let { add(it) }
        if (memory.isFavorite) add("★ 收藏")
    }.joinToString(" · ").takeIf { it.isNotEmpty() }

    /** 快速记录 Widget 最近一条记忆的副标题。 */
    fun latestMeta(memory: Memory): String = buildList {
        add("最近一条")
        weatherLabel(memory)?.let { add(it) }
        if (memory.isFavorite) add("★ 收藏")
        add("点开查看")
    }.joinToString(" · ")
}
