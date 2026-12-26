package com.recallingmemories.domain.model

import com.google.gson.Gson
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.service.DraftService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date
import java.util.UUID

class MemoryMusicTest {

    @Test
    fun manualParser_parsesTitleAndArtistWithCommonSeparators() {
        val hyphen = MusicManualInputParser.parse(" 晴天 - 周杰伦 ")
        assertEquals("晴天", hyphen?.title)
        assertEquals("周杰伦", hyphen?.artist)
        assertEquals(MusicPlatform.MANUAL, hyphen?.platform)
        assertEquals(MusicSourceKind.MANUAL, hyphen?.sourceKind)

        val dash = MusicManualInputParser.parse("稻香—周杰伦")
        assertEquals("稻香", dash?.title)
        assertEquals("周杰伦", dash?.artist)
    }

    @Test
    fun manualParser_withoutSeparatorUsesWholeInputAsTitle() {
        val parsed = MusicManualInputParser.parse(" 旅行的意义 ")
        assertEquals("旅行的意义", parsed?.title)
        assertEquals("", parsed?.artist)
        assertNull(MusicManualInputParser.parse("   "))
    }

    @Test
    fun platform_mapsKnownPackagesAndRawValues() {
        assertEquals(MusicPlatform.NETEASE, MusicPlatform.fromPackage("com.netease.cloudmusic"))
        assertEquals(MusicPlatform.QQ, MusicPlatform.fromPackage("com.tencent.qqmusic"))
        assertEquals(MusicPlatform.KUGOU, MusicPlatform.fromPackage("com.kugou.android"))
        assertEquals(MusicPlatform.SODA, MusicPlatform.fromPackage("com.luna.music"))
        assertNull(MusicPlatform.fromPackage("com.example.player"))
        assertEquals(MusicPlatform.NETEASE, MusicPlatform.fromRaw("netease"))
        assertEquals(MusicPlatform.MANUAL, MusicPlatform.fromRaw("unknown"))
        assertEquals(MusicPlatform.streamingPlatforms.size, 4)
    }

    @Test
    fun memoryMusic_formatsSearchQueryAndDisplayLine() {
        val music = MemoryMusic(title = " 晴天 ", artist = " 周杰伦 ")
        assertEquals("晴天 周杰伦", music.searchQuery())
        assertEquals("晴天 - 周杰伦", music.displayLine())
        assertEquals("晴天", MemoryMusic(title = "晴天").displayLine())
    }

    @Test
    fun mapper_roundTripsMusicFields() {
        val original = Memory(
            id = UUID.randomUUID(),
            text = "傍晚听到了晴天",
            createdAt = Date(1_700_000_000_000L),
            music = MemoryMusic(
                title = " 晴天 ",
                artist = " 周杰伦 ",
                album = " 叶惠美 ",
                platform = MusicPlatform.NETEASE,
                trackId = "186016",
                artworkPath = "cover_186016.jpg",
                sourceKind = MusicSourceKind.NOW_PLAYING
            )
        )

        val entity = MemoryMapper.toEntity(original)
        assertEquals("晴天", entity.musicTitle)
        assertEquals("周杰伦", entity.musicArtist)
        assertEquals("叶惠美", entity.musicAlbum)
        assertEquals("netease", entity.musicPlatform)
        assertEquals("186016", entity.musicTrackId)
        assertEquals("cover_186016.jpg", entity.musicArtworkPath)
        assertEquals("now_playing", entity.musicSourceKind)

        val restored = MemoryMapper.toDomain(entity)
        assertNotNull(restored.music)
        assertEquals("晴天", restored.music?.title)
        assertEquals("周杰伦", restored.music?.artist)
        assertEquals("叶惠美", restored.music?.album)
        assertEquals(MusicPlatform.NETEASE, restored.music?.platform)
        assertEquals("186016", restored.music?.trackId)
        assertEquals("cover_186016.jpg", restored.music?.artworkPath)
        assertEquals(MusicSourceKind.NOW_PLAYING, restored.music?.sourceKind)
    }

    @Test
    fun mapper_blankTitleDecodesToNullAndUnknownPlatformFallsBackToManual() {
        assertNull(MemoryMapper.decodeMusic("  ", "周杰伦", null, "netease", null, null, null))
        val decoded = MemoryMapper.decodeMusic("晴天", "周杰伦", "", "mystery", "", "", "mystery")
        assertEquals(MusicPlatform.MANUAL, decoded?.platform)
        assertEquals(MusicSourceKind.MANUAL, decoded?.sourceKind)
        assertNull(decoded?.album)
        assertNull(decoded?.trackId)
        assertNull(decoded?.artworkPath)
    }

    @Test
    fun draftState_musicMakesDraftNonEmptyAndOldJsonWithoutMusicStillDeserializes() {
        val musicOnly = DraftService.DraftState(
            music = MemoryMusic(title = "晴天", artist = "周杰伦", platform = MusicPlatform.QQ)
        )
        assertFalse(musicOnly.isEmpty)
        assertTrue(DraftService.DraftState().isEmpty)

        val gson = Gson()
        val restored = gson.fromJson(gson.toJson(musicOnly), DraftService.DraftState::class.java)
        assertEquals("晴天", restored.music?.title)
        assertEquals(MusicPlatform.QQ, restored.music?.platform)
        assertFalse(restored.isEmpty)

        // 旧版草稿 JSON 没有 music 字段，应默认为 null 且不破坏既有判空逻辑。
        val legacyJson = """{"text":"旧草稿","tags":["夜晚"],"moodScore":50.0,"anchorEdited":false}"""
        val legacy = gson.fromJson(legacyJson, DraftService.DraftState::class.java)
        assertNull(legacy.music)
        assertEquals("旧草稿", legacy.text)
        assertFalse(legacy.isEmpty)
    }
}