package com.recallingmemories.data.repository

import androidx.room.withTransaction
import com.recallingmemories.data.db.AppDatabase
import com.recallingmemories.data.db.MemoryDao
import com.recallingmemories.data.db.PersonDao
import com.recallingmemories.data.model.MemoryEntity
import com.recallingmemories.data.model.MemoryPersonCrossRef
import com.recallingmemories.data.model.MemoryWithRelations
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.domain.usecase.TagOperations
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

    /** 切换收藏标记：只更新 isFavorite 字段，不覆盖正文、地点等其他编辑内容。 */
    suspend fun setFavorite(id: String, isFavorite: Boolean) {
        memoryDao.updateFavorite(id, isFavorite)
        refreshWidgetSafely()
    }

    /**
     * 在单个事务内批量收藏/取消收藏，只计入状态实际变化的条数；完成后统一刷新一次小组件。
     */
    suspend fun setFavoriteForMemories(memoryIds: Collection<String>, isFavorite: Boolean): Int {
        if (memoryIds.isEmpty()) return 0
        val updatedCount = database.withTransaction {
            var updated = 0
            memoryIds.distinct().forEach { id ->
                val entity = memoryDao.getById(id) ?: return@forEach
                if (entity.isFavorite != isFavorite) {
                    memoryDao.updateFavorite(entity.id, isFavorite)
                    updated++
                }
            }
            updated
        }
        if (updatedCount > 0) refreshWidgetSafely()
        return updatedCount
    }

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

    /**
     * 批量重命名某地点下全部记忆：保留各自原有坐标，只替换地点名称；
     * 在单个事务内完成并仅刷新一次小组件，返回实际更新条数。
     */
    suspend fun renameLocationForMemories(memoryIds: Collection<String>, rawNewName: String): Int {
        val newName = com.recallingmemories.domain.usecase.LocationClusterer
            .normalizeEditableName(rawNewName) ?: return 0
        if (memoryIds.isEmpty()) return 0
        val updatedCount = database.withTransaction {
            var updated = 0
            memoryIds.distinct().forEach { id ->
                val entity = memoryDao.getById(id) ?: return@forEach
                if (entity.locationName != newName) {
                    memoryDao.updateLocation(entity.id, newName, entity.latitude, entity.longitude)
                    updated++
                }
            }
            updated
        }
        if (updatedCount > 0) refreshWidgetSafely()
        return updatedCount
    }

    /**
     * 批量移除某地点下全部记忆的地点名称与坐标（不删除记忆本身），
     * 在单个事务内完成并仅刷新一次小组件，返回实际更新条数。
     */
    suspend fun clearLocationForMemories(memoryIds: Collection<String>): Int {
        if (memoryIds.isEmpty()) return 0
        val updatedCount = database.withTransaction {
            var updated = 0
            memoryIds.distinct().forEach { id ->
                val entity = memoryDao.getById(id) ?: return@forEach
                if (entity.locationName != null || entity.latitude != null || entity.longitude != null) {
                    memoryDao.updateLocation(entity.id, null, null, null)
                    updated++
                }
            }
            updated
        }
        if (updatedCount > 0) refreshWidgetSafely()
        return updatedCount
    }

    /**
     * 在单个数据库事务内重命名/合并标签：替换所有包含 [from] 的记忆，
     * 自动去重并保留其他标签，返回被更新的记忆条数。失败时整个事务回滚。
     */
    suspend fun renameOrMergeTag(from: String, to: String): Int {
        val target = TagOperations.normalizeTag(to) ?: return 0
        if (from.isBlank() || from == target) return 0
        val updatedCount = database.withTransaction {
            var updated = 0
            memoryDao.getAllOnce().forEach { entity ->
                val currentTags = MemoryMapper.decodeTags(entity.tags)
                if (from in currentTags) {
                    val newTags = TagOperations.renameTag(currentTags, from, target)
                    if (newTags != currentTags) {
                        memoryDao.updateTags(entity.id, MemoryMapper.encodeTags(newTags))
                        updated++
                    }
                }
            }
            updated
        }
        if (updatedCount > 0) refreshWidgetSafely()
        return updatedCount
    }

    /**
     * 在单个数据库事务内为多条记忆追加同一标签（自动去重），返回实际更新的记忆条数。
     * 已包含该标签的记忆不重复写入，也不影响其他标签。
     */
    suspend fun addTagToMemories(memoryIds: Collection<String>, tag: String): Int {
        val normalized = TagOperations.normalizeTag(tag) ?: return 0
        if (memoryIds.isEmpty()) return 0
        val updatedCount = database.withTransaction {
            var updated = 0
            memoryIds.distinct().forEach { id ->
                val entity = memoryDao.getById(id) ?: return@forEach
                val currentTags = MemoryMapper.decodeTags(entity.tags)
                if (normalized !in currentTags) {
                    memoryDao.updateTags(entity.id, MemoryMapper.encodeTags(currentTags + normalized))
                    updated++
                }
            }
            updated
        }
        if (updatedCount > 0) refreshWidgetSafely()
        return updatedCount
    }

    /**
     * 在单个数据库事务内删除标签关联（不删除记忆本身），返回被更新的记忆条数。
     */
    suspend fun deleteTag(tag: String): Int {
        if (tag.isBlank()) return 0
        val updatedCount = database.withTransaction {
            var updated = 0
            memoryDao.getAllOnce().forEach { entity ->
                val currentTags = MemoryMapper.decodeTags(entity.tags)
                if (tag in currentTags) {
                    val newTags = TagOperations.removeTag(currentTags, tag)
                    memoryDao.updateTags(entity.id, MemoryMapper.encodeTags(newTags))
                    updated++
                }
            }
            updated
        }
        if (updatedCount > 0) refreshWidgetSafely()
        return updatedCount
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
