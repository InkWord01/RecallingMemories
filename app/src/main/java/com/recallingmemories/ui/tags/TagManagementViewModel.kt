package com.recallingmemories.ui.tags

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.domain.usecase.TagOperations
import com.recallingmemories.service.TagSettingsService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class TagListItem(
    val name: String,
    val count: Int,
    val isPinned: Boolean
)

@HiltViewModel
class TagManagementViewModel @Inject constructor(
    private val memoryRepository: MemoryRepository,
    private val tagSettingsService: TagSettingsService
) : ViewModel() {

    private val _tags = MutableStateFlow<List<TagListItem>>(emptyList())
    val tags: StateFlow<List<TagListItem>> = _tags.asStateFlow()

    private val _isWorking = MutableStateFlow(false)
    val isWorking: StateFlow<Boolean> = _isWorking.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                memoryRepository.getAllWithRelations(),
                tagSettingsService.pinnedTags
            ) { entities, pinned ->
                withContext(Dispatchers.Default) {
                    val usage = TagOperations.extractUsage(entities.map { MemoryMapper.toDomain(it) })
                    val pinnedOrder = pinned.withIndex().associate { it.value to it.index }
                    usage.map { TagListItem(it.name, it.count, it.name in pinnedOrder) }
                        .sortedWith(
                            compareBy<TagListItem> { !it.isPinned }
                                .thenBy { if (it.isPinned) pinnedOrder[it.name] ?: Int.MAX_VALUE else 0 }
                                .thenByDescending { it.count }
                                .thenBy { it.name }
                        )
                }
            }.collect { _tags.value = it }
        }
    }

    /** 切换置顶，返回切换后的状态；用于 Toast 反馈。 */
    fun togglePinned(tagName: String): Boolean = tagSettingsService.togglePinned(tagName)

    /** 重命名标签；目标名称已存在时等价于合并。回调参数：是否成功、更新的记忆条数。 */
    fun renameTag(from: String, to: String, onResult: (Boolean, Int) -> Unit) {
        val target = TagOperations.normalizeTag(to)
        if (target == null || !TagOperations.isValidNewName(target) || target == from) {
            onResult(false, 0)
            return
        }
        editTag(from, target, onResult)
    }

    /** 合并标签到已有的目标标签，回调参数：是否成功、更新的记忆条数。 */
    fun mergeTag(from: String, to: String, onResult: (Boolean, Int) -> Unit) {
        val target = TagOperations.normalizeTag(to)
        if (target == null || target == from) {
            onResult(false, 0)
            return
        }
        editTag(from, target, onResult)
    }

    private fun editTag(from: String, to: String, onResult: (Boolean, Int) -> Unit) {
        if (_isWorking.value) return
        _isWorking.value = true
        viewModelScope.launch {
            try {
                val updatedCount = memoryRepository.renameOrMergeTag(from, to)
                tagSettingsService.renamePinned(from, to)
                onResult(true, updatedCount)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                onResult(false, 0)
            } finally {
                _isWorking.value = false
            }
        }
    }

    /** 删除标签（仅解除记忆关联，不删除记忆），回调参数：是否成功、更新的记忆条数。 */
    fun deleteTag(tagName: String, onResult: (Boolean, Int) -> Unit) {
        if (tagName.isBlank() || _isWorking.value) return
        _isWorking.value = true
        viewModelScope.launch {
            try {
                val updatedCount = memoryRepository.deleteTag(tagName)
                tagSettingsService.removePinned(tagName)
                onResult(true, updatedCount)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                onResult(false, 0)
            } finally {
                _isWorking.value = false
            }
        }
    }
}