package com.recallingmemories.domain.model

import java.util.Date
import java.util.UUID

data class Attachment(
    val id: UUID = UUID.randomUUID(),
    val kind: Kind = Kind.PHOTO,
    val path: String = "",
    val thumbnailPath: String? = null,
    val duration: Double? = null,
    val createdAt: Date = Date(),
    val imageData: ByteArray? = null
) {
    enum class Kind(val rawValue: String) {
        PHOTO("photo"),
        LIVE_PHOTO("livePhoto"),
        VIDEO("video"),
        AUDIO("audio");

        companion object {
            fun fromRaw(value: String): Kind =
                entries.firstOrNull { it.rawValue == value } ?: PHOTO
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Attachment) return false
        return id == other.id
    }

    override fun hashCode(): Int = id.hashCode()
}
