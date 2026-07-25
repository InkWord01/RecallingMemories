package com.recallingmemories.data.repository

import androidx.room.withTransaction
import com.recallingmemories.data.db.AppDatabase
import com.recallingmemories.data.db.MemoryDao
import com.recallingmemories.data.db.PersonDao
import com.recallingmemories.data.model.MemoryEntity
import com.recallingmemories.data.model.MemoryPersonCrossRef
import com.recallingmemories.data.model.MemoryWithRelations
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MemoryRepository @Inject constructor(
    private val memoryDao: MemoryDao,
    private val personDao: PersonDao,
    private val database: AppDatabase,
    private val attachmentRepository: AttachmentRepository
) {
    fun getAllWithRelations(): Flow<List<MemoryWithRelations>> =
        memoryDao.getAllWithRelations()

    suspend fun getByIdWithRelations(id: String): MemoryWithRelations? =
        memoryDao.getByIdWithRelations(id)

    fun getAll(): Flow<List<MemoryEntity>> =
        memoryDao.getAll()

    suspend fun getById(id: String): MemoryEntity? =
        memoryDao.getById(id)

    suspend fun insert(memory: MemoryEntity): Long =
        memoryDao.insert(memory)

    suspend fun update(memory: MemoryEntity) =
        memoryDao.update(memory)

    suspend fun delete(memory: MemoryEntity) {
        // FK 级联只删 DB 行，不删磁盘文件；先清附件文件再删记忆行。
        attachmentRepository.deleteByMemoryId(memory.id)
        memoryDao.delete(memory)
    }

    suspend fun deleteById(id: String) {
        attachmentRepository.deleteByMemoryId(id)
        memoryDao.deleteById(id)
    }

    fun search(keyword: String): Flow<List<MemoryEntity>> =
        memoryDao.search(keyword)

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
