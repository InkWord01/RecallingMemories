package com.recallingmemories.domain.mapper

import com.recallingmemories.data.model.AttachmentEntity
import com.recallingmemories.data.model.MemoryEntity
import com.recallingmemories.data.model.MemoryWithRelations
import com.recallingmemories.data.model.PersonEntity
import com.recallingmemories.domain.model.Attachment
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.MemoryMusic
import com.recallingmemories.domain.model.MusicPlatform
import com.recallingmemories.domain.model.MusicSourceKind
import com.recallingmemories.domain.model.Person
import java.util.Date
import java.util.UUID

object MemoryMapper {

    // 标签以逗号分隔存库；为避免标签自身含逗号破坏解析，存入时把标签内的逗号
    // 替换为全角逗号，读取时不再还原（全角逗号在展示上几乎无差异，但保证结构稳定）。
    private const val TAG_SEPARATOR = ","

    private fun parseUuidSafe(raw: String): UUID =
        runCatching { UUID.fromString(raw) }.getOrElse {
            // 兼容异常/历史非标准 UUID 字符串，避免整条记录映射崩溃。
            UUID.nameUUIDFromBytes(raw.toByteArray(Charsets.UTF_8))
        }

    fun encodeTags(tags: List<String>): String =
        tags.map { it.trim().replace(",", "，") }
            .filter { it.isNotBlank() }
            .joinToString(TAG_SEPARATOR)

    fun decodeTags(raw: String?): List<String> =
        raw?.split(TAG_SEPARATOR)?.map { it.trim() }?.filter { it.isNotBlank() } ?: emptyList()

    fun toDomain(entity: MemoryWithRelations): Memory {
        return Memory(
            id = parseUuidSafe(entity.memory.id),
            text = entity.memory.text,
            createdAt = Date(entity.memory.createdAt),
            locationName = entity.memory.locationName,
            latitude = entity.memory.latitude,
            longitude = entity.memory.longitude,
            weatherIcon = entity.memory.weatherIcon,
            moodTag = entity.memory.moodTag,
            tags = decodeTags(entity.memory.tags),
            isFavorite = entity.memory.isFavorite,
            music = decodeMusic(entity.memory.musicTitle, entity.memory.musicArtist, entity.memory.musicAlbum,
                entity.memory.musicPlatform, entity.memory.musicTrackId, entity.memory.musicArtworkPath,
                entity.memory.musicSourceKind),
            people = entity.people.map { toDomain(it) },
            attachments = entity.attachments.map { toDomain(it) }
        )
    }

    fun toDomain(entity: MemoryEntity): Memory {
        return Memory(
            id = parseUuidSafe(entity.id),
            text = entity.text,
            createdAt = Date(entity.createdAt),
            locationName = entity.locationName,
            latitude = entity.latitude,
            longitude = entity.longitude,
            weatherIcon = entity.weatherIcon,
            moodTag = entity.moodTag,
            tags = decodeTags(entity.tags),
            isFavorite = entity.isFavorite,
            music = decodeMusic(entity.musicTitle, entity.musicArtist, entity.musicAlbum,
                entity.musicPlatform, entity.musicTrackId, entity.musicArtworkPath,
                entity.musicSourceKind)
        )
    }

    fun decodeMusic(
        title: String?,
        artist: String?,
        album: String?,
        platform: String?,
        trackId: String?,
        artworkPath: String?,
        sourceKind: String?
    ): MemoryMusic? {
        val safeTitle = title?.trim().orEmpty()
        if (safeTitle.isEmpty()) return null
        return MemoryMusic(
            title = safeTitle,
            artist = artist?.trim().orEmpty(),
            album = album?.trim()?.takeIf { it.isNotEmpty() },
            platform = MusicPlatform.fromRaw(platform),
            trackId = trackId?.trim()?.takeIf { it.isNotEmpty() },
            artworkPath = artworkPath?.trim()?.takeIf { it.isNotEmpty() },
            sourceKind = MusicSourceKind.fromRaw(sourceKind)
        )
    }

    fun toDomain(entity: PersonEntity): Person {
        return Person(
            id = parseUuidSafe(entity.id),
            name = entity.name,
            phone = entity.phone,
            contactIdentifier = entity.contactIdentifier,
            avatarPath = entity.avatarPath,
            relationship = entity.relationship,
            birthday = entity.birthday,
            note = entity.note
        )
    }

    fun toDomain(entity: AttachmentEntity): Attachment {
        return Attachment(
            id = parseUuidSafe(entity.id),
            kind = Attachment.Kind.fromRaw(entity.kindRaw),
            path = entity.path,
            thumbnailPath = entity.thumbnailPath,
            duration = entity.duration,
            createdAt = Date(entity.createdAt)
        )
    }

    fun toEntity(domain: Memory): MemoryEntity {
        return MemoryEntity(
            id = domain.id.toString(),
            text = domain.text,
            createdAt = domain.createdAt.time,
            locationName = domain.locationName,
            latitude = domain.latitude,
            longitude = domain.longitude,
            weatherIcon = domain.weatherIcon,
            moodTag = domain.moodTag,
            tags = encodeTags(domain.tags),
            isFavorite = domain.isFavorite,
            musicTitle = domain.music?.title?.trim()?.takeIf { it.isNotEmpty() },
            musicArtist = domain.music?.artist?.trim()?.takeIf { it.isNotEmpty() },
            musicAlbum = domain.music?.album?.trim()?.takeIf { it.isNotEmpty() },
            musicPlatform = domain.music?.platform?.raw,
            musicTrackId = domain.music?.trackId?.trim()?.takeIf { it.isNotEmpty() },
            musicArtworkPath = domain.music?.artworkPath?.trim()?.takeIf { it.isNotEmpty() },
            musicSourceKind = domain.music?.sourceKind?.raw
        )
    }

    fun toEntity(domain: Person): PersonEntity {
        return PersonEntity(
            id = domain.id.toString(),
            name = domain.name,
            phone = domain.phone,
            contactIdentifier = domain.contactIdentifier,
            avatarPath = domain.avatarPath,
            relationship = domain.relationship,
            birthday = domain.birthday,
            note = domain.note
        )
    }

    fun toEntity(domain: Attachment, memoryId: String): AttachmentEntity {
        return AttachmentEntity(
            id = domain.id.toString(),
            kindRaw = domain.kind.rawValue,
            path = domain.path,
            thumbnailPath = domain.thumbnailPath,
            duration = domain.duration,
            createdAt = domain.createdAt.time,
            memoryId = memoryId
        )
    }
}
