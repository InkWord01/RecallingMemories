package com.recallingmemories.domain.usecase

import androidx.room.withTransaction
import com.recallingmemories.data.db.AppDatabase
import com.recallingmemories.data.model.AttachmentEntity
import com.recallingmemories.data.repository.AttachmentRepository
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.service.WidgetSnapshotPublisher
import kotlinx.coroutines.CancellationException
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
    private val attachmentRepository: AttachmentRepository,
    private val widgetSnapshotPublisher: WidgetSnapshotPublisher
) {
    suspend operator fun invoke(
        memory: Memory,
        attachmentEntities: List<AttachmentEntity> = emptyList(),
        personIds: List<String> = emptyList(),
        /** 已有附件的目标顺序（按 id）；传入后在事务内重排 createdAt，不传则保持原顺序。 */
        orderedExistingAttachmentIds: List<String> = emptyList()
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

                if (orderedExistingAttachmentIds.isNotEmpty()) {
                    val existingAttachments = attachmentRepository.getByMemoryIdOnce(memoryEntity.id)
                        .associateBy { it.id }
                    val orderedExisting = orderedExistingAttachmentIds
                        .distinct()
                        .mapNotNull { existingAttachments[it] }
                    if (orderedExisting.size > 1) {
                        val originalTimes = orderedExisting.map { it.createdAt }.sorted()
                        val targetTimes = AttachmentOrderPolicy.ascendingTimes(originalTimes)
                        orderedExisting.forEachIndexed { index, attachment ->
                            if (attachment.createdAt != targetTimes[index]) {
                                attachmentRepository.update(attachment.copy(createdAt = targetTimes[index]))
                            }
                        }
                    }
                }

                memoryRepository.setPeople(memoryEntity.id, personIds)
            }
            // 数据写入成功后刷新桌面小组件快照；刷新失败不影响保存结果。
            try {
                widgetSnapshotPublisher.refresh()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            // 协程取消必须继续向上传播，不能吞掉变成 Result.failure。
            throw e
        } catch (e: Exception) {
            // 附件文件由草稿继续持有以便用户重试保存；草稿清空/移除附件时会清理文件，避免误删。
            Result.failure(e)
        }
    }
}
