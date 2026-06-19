package com.recallingmemories.domain.usecase

import com.recallingmemories.data.model.AttachmentEntity
import com.recallingmemories.data.model.MemoryEntity
import com.recallingmemories.data.model.MemoryPersonCrossRef
import com.recallingmemories.data.repository.AttachmentRepository
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.data.repository.PersonRepository
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.domain.model.Memory
import javax.inject.Inject

class SaveMemoryUseCase @Inject constructor(
    private val memoryRepository: MemoryRepository,
    private val attachmentRepository: AttachmentRepository,
    private val personRepository: PersonRepository
) {
    suspend operator fun invoke(
        memory: Memory,
        attachmentEntities: List<AttachmentEntity> = emptyList(),
        personIds: List<String> = emptyList()
    ): Result<Unit> {
        return try {
            val memoryEntity = MemoryMapper.toEntity(memory)
            memoryRepository.insert(memoryEntity)

            attachmentEntities.forEach { attachment ->
                attachmentRepository.insert(attachment.copy(memoryId = memoryEntity.id))
            }

            memoryRepository.setPeople(memoryEntity.id, personIds)

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
