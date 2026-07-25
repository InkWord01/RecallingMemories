package com.recallingmemories.domain.usecase

import androidx.room.withTransaction
import com.recallingmemories.data.db.AppDatabase
import com.recallingmemories.data.model.AttachmentEntity
import com.recallingmemories.data.repository.AttachmentRepository
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.domain.model.Memory
import javax.inject.Inject

/**
 * 保存一条记忆及其附件、人物关联。
 *
 * 统一的写入入口：在一次 Room 事务内完成 memory + attachments + 人物关联的写入，
 * 保证三者要么全部成功要么全部回滚，避免出现「记忆已存但附件丢失」的中间态。
 */
class SaveMemoryUseCase @Inject constructor(
    private val database: AppDatabase,
    private val memoryRepository: MemoryRepository,
    private val attachmentRepository: AttachmentRepository
) {
    suspend operator fun invoke(
        memory: Memory,
        attachmentEntities: List<AttachmentEntity> = emptyList(),
        personIds: List<String> = emptyList()
    ): Result<Unit> {
        return try {
            database.withTransaction {
                val memoryEntity = MemoryMapper.toEntity(memory)
                // 区分新增/更新：MemoryDao.insert 用 REPLACE，配合 Attachment 的 onDelete=CASCADE，
                // 对已存在记忆做 REPLACE 会先 DELETE 再 INSERT，级联删掉旧附件行。因此更新时
                // 必须走 update（不触发 REPLACE），只有新增才 insert。
                val existing = memoryRepository.getById(memoryEntity.id)
                if (existing == null) {
                    memoryRepository.insert(memoryEntity)
                } else {
                    memoryRepository.update(memoryEntity)
                }

                attachmentEntities.forEach { attachment ->
                    attachmentRepository.insert(attachment.copy(memoryId = memoryEntity.id))
                }

                memoryRepository.setPeople(memoryEntity.id, personIds)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
