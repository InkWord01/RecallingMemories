package com.recallingmemories.data.repository

import com.recallingmemories.data.db.AttachmentDao
import com.recallingmemories.data.model.AttachmentEntity
import com.recallingmemories.service.AttachmentStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AttachmentRepository @Inject constructor(
    private val attachmentDao: AttachmentDao
) {
    fun getByMemoryId(memoryId: String): Flow<List<AttachmentEntity>> =
        attachmentDao.getByMemoryId(memoryId)

    suspend fun getById(id: String): AttachmentEntity? =
        attachmentDao.getById(id)

    suspend fun insert(attachment: AttachmentEntity): Long =
        attachmentDao.insert(attachment)

    suspend fun update(attachment: AttachmentEntity) =
        attachmentDao.update(attachment)

    suspend fun delete(attachment: AttachmentEntity) {
        AttachmentStore.deleteFile(attachment.path)
        attachmentDao.delete(attachment)
    }

    suspend fun deleteById(id: String) {
        attachmentDao.getById(id)?.let { attachment ->
            AttachmentStore.deleteFile(attachment.path)
            attachmentDao.deleteById(id)
        }
    }

    suspend fun deleteByMemoryId(memoryId: String) {
        // 用 first() 只取一次，避免对热 Flow collect 永久挂起（原实现里下面的
        // deleteByMemoryId 永远到不了，且文件不会被删除）。
        attachmentDao.getByMemoryId(memoryId).first().forEach { attachment ->
            AttachmentStore.deleteFile(attachment.path)
        }
        attachmentDao.deleteByMemoryId(memoryId)
    }
}
