package com.recallingmemories.service

import com.google.gson.JsonParser
import com.recallingmemories.domain.model.ExportContentOptions
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.MemoryMusic
import com.recallingmemories.domain.model.MusicPlatform
import com.recallingmemories.domain.model.MusicSourceKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class MusicExportTest {

    private val memoryWithMusic = Memory(
        id = java.util.UUID.fromString("00000000-0000-0000-0000-000000000001"),
        text = "傍晚听到了晴天",
        createdAt = Date(1_767_225_000_000L),
        music = MemoryMusic(
            title = "晴天",
            artist = "周杰伦",
            album = "叶惠美",
            platform = MusicPlatform.NETEASE,
            trackId = "186016",
            sourceKind = MusicSourceKind.NOW_PLAYING
        )
    )

    @Test
    fun jsonExporter_includesMusicObjectAndNullWhenAbsent() {
        val exporter = JsonExporter()
        val withMusicJson = exporter.export(
            memories = listOf(memoryWithMusic),
            options = ExportContentOptions()
        )
        val item = JsonParser.parseString(withMusicJson)
            .asJsonObject.getAsJsonArray("memories")[0].asJsonObject
        val music = item.getAsJsonObject("music")
        assertEquals("晴天", music.get("title").asString)
        assertEquals("周杰伦", music.get("artist").asString)
        assertEquals("叶惠美", music.get("album").asString)
        assertEquals("netease", music.get("platform").asString)
        assertEquals("186016", music.get("trackId").asString)
        assertEquals("now_playing", music.get("sourceKind").asString)

        val withoutMusicJson = exporter.export(
            memories = listOf(Memory(text = "没有背景音乐")),
            options = ExportContentOptions()
        )
        val noMusicItem = JsonParser.parseString(withoutMusicJson)
            .asJsonObject.getAsJsonArray("memories")[0].asJsonObject
        assertTrue(noMusicItem.get("music").isJsonNull)
    }

    @Test
    fun markdownExporter_includesBackgroundMusicLineWithPlatform() {
        val markdown = MarkdownExporter().export(memories = listOf(memoryWithMusic))
        assertTrue(markdown.contains("- 背景音乐：晴天 - 周杰伦（网易云音乐）"))
    }

    @Test
    fun markdownExporter_manualMusicOmitsPlatformSuffix() {
        val manual = Memory(
            id = java.util.UUID.fromString("00000000-0000-0000-0000-000000000002"),
            text = "手动选了一首歌",
            createdAt = Date(1_767_225_000_000L),
            music = MemoryMusic(title = "旅行的意义", artist = "陈绮贞")
        )
        val markdown = MarkdownExporter().export(memories = listOf(manual))
        assertTrue(markdown.contains("- 背景音乐：旅行的意义 - 陈绮贞"))
        assertTrue(!markdown.contains("背景音乐：旅行的意义 - 陈绮贞（"))
    }
}