package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.Memory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Date
import java.util.UUID

class WidgetContentPolicyTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    private fun millisOf(y: Int, m: Int, d: Int): Long =
        LocalDateTime.of(y, m, d, 12, 0).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun latestReturnsNewestAndNullWhenEmpty() {
        val old = Memory(id = UUID.randomUUID(), text = "旧", createdAt = Date(millisOf(2024, 6, 1)))
        val new = Memory(id = UUID.randomUUID(), text = "新", createdAt = Date(millisOf(2026, 6, 1)))
        assertEquals(new.id, WidgetContentPolicy.latest(listOf(old, new))?.id)
        assertNull(WidgetContentPolicy.latest(emptyList()))
    }

    @Test
    fun todayLabelFormatsChineseMonthAndDay() {
        assertEquals("12月20日", WidgetContentPolicy.todayLabel(millisOf(2026, 12, 20), zone))
        assertEquals("1月5日", WidgetContentPolicy.todayLabel(millisOf(2026, 1, 5), zone))
    }

    @Test
    fun detailLineCombinesLocationWeatherFavoriteAndLatestMeta() {
        val memory = Memory(locationName = " 玄武湖 ", weatherIcon = "sunny", isFavorite = true)
        assertEquals("📍 玄武湖 · ☀️ 晴 · ★ 收藏", WidgetContentPolicy.detailLine(memory))
        assertEquals(
            "☀️ 晴 · ★ 收藏",
            WidgetContentPolicy.detailLine(Memory(weatherIcon = "sunny", isFavorite = true))
        )
        assertNull(WidgetContentPolicy.detailLine(Memory(locationName = " ", weatherIcon = "unknown")))
        assertEquals(
            "最近一条 · ☀️ 晴 · ★ 收藏 · 点开查看",
            WidgetContentPolicy.latestMeta(memory)
        )
        assertEquals("最近一条 · 点开查看", WidgetContentPolicy.latestMeta(Memory()))
    }

    @Test
    fun yearsAgoCountsCalendarYearsAndNeverNegative() {
        val created = Date(millisOf(2023, 12, 20))
        assertEquals(3, WidgetContentPolicy.yearsAgo(created, millisOf(2026, 12, 20), zone))
        assertEquals(0, WidgetContentPolicy.yearsAgo(created, millisOf(2023, 12, 20), zone))
        assertEquals(0, WidgetContentPolicy.yearsAgo(created, millisOf(2022, 1, 1), zone))
    }
}
