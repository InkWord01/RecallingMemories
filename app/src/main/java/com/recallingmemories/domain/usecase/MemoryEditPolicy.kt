package com.recallingmemories.domain.usecase

/**
 * 记忆详情编辑期新增照片的生命周期规则：
 * - 移除单张时只删除确实存在的待保存路径；
 * - 取消编辑/销毁时清理本次新增的全部路径；
 * - 保存成功后才清空待保存列表，失败时保留以便重试。
 */
object MemoryEditPolicy {
    fun pathToDeleteOnRemove(currentPaths: List<String>, removePath: String): String? =
        removePath.takeIf { it.isNotBlank() && it in currentPaths }

    fun pathsToDeleteOnDiscard(currentPaths: List<String>): List<String> =
        currentPaths.filter { it.isNotBlank() }.distinct()

    fun shouldClearPendingAfterSave(saveSucceeded: Boolean): Boolean = saveSucceeded
}
