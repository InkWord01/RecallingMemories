package com.recallingmemories.data.model

import androidx.room.Embedded
import androidx.room.Junction
import androidx.room.Relation

data class MemoryWithRelations(
    @Embedded val memory: MemoryEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = MemoryPersonCrossRef::class,
            parentColumn = "memoryId",
            entityColumn = "personId"
        )
    )
    val people: List<PersonEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "memoryId"
    )
    val attachments: List<AttachmentEntity>
)
