package com.recallingmemories.data.repository

import com.recallingmemories.data.db.AttachmentDao
import com.recallingmemories.data.model.AttachmentEntity
import com.recallingmemories.service.AttachmentStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AttachmentRepository @Inject constructor(
    private val attachmentDao: AttachmentDao
) {
    fun getByMemoryId(memoryId: String): Flow<List<AttachmentEntity>> =
        attachmentDao.getByMemoryId(memoryId)

    suspend fun getByMemoryIdOnce(memoryId: String): List<AttachmentEntity> =
        attachmentDao.getByMemoryIdOnce(memoryId)

    suspend fun getById(id: String): AttachmentEntity? =
        attachmentDao.getById(id)

    suspend fun getAllPathsOnce(): List<String> =
        attachmentDao.getAllPaths()

    suspend fun insert(attachment: AttachmentEntity): Long =
        attachmentDao.insert(attachment)

    suspend fun update(attachment: AttachmentEntity) =
        attachmentDao.update(attachment)

    suspend fun delete(attachment: AttachmentEntity) {
        // 先删除数据库记录，成功后再清理磁盘文件，避免 DB 删除失败时文件已不可恢复。
        attachmentDao.delete(attachment)
        withContext(Dispatchers.IO) { AttachmentStore.deleteFile(attachment.path) }
    }

    suspend fun deleteById(id: String) {
        attachmentDao.getById(id)?.let { attachment ->
            attachmentDao.delete(attachment)
            withContext(Dispatchers.IO) { AttachmentStore.deleteFile(attachment.path) }
        }
    }

    suspend fun deleteByMemoryId(memoryId: String) {
        val attachments = attachmentDao.getByMemoryIdOnce(memoryId)
        attachmentDao.deleteByMemoryId(memoryId)
        withContext(Dispatchers.IO) {
            attachments.forEach { AttachmentStore.deleteFile(it.path) }
        }
    }
}
