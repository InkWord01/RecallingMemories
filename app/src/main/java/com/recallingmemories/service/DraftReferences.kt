package com.recallingmemories.service

/**
 * 草稿附件引用计数：删除一份草稿时只清理它独占的附件文件，
 * 若同一路径仍被其他草稿或已保存记忆的附件引用，则必须保留。
 */
object DraftReferences {

    fun exclusiveAttachmentPaths(
        deleted: DraftService.DraftRecord,
        remainingDrafts: List<DraftService.DraftRecord>,
        savedAttachmentPaths: Set<String> = emptySet()
    ): List<String> {
        val deletedPaths = deleted.state.attachments
            .map { it.path }
            .filter { it.isNotBlank() }
            .distinct()
        if (deletedPaths.isEmpty()) return emptyList()

        val stillReferenced = remainingDrafts
            .asSequence()
            .flatMap { it.state.attachments.asSequence() }
            .map { it.path }
            .filter { it.isNotBlank() }
            .toMutableSet()
            .apply { addAll(savedAttachmentPaths.filter { it.isNotBlank() }) }

        return deletedPaths.filter { it !in stillReferenced }
    }
}