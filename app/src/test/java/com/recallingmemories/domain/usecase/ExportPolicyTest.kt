package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.Attachment
import com.recallingmemories.domain.model.ExportContentOptions
import com.recallingmemories.domain.model.Memory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class ExportPolicyTest {

    @Test
    fun applyOptionsFiltersContentAndSortsChronologically() {
        val newer = Memory(
            text = "较新",
            createdAt = Date(2_000L),
            locationName = "南京",
            latitude = 32.0,
            longitude = 118.7,
            people = listOf(com.recallingmemories.domain.model.Person(name = "小明")),
            tags = listOf("工作"),
            attachments = listOf(
                Attachment(kind = Attachment.Kind.PHOTO, path = "p.jpg"),
                Attachment(kind = Attachment.Kind.AUDIO, path = "a.m4a")
            )
        )
        val older = Memory(
            text = "较早",
            createdAt = Date(1_000L),
            locationName = "上海",
            people = listOf(com.recallingmemories.domain.model.Person(name = "小红")),
            attachments = listOf(Attachment(kind = Attachment.Kind.LIVE_PHOTO, path = "l.jpg"))
        )

        val filtered = ExportPolicy.applyOptions(
            memories = listOf(newer, older),
            options = ExportContentOptions(
                includePhotos = false,
                includeAudio = true,
                includeLocation = false,
                includePeople = false
            )
        )

        assertEquals(listOf("较早", "较新"), filtered.map { it.text })
        assertTrue(filtered.all { it.locationName == null && it.latitude == null && it.longitude == null })
        assertTrue(filtered.all { it.people.isEmpty() })
        assertTrue(filtered.all { memory -> memory.attachments.none { it.kind != Attachment.Kind.AUDIO } })
        assertEquals(1, filtered.last().attachments.size)
        assertEquals(listOf("工作"), filtered.last().tags)
    }

    @Test
    fun applyOptions_favoritesOnlyKeepsFavoritesAndChronologicalOrder() {
        val favoriteNewer = Memory(text = "收藏较新", createdAt = Date(3_000L), isFavorite = true)
        val normal = Memory(text = "普通", createdAt = Date(2_000L), isFavorite = false)
        val favoriteOlder = Memory(text = "收藏较早", createdAt = Date(1_000L), isFavorite = true)

        val filtered = ExportPolicy.applyOptions(
            memories = listOf(favoriteNewer, normal, favoriteOlder),
            options = ExportContentOptions(favoritesOnly = true)
        )
        assertEquals(listOf("收藏较早", "收藏较新"), filtered.map { it.text })

        val all = ExportPolicy.applyOptions(
            memories = listOf(favoriteNewer, normal, favoriteOlder),
            options = ExportContentOptions(favoritesOnly = false)
        )
        assertEquals(3, all.size)
    }

    @Test
    fun filterByDateRange_isInclusiveAndSupportsOpenEnds() {
        val memories = listOf(
            Memory(text = "早", createdAt = Date(1_000L)),
            Memory(text = "中", createdAt = Date(2_000L)),
            Memory(text = "晚", createdAt = Date(3_000L))
        )

        assertEquals(
            listOf("中", "晚"),
            ExportPolicy.filterByDateRange(memories, 2_000L, 3_000L).map { it.text }
        )
        assertEquals(
            listOf("早", "中"),
            ExportPolicy.filterByDateRange(memories, null, 2_000L).map { it.text }
        )
        assertEquals(
            listOf("中", "晚"),
            ExportPolicy.filterByDateRange(memories, 2_000L, null).map { it.text }
        )
        assertTrue(ExportPolicy.filterByDateRange(memories, 3_000L, 2_000L).isEmpty())
        assertEquals(3, ExportPolicy.filterByDateRange(memories, null, null).size)
    }

    @Test
    fun previewReflectsFavoritesContentOptionsAndCounts() {
        val favorite = Memory(
            text = "收藏",
            createdAt = Date(1_000L),
            isFavorite = true,
            locationName = "南京",
            people = listOf(com.recallingmemories.domain.model.Person(name = "小明")),
            attachments = listOf(
                Attachment(kind = Attachment.Kind.PHOTO, path = "p.jpg"),
                Attachment(kind = Attachment.Kind.VIDEO, path = "v.mp4"),
                Attachment(kind = Attachment.Kind.AUDIO, path = "a.m4a")
            )
        )
        val normal = Memory(
            text = "普通",
            createdAt = Date(2_000L),
            attachments = listOf(Attachment(kind = Attachment.Kind.AUDIO, path = "b.m4a"))
        )

        val all = ExportPolicy.preview(
            listOf(favorite, normal),
            ExportContentOptions()
        )
        assertEquals(2, all.memoryCount)
        assertEquals(1, all.favoriteCount)
        assertEquals(2, all.visualCount)
        assertEquals(2, all.audioCount)
        assertEquals(1, all.peopleMemoryCount)
        assertEquals(1, all.locationMemoryCount)

        val favoriteOnlyNoPhotos = ExportPolicy.preview(
            listOf(favorite, normal),
            ExportContentOptions(includePhotos = false, favoritesOnly = true)
        )
        assertEquals(1, favoriteOnlyNoPhotos.memoryCount)
        assertEquals(1, favoriteOnlyNoPhotos.favoriteCount)
        assertEquals(0, favoriteOnlyNoPhotos.visualCount)
        assertEquals(1, favoriteOnlyNoPhotos.audioCount)
        assertEquals(1, favoriteOnlyNoPhotos.peopleMemoryCount)
        assertEquals(1, favoriteOnlyNoPhotos.locationMemoryCount)

        val textOnly = ExportPolicy.preview(
            listOf(favorite, normal),
            ExportContentOptions(
                includePhotos = false,
                includeAudio = false,
                includePeople = false,
                includeLocation = false
            )
        )
        assertEquals(2, textOnly.memoryCount)
        assertEquals(0, textOnly.visualCount)
        assertEquals(0, textOnly.audioCount)
        assertEquals(0, textOnly.peopleMemoryCount)
        assertEquals(0, textOnly.locationMemoryCount)
    }

    @Test
    fun relativeAttachmentPathNormalizesAllSupportedForms() {
        val filesDir = "/data/user/0/com.recallingmemories/files"
        assertEquals(
            "Attachments/photo.jpg",
            ExportPolicy.relativeAttachmentPath("$filesDir/Attachments/photo.jpg", filesDir)
        )
        assertEquals("Attachments/photo.jpg", ExportPolicy.relativeAttachmentPath("photo.jpg", filesDir))
        assertEquals(
            "Attachments/photo.jpg",
            ExportPolicy.relativeAttachmentPath("Attachments/photo.jpg", filesDir)
        )
        assertEquals(
            "Attachments/photo.jpg",
            ExportPolicy.relativeAttachmentPath("/storage/emulated/0/app/files/Attachments/photo.jpg")
        )
        assertEquals(
            "content://media/external/images/1",
            ExportPolicy.relativeAttachmentPath("content://media/external/images/1", filesDir)
        )
        assertEquals("", ExportPolicy.relativeAttachmentPath("   ", filesDir))
    }

    @Test
    fun visualAndAudioAttachmentHelpersPartitionByKind() {
        val memory = Memory(
            attachments = listOf(
                Attachment(kind = Attachment.Kind.PHOTO, path = "1.jpg"),
                Attachment(kind = Attachment.Kind.LIVE_PHOTO, path = "2.jpg"),
                Attachment(kind = Attachment.Kind.VIDEO, path = "3.mp4"),
                Attachment(kind = Attachment.Kind.AUDIO, path = "4.m4a")
            )
        )

        assertEquals(listOf("1.jpg", "2.jpg"), ExportPolicy.visualAttachments(memory).map { it.path })
        assertEquals(listOf("4.m4a"), ExportPolicy.audioAttachments(memory).map { it.path })
    }
}