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

    /** 已保存记忆引用的全部附件路径，用于删除草稿时避免误删已被记忆占用的文件。 */
    @Query("SELECT path FROM attachments")
    suspend fun getAllPaths(): List<String>

    /** 全部非空缩略图路径，用于安全清理无引用的缩略图缓存。 */
    @Query("SELECT thumbnailPath FROM attachments WHERE thumbnailPath IS NOT NULL AND thumbnailPath != ''")
    suspend fun getAllThumbnailPaths(): List<String>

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
