package com.recallingmemories.domain.mapper

import com.recallingmemories.data.model.AttachmentEntity
import com.recallingmemories.data.model.MemoryEntity
import com.recallingmemories.data.model.MemoryWithRelations
import com.recallingmemories.data.model.PersonEntity
import com.recallingmemories.domain.model.Attachment
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.Person
import java.util.Date
import java.util.UUID

object MemoryMapper {

    // 标签以逗号分隔存库；为避免标签自身含逗号破坏解析，存入时把标签内的逗号
    // 替换为全角逗号，读取时不再还原（全角逗号在展示上几乎无差异，但保证结构稳定）。
    private const val TAG_SEPARATOR = ","

    private fun encodeTags(tags: List<String>): String =
        tags.map { it.trim().replace(",", "，") }
            .filter { it.isNotBlank() }
            .joinToString(TAG_SEPARATOR)

    private fun decodeTags(raw: String?): List<String> =
        raw?.split(TAG_SEPARATOR)?.map { it.trim() }?.filter { it.isNotBlank() } ?: emptyList()

    fun toDomain(entity: MemoryWithRelations): Memory {
        return Memory(
            id = UUID.fromString(entity.memory.id),
            text = entity.memory.text,
            createdAt = Date(entity.memory.createdAt),
            locationName = entity.memory.locationName,
            latitude = entity.memory.latitude,
            longitude = entity.memory.longitude,
            weatherIcon = entity.memory.weatherIcon,
            moodTag = entity.memory.moodTag,
            tags = decodeTags(entity.memory.tags),
            people = entity.people.map { toDomain(it) },
            attachments = entity.attachments.map { toDomain(it) }
        )
    }

    fun toDomain(entity: MemoryEntity): Memory {
        return Memory(
            id = UUID.fromString(entity.id),
            text = entity.text,
            createdAt = Date(entity.createdAt),
            locationName = entity.locationName,
            latitude = entity.latitude,
            longitude = entity.longitude,
            weatherIcon = entity.weatherIcon,
            moodTag = entity.moodTag,
            tags = decodeTags(entity.tags)
        )
    }

    fun toDomain(entity: PersonEntity): Person {
        return Person(
            id = UUID.fromString(entity.id),
            name = entity.name,
            contactIdentifier = entity.contactIdentifier,
            avatarPath = entity.avatarPath
        )
    }

    fun toDomain(entity: AttachmentEntity): Attachment {
        return Attachment(
            id = UUID.fromString(entity.id),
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
            tags = encodeTags(domain.tags)
        )
    }

    fun toEntity(domain: Person): PersonEntity {
        return PersonEntity(
            id = domain.id.toString(),
            name = domain.name,
            contactIdentifier = domain.contactIdentifier,
            avatarPath = domain.avatarPath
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
