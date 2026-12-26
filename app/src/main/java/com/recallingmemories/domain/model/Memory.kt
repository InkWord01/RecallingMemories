package com.recallingmemories.domain.model

import java.util.Date
import java.util.UUID

data class Memory(
    val id: UUID = UUID.randomUUID(),
    val text: String = "",
    val createdAt: Date = Date(),
    val locationName: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val weatherIcon: String? = null,
    val moodTag: String? = null,
    val tags: List<String> = emptyList(),
    val isFavorite: Boolean = false,
    val music: MemoryMusic? = null,
    val people: List<Person> = emptyList(),
    val attachments: List<Attachment> = emptyList()
) {
    val sortedAttachments: List<Attachment>
        get() = attachments.sortedBy { it.createdAt }
}
