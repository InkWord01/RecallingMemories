package com.recallingmemories.data.db

import com.recallingmemories.data.model.AttachmentEntity
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface AttachmentDao {
    @Query("SELECT * FROM attachments WHERE memoryId = :memoryId ORDER BY createdAt ASC")
    fun getByMemoryId(memoryId: String): Flow<List<AttachmentEntity>>

    @Query("SELECT * FROM attachments WHERE memoryId = :memoryId ORDER BY createdAt ASC")
    suspend fun getByMemoryIdOnce(memoryId: String): List<AttachmentEntity>

    @Query("SELECT * FROM attachments WHERE id = :id")
    suspend fun getById(id: String): AttachmentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(attachment: AttachmentEntity): Long

    @Update
    suspend fun update(attachment: AttachmentEntity)

    @Delete
    suspend fun delete(attachment: AttachmentEntity)

    @Query("DELETE FROM attachments WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM attachments WHERE memoryId = :memoryId")
    suspend fun deleteByMemoryId(memoryId: String)
}
