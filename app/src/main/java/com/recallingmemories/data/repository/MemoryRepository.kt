package com.recallingmemories.data.repository

import androidx.room.withTransaction
import com.recallingmemories.data.db.AppDatabase
import com.recallingmemories.data.db.MemoryDao
import com.recallingmemories.data.db.PersonDao
import com.recallingmemories.data.model.MemoryEntity
import com.recallingmemories.data.model.MemoryPersonCrossRef
import com.recallingmemories.data.model.MemoryWithRelations
import com.recallingmemories.service.AttachmentStore
import com.recallingmemories.service.WidgetSnapshotPublisher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MemoryRepository @Inject constructor(
    private val memoryDao: MemoryDao,
    private val personDao: PersonDao,
    private val database: AppDatabase,
    private val attachmentRepository: AttachmentRepository,
    private val widgetSnapshotPublisher: WidgetSnapshotPublisher
) {
    fun getAllWithRelations(): Flow<List<MemoryWithRelations>> =
        memoryDao.getAllWithRelations()

    suspend fun getByIdWithRelations(id: String): MemoryWithRelations? =
        memoryDao.getByIdWithRelations(id)

    fun getMemoriesForPerson(personId: String): Flow<List<MemoryWithRelations>> =
        memoryDao.getByPersonWithRelations(personId)

    fun getAll(): Flow<List<MemoryEntity>> =
        memoryDao.getAll()

    suspend fun getById(id: String): MemoryEntity? =
        memoryDao.getById(id)

    suspend fun insert(memory: MemoryEntity): Long =
        memoryDao.insert(memory)

    suspend fun update(memory: MemoryEntity) =
        memoryDao.update(memory)

    /** 仅更新一条记忆的地点字段，保留人物/附件等既有关系不变。 */
    suspend fun updateLocation(
        id: String,
        locationName: String?,
        latitude: Double?,
        longitude: Double?
    ) {
        memoryDao.updateLocation(id, locationName, latitude, longitude)
        refreshWidgetSafely()
    }

    suspend fun delete(memory: MemoryEntity) {
        // 先读取附件路径，在事务内删除记忆（FK 级联删除附件行），提交后再清理磁盘文件。
        // 文件删除失败只会留下孤立文件，不会出现「DB 还有记录但文件已丢失」的不一致。
        val attachments = attachmentRepository.getByMemoryIdOnce(memory.id)
        database.withTransaction {
            memoryDao.delete(memory)
        }
        withContext(Dispatchers.IO) {
            attachments.forEach { AttachmentStore.deleteFile(it.path) }
        }
        refreshWidgetSafely()
    }

    suspend fun deleteById(id: String) {
        val attachments = attachmentRepository.getByMemoryIdOnce(id)
        database.withTransaction {
            memoryDao.deleteById(id)
        }
        withContext(Dispatchers.IO) {
            attachments.forEach { AttachmentStore.deleteFile(it.path) }
        }
        refreshWidgetSafely()
    }

    private suspend fun refreshWidgetSafely() {
        try {
            widgetSnapshotPublisher.refresh()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    suspend fun setPeople(memoryId: String, personIds: List<String>) {
        // 先删后插必须包在事务里，否则中途取消/崩溃会丢全部人物关联。
        database.withTransaction {
            personDao.deleteAllRefsForMemory(memoryId)
            personIds.forEach { personId ->
                personDao.insertCrossRef(MemoryPersonCrossRef(memoryId, personId))
            }
        }
    }
}
