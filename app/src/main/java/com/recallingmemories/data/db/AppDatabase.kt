package com.recallingmemories.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.recallingmemories.data.model.AttachmentEntity
import com.recallingmemories.data.model.MemoryEntity
import com.recallingmemories.data.model.MemoryPersonCrossRef
import com.recallingmemories.data.model.PersonEntity

@Database(
    entities = [
        MemoryEntity::class,
        PersonEntity::class,
        AttachmentEntity::class,
        MemoryPersonCrossRef::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun memoryDao(): MemoryDao
    abstract fun personDao(): PersonDao
    abstract fun attachmentDao(): AttachmentDao
}
