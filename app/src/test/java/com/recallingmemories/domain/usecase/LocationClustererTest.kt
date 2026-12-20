package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.Memory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date
import java.util.UUID

class LocationClustererTest {

    private fun memory(
        text: String,
        locationName: String? = null,
        latitude: Double? = null,
        longitude: Double? = null,
        createdAt: Long = 1_000L
    ) = Memory(
        id = UUID.randomUUID(),
        text = text,
        createdAt = Date(createdAt),
        locationName = locationName,
        latitude = latitude,
        longitude = longitude
    )

    @Test
    fun `same normalized name merges into one cluster with averaged coordinates`() {
        val first = memory("第一次", "南京市 · 玄武湖", 31.2300, 121.4700, 1_000L)
        val second = memory("第二次", " 南京市·玄武湖 ", 31.2320, 121.4720, 2_000L)

        val groups = LocationClusterer.cluster(listOf(first, second))

        assertEquals(1, groups.size)
        val group = groups.first()
        assertEquals("南京市 · 玄武湖", group.title)
        assertEquals(31.2310, group.latitude, 0.000001)
        assertEquals(121.4710, group.longitude, 0.000001)
        assertEquals(listOf(second, first), group.memories)
    }

    @Test
    fun `different names stay separate even at nearby coordinates`() {
        val a = memory("a", "玄武湖", 31.2300, 121.4700)
        val b = memory("b", "鸡鸣寺", 31.2301, 121.4701)

        val groups = LocationClusterer.cluster(listOf(a, b))

        assertEquals(2, groups.size)
        assertEquals(setOf("玄武湖", "鸡鸣寺"), groups.map { it.title }.toSet())
    }

    @Test
    fun `unnamed memories group by rounded coordinate bucket`() {
        val a = memory("a", null, 31.23004, 121.47004)
        val b = memory("b", null, 31.23002, 121.47001)
        val c = memory("c", null, 31.2500, 121.4900)

        val groups = LocationClusterer.cluster(listOf(a, b, c))

        assertEquals(2, groups.size)
        val merged = groups.first { it.memories.size == 2 }
        assertEquals("31.2300, 121.4700", merged.title)
        assertEquals(2, merged.memories.size)
        assertEquals("31.2500, 121.4900", groups.first { it.memories.size == 1 }.title)
    }

    @Test
    fun `unlocated returns memories with missing or invalid coordinates sorted newest first`() {
        val noCoords = memory("只有文字地点", "上海", createdAt = 1_000L)
        val onlyLat = memory("只有纬度", null, latitude = 31.2, longitude = null, createdAt = 3_000L)
        val invalid = memory("非法坐标", "某地", latitude = 120.0, longitude = 121.0, createdAt = 2_000L)
        val located = memory("正常坐标", "玄武湖", 31.23, 121.47, createdAt = 4_000L)

        val unlocated = LocationClusterer.unlocated(listOf(noCoords, onlyLat, invalid, located))

        assertEquals(listOf(onlyLat, invalid, noCoords), unlocated)
        assertTrue(unlocated.none { it.id == located.id })
    }

    @Test
    fun `search matches normalized location title and keeps original order`() {
        val xuanwu = memory("a", "南京市 · 玄武湖", 31.23, 121.47)
        val jiming = memory("b", "南京 鸡鸣寺", 31.24, 121.48)
        val shanghai = memory("c", "上海外滩", 31.24, 121.49)
        val groups = LocationClusterer.cluster(listOf(xuanwu, jiming, shanghai))

        assertEquals(3, LocationClusterer.search(groups, "   ").size)
        assertEquals(listOf("南京市 · 玄武湖"), LocationClusterer.search(groups, " 玄武 ").map { it.title })
        assertEquals(2, LocationClusterer.search(groups, "南京").size)
        assertTrue(LocationClusterer.search(groups, "不存在的湖").isEmpty())
        assertTrue(LocationClusterer.matchesQuery("A 地点", "a地"))
        assertTrue(LocationClusterer.matchesQuery("A 地点", ""))
    }

    @Test
    fun `searchUnlocated matches text and raw location case-insensitively`() {
        val shanghai = memory("只有文字地点", "上海外滩", createdAt = 1_000L)
        val dinner = memory("和朋友吃饭", null, createdAt = 2_000L)
        val work = memory("写代码", "软件大道", createdAt = 3_000L)
        val list = LocationClusterer.unlocated(listOf(shanghai, dinner, work))

        assertEquals(list, LocationClusterer.searchUnlocated(list, "   "))
        assertEquals(listOf(dinner), LocationClusterer.searchUnlocated(list, "吃饭"))
        assertEquals(listOf(shanghai), LocationClusterer.searchUnlocated(list, "上海"))
        assertEquals(listOf(dinner), LocationClusterer.searchUnlocated(list, "朋友 吃饭"))
        assertTrue(LocationClusterer.searchUnlocated(list, "上海 吃饭").isEmpty())
        assertTrue(LocationClusterer.searchUnlocated(list, "不存在").isEmpty())
    }

    @Test
    fun `normalizeEditableName trims collapses whitespace and rejects blank`() {
        assertEquals("南京 玄武湖", LocationClusterer.normalizeEditableName("  南京   玄武湖  "))
        assertEquals("玄武湖", LocationClusterer.normalizeEditableName("玄武湖"))
        assertEquals(null, LocationClusterer.normalizeEditableName("   "))
        assertEquals(null, LocationClusterer.normalizeEditableName("\n\t"))
    }

    @Test
    fun `clusters sort by memory count desc then title asc`() {
        val singleB = memory("b", "B 地点", 31.0, 121.0)
        val singleA = memory("a", "A 地点", 32.0, 122.0)
        val multi1 = memory("m1", "热点", 33.0, 123.0, 1_000L)
        val multi2 = memory("m2", "热点", 33.0, 123.0, 2_000L)

        val groups = LocationClusterer.cluster(listOf(singleB, singleA, multi1, multi2))

        assertEquals(listOf("热点", "A 地点", "B 地点"), groups.map { it.title })
        assertEquals(2, groups.first().memories.size)
    }
}