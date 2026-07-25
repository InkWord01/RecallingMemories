package com.recallingmemories.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "memory_person_cross_ref",
    primaryKeys = ["memoryId", "personId"],
    indices = [
        Index(value = ["memoryId"]),
        Index(value = ["personId"])
    ],
    foreignKeys = [
        ForeignKey(
            entity = MemoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["memoryId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = PersonEntity::class,
            parentColumns = ["id"],
            childColumns = ["personId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class MemoryPersonCrossRef(
    val memoryId: String,
    val personId: String
)
