package com.recallingmemories.service

import com.google.gson.JsonParser
import com.recallingmemories.domain.model.Attachment
import com.recallingmemories.domain.model.ExportContentOptions
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.Person
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class JsonExporterTest {

    private val exporter = JsonExporter()

    @Test
    fun exportsStructuredJsonWithRelativeAttachmentPaths() {
        val exportedAt = Date(1_767_225_600_000L)
        val memory = Memory(
            text = "海边的\"一天\"\n很安静",
            createdAt = Date(1_767_225_000_000L),
            locationName = "青岛 · 栈桥",
            latitude = 36.06,
            longitude = 120.31,
            moodTag = "平静",
            weatherIcon = "sunny",
            tags = listOf("旅行", "海边"),
            people = listOf(Person(name = "小明")),
            attachments = listOf(
                Attachment(kind = Attachment.Kind.PHOTO, path = "photo.jpg"),
                Attachment(kind = Attachment.Kind.AUDIO, path = "voice.m4a", duration = 12.5)
            )
        )

        val json = exporter.export(
            memories = listOf(memory),
            options = ExportContentOptions(),
            filesDir = "/data/user/0/com.recallingmemories/files",
            exportedAt = exportedAt
        )
        val root = JsonParser.parseString(json).asJsonObject

        assertEquals(1, root.get("formatVersion").asInt)
        assertEquals(1, root.get("stats").asJsonObject.get("memoryCount").asInt)
        assertEquals("小明", root.getAsJsonArray("people")[0].asJsonObject.get("name").asString)
        assertEquals("旅行", root.getAsJsonArray("tags")[0].asJsonObject.get("name").asString)

        val item = root.getAsJsonArray("memories")[0].asJsonObject
        assertEquals("海边的\"一天\"\n很安静", item.get("text").asString)
        assertEquals("sunny", item.getAsJsonObject("weather").get("code").asString)
        assertEquals("晴", item.getAsJsonObject("weather").get("label").asString)
        assertEquals("青岛 · 栈桥", item.get("location").asJsonObject.get("name").asString)
        assertEquals("小明", item.getAsJsonArray("people")[0].asJsonObject.get("name").asString)
        val attachments = item.getAsJsonArray("attachments")
        assertEquals(2, attachments.size())
        assertEquals("photo", attachments[0].asJsonObject.get("kind").asString)
        assertEquals("Attachments/photo.jpg", attachments[0].asJsonObject.get("relativePath").asString)
        assertEquals("audio", attachments[1].asJsonObject.get("kind").asString)
        assertEquals("Attachments/voice.m4a", attachments[1].asJsonObject.get("relativePath").asString)
        assertEquals(12.5, attachments[1].asJsonObject.get("durationSeconds").asDouble, 0.0001)
    }

    @Test
    fun favoritesOnlyExportsOnlyFavoritesAndWritesFlag() {
        val favorite = Memory(text = "收藏的", isFavorite = true)
        val normal = Memory(text = "普通的", isFavorite = false)
        val json = exporter.export(
            memories = listOf(favorite, normal),
            options = ExportContentOptions(favoritesOnly = true)
        )
        val root = JsonParser.parseString(json).asJsonObject
        assertTrue(root.get("options").asJsonObject.get("favoritesOnly").asBoolean)
        assertEquals(1, root.get("stats").asJsonObject.get("favoriteCount").asInt)
        assertEquals(1, root.getAsJsonArray("memories").size())
        val item = root.getAsJsonArray("memories")[0].asJsonObject
        assertEquals("收藏的", item.get("text").asString)
        assertTrue(item.get("isFavorite").asBoolean)
    }

    @Test
    fun respectsExportContentOptionsAcrossAllFields() {
        val memory = Memory(
            text = "一条记忆",
            createdAt = Date(1_700_000_000_000L),
            locationName = "南京",
            latitude = 32.0,
            longitude = 118.7,
            tags = listOf("生活"),
            people = listOf(Person(name = "小红")),
            attachments = listOf(
                Attachment(kind = Attachment.Kind.PHOTO, path = "p.jpg"),
                Attachment(kind = Attachment.Kind.AUDIO, path = "a.m4a")
            )
        )

        val json = exporter.export(
            memories = listOf(memory),
            options = ExportContentOptions(
                includePhotos = false,
                includeAudio = false,
                includeLocation = false,
                includePeople = false
            )
        )
        val root = JsonParser.parseString(json).asJsonObject
        val item = root.getAsJsonArray("memories")[0].asJsonObject

        assertTrue(root.get("stats").asJsonObject.get("photoCount").asInt == 0)
        assertTrue(root.get("stats").asJsonObject.get("audioCount").asInt == 0)
        assertTrue(root.getAsJsonArray("people").size() == 0)
        assertTrue(item.get("location").isJsonNull)
        assertTrue(item.getAsJsonArray("people").size() == 0)
        assertTrue(item.getAsJsonArray("attachments").size() == 0)
        assertFalse(root.get("options").asJsonObject.get("includePhotos").asBoolean)
        assertEquals(1, item.getAsJsonArray("tags").size())
    }

    @Test
    fun thousandTextMemoriesExportCompletesWithoutLosingData() {
        val base = 1_700_000_000_000L
        val memories = (0 until 1000).map { index ->
            Memory(
                text = "第 $index 条记忆：今天也认真记录了生活。",
                createdAt = Date(base + index * 60_000L),
                tags = listOf("批量")
            )
        }

        val json = exporter.export(memories = memories, exportedAt = Date(base))
        val root = JsonParser.parseString(json).asJsonObject

        assertEquals(1000, root.get("stats").asJsonObject.get("memoryCount").asInt)
        assertEquals(1000, root.getAsJsonArray("memories").size())
        assertTrue(json.length < 2_000_000)
    }

    @Test
    fun exportsWeatherInJsonAndMarkdownAndIgnoresUnknownCodes() {
        val sunny = Memory(text = "晴天散步", weatherIcon = "sunny")
        val unknown = Memory(text = "未知天气", weatherIcon = "storm-code")

        val root = JsonParser.parseString(exporter.export(listOf(sunny, unknown))).asJsonObject
        val sunnyItem = root.getAsJsonArray("memories")[0].asJsonObject
        assertEquals("sunny", sunnyItem.getAsJsonObject("weather").get("code").asString)
        assertEquals("晴", sunnyItem.getAsJsonObject("weather").get("label").asString)
        val unknownItem = root.getAsJsonArray("memories")[1].asJsonObject
        assertTrue(unknownItem.get("weather").isJsonNull)

        val markdown = MarkdownExporter().export(listOf(sunny, unknown))
        assertTrue(markdown.contains("- 天气：☀️ 晴"))
        assertFalse(markdown.contains("storm-code"))
    }

    @Test
    fun markdownAndJsonMarkFavoritesAndCountThem() {
        val favorite = Memory(
            text = "值得收藏的下午",
            createdAt = Date(1_700_000_000_000L),
            isFavorite = true
        )
        val normal = Memory(
            text = "普通的一天",
            createdAt = Date(1_700_100_000_000L),
            isFavorite = false
        )
        val markdown = MarkdownExporter().export(listOf(favorite, normal))
        assertTrue(markdown.contains("其中收藏 1 条"))
        assertTrue(markdown.contains("· ⭐ 收藏"))
        assertEquals(1, Regex("⭐ 收藏").findAll(markdown).count())

        val root = JsonParser.parseString(exporter.export(listOf(favorite, normal))).asJsonObject
        assertEquals(1, root.get("stats").asJsonObject.get("favoriteCount").asInt)
    }

    @Test
    fun markdownExporterRespectsOptionsAndListsAttachmentCounts() {
        val markdownExporter = MarkdownExporter()
        val memory = Memory(
            text = "今天去了公园",
            createdAt = Date(1_700_000_000_000L),
            locationName = "玄武湖",
            people = listOf(Person(name = "小明")),
            attachments = listOf(
                Attachment(kind = Attachment.Kind.PHOTO, path = "1.jpg"),
                Attachment(kind = Attachment.Kind.AUDIO, path = "2.m4a"),
                Attachment(kind = Attachment.Kind.VIDEO, path = "3.mp4", duration = 12.5)
            )
        )

        val full = markdownExporter.export(listOf(memory), ExportContentOptions())
        assertTrue(full.contains("玄武湖"))
        assertTrue(full.contains("小明"))
        assertTrue(full.contains("照片：1 张"))
        assertTrue(full.contains("语音：1 段"))
        assertTrue(full.contains("视频：1 段（共约 0:12）"))

        val minimal = markdownExporter.export(
            listOf(memory),
            ExportContentOptions(
                includePhotos = false,
                includeAudio = false,
                includeLocation = false,
                includePeople = false
            )
        )
        assertFalse(minimal.contains("玄武湖"))
        assertFalse(minimal.contains("小明"))
        assertFalse(minimal.contains("照片："))
        assertFalse(minimal.contains("语音："))
        assertFalse(minimal.contains("视频："))
        assertTrue(minimal.contains("今天去了公园"))
    }
}