package com.recallingmemories.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicRecommendationPolicyTest {

    private val sampleCatalog = listOf(
        SongCatalogEntry(
            id = "rain-night",
            title = "下雨天",
            artist = "南拳妈妈",
            themes = listOf("雨天", "夜晚", "离别"),
            keywords = listOf("下雨", "雨"),
            valence = 40,
            energy = 35
        ),
        SongCatalogEntry(
            id = "sunny",
            title = "晴天",
            artist = "周杰伦",
            themes = listOf("青春", "爱恋", "夏日"),
            keywords = listOf("晴天", "校园"),
            valence = 75,
            energy = 55
        ),
        SongCatalogEntry(
            id = "burn",
            title = "倔强",
            artist = "五月天",
            themes = listOf("热血", "青春"),
            keywords = listOf("加油", "倔强"),
            valence = 80,
            energy = 80
        ),
        SongCatalogEntry(
            id = "burn-2",
            title = "追梦赤子心",
            artist = "GALA",
            themes = listOf("热血", "青春"),
            keywords = listOf("梦想", "加油"),
            valence = 82,
            energy = 90
        ),
        SongCatalogEntry(
            id = "soft",
            title = "柔软",
            artist = "房东的猫",
            themes = listOf("治愈", "文艺"),
            keywords = listOf("安静", "柔软"),
            valence = 64,
            energy = 28
        )
    )

    @Test
    fun hasEnoughSignal_requiresMeaningfulTextOrExplicitMetadata() {
        assertFalse(MusicRecommendationPolicy.hasEnoughSignal(MusicRecommendationInput()))
        assertFalse(
            MusicRecommendationPolicy.hasEnoughSignal(
                MusicRecommendationInput(weatherCode = "rain", hourOfDay = 23)
            )
        )
        assertTrue(
            MusicRecommendationPolicy.hasEnoughSignal(
                MusicRecommendationInput(text = "今天下班路上看到很美的晚霞")
            )
        )
        assertTrue(
            MusicRecommendationPolicy.hasEnoughSignal(
                MusicRecommendationInput(text = "下雨")
            )
        )
        assertTrue(
            MusicRecommendationPolicy.hasEnoughSignal(
                MusicRecommendationInput(tags = listOf("夜晚"))
            )
        )
        assertTrue(
            MusicRecommendationPolicy.hasEnoughSignal(
                MusicRecommendationInput(moodPreset = "😌平静")
            )
        )
    }

    @Test
    fun recommend_rainyNightReturnsRainyThemeWithReason() {
        val result = MusicRecommendationPolicy.recommend(
            input = MusicRecommendationInput(
                text = "深夜又下起了小雨，一个人听着窗外的雨声发呆",
                tags = listOf("夜晚"),
                moodPreset = "🌙怅然",
                moodScore = 32f,
                weatherCode = "rain",
                hourOfDay = 23
            ),
            catalog = sampleCatalog,
            limit = 3
        )

        assertEquals(3, result.size)
        assertEquals("rain-night", result.first().song.id)
        assertTrue(result.all { it.reason.isNotBlank() })
        assertTrue(result.any { it.song.themes.contains("雨天") })
    }

    @Test
    fun recommend_excitedMoodPrefersHighEnergySongs() {
        val result = MusicRecommendationPolicy.recommend(
            input = MusicRecommendationInput(
                text = "今天比赛赢了，太开心了",
                moodPreset = "🔥激动",
                moodScore = 95f
            ),
            catalog = sampleCatalog,
            limit = 3
        )

        assertTrue(result.isNotEmpty())
        assertTrue(result.first().song.themes.contains("热血"))
        assertTrue(result.first().reason.contains("激动"))
    }

    @Test
    fun recommend_directlyMentionedSongRanksFirstWithExplainableReason() {
        val result = MusicRecommendationPolicy.recommend(
            input = MusicRecommendationInput(text = "傍晚突然很想听晴天这首歌"),
            catalog = sampleCatalog,
            limit = 3
        )

        assertTrue(result.isNotEmpty())
        assertEquals("sunny", result.first().song.id)
        assertEquals("文字里提到了这首歌", result.first().reason)
    }

    @Test
    fun recommend_tagSignalCanDriveRecommendationWithoutLongText() {
        val result = MusicRecommendationPolicy.recommend(
            input = MusicRecommendationInput(tags = listOf("治愈")),
            catalog = sampleCatalog,
            limit = 3
        )

        assertTrue(result.isNotEmpty())
        assertEquals("soft", result.first().song.id)
        assertTrue(result.first().reason.contains("治愈"))
    }

    @Test
    fun recommend_isStableAndAvoidsDuplicateArtistsWhenPossible() {
        val duplicateArtistCatalog = listOf(
            SongCatalogEntry(id = "a1", title = "热血一", artist = "同一人", themes = listOf("热血"), valence = 80, energy = 80),
            SongCatalogEntry(id = "a2", title = "热血二", artist = "同一人", themes = listOf("热血"), valence = 80, energy = 80),
            SongCatalogEntry(id = "b1", title = "青春", artist = "另一个人", themes = listOf("青春"), valence = 75, energy = 60),
            SongCatalogEntry(id = "c1", title = "日常", artist = "第三个人", themes = listOf("日常"), valence = 65, energy = 45)
        )
        val input = MusicRecommendationInput(text = "今天真的好激动，充满能量", moodPreset = "🔥激动")
        val first = MusicRecommendationPolicy.recommend(input, duplicateArtistCatalog, limit = 3)
        val second = MusicRecommendationPolicy.recommend(input, duplicateArtistCatalog, limit = 3)

        assertEquals(first.map { it.song.id }, second.map { it.song.id })
        assertEquals(first.map { it.song.id }.distinct().size, 3)
        assertEquals("同一人", first.first().song.artist)
        assertNotEquals("a2", first[1].song.id)
        assertEquals(3, first.map { it.song.artist }.distinct().size)
    }

    @Test
    fun recommend_emptyCatalogOrInsufficientSignalReturnsEmpty() {
        assertTrue(
            MusicRecommendationPolicy.recommend(
                input = MusicRecommendationInput(text = "今天很开心"),
                catalog = emptyList(),
                limit = 3
            ).isEmpty()
        )
        assertTrue(
            MusicRecommendationPolicy.recommend(
                input = MusicRecommendationInput(weatherCode = "rain", hourOfDay = 22),
                catalog = sampleCatalog,
                limit = 3
            ).isEmpty()
        )
    }

    @Test
    fun policyCoversAllCatalogThemes() {
        assertEquals(16, MusicRecommendationPolicy.themes.distinct().size)
    }
}