package com.recallingmemories.ui.people

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.data.model.PersonEntity
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.data.repository.PersonRepository
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.service.AttachmentStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class PersonDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val personRepository: PersonRepository,
    private val memoryRepository: MemoryRepository
) : ViewModel() {

    private val personId: String = savedStateHandle.get<String>("personId").orEmpty()

    private val _person = MutableStateFlow<PersonEntity?>(null)
    val person: StateFlow<PersonEntity?> = _person.asStateFlow()

    private val _memories = MutableStateFlow<List<Memory>>(emptyList())
    val memories: StateFlow<List<Memory>> = _memories.asStateFlow()

    /** 人物首帧是否已到位，用于区分「加载中」和「人物已不存在」。 */
    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    init {
        viewModelScope.launch {
            personRepository.observeById(personId).collect { entity ->
                _person.value = entity
                _loaded.value = true
            }
        }
        viewModelScope.launch {
            memoryRepository.getMemoriesForPerson(personId).collect { list ->
                _memories.value = list.map { MemoryMapper.toDomain(it) }
            }
        }
    }

    /**
     * 更新当前人物资料。form.avatarPath 为 null 时保留原头像，空串表示清除头像。
     * 头像文件的清理策略与人物管理页保持一致，避免产生孤立文件。
     */
    fun updatePerson(form: PersonFormData, onResult: (Boolean) -> Unit = {}) {
        val current = _person.value ?: run {
            onResult(false)
            return
        }
        if (form.name.isBlank()) {
            onResult(false)
            return
        }
        viewModelScope.launch {
            val oldAvatar = current.avatarPath
            val newAvatar = form.avatarPath
            val resolvedAvatar = when {
                newAvatar == null -> oldAvatar
                newAvatar.isBlank() -> null
                else -> newAvatar
            }
            try {
                personRepository.update(
                    current.copy(
                        name = form.name.trim(),
                        phone = form.phone?.trim()?.takeIf { it.isNotBlank() },
                        avatarPath = resolvedAvatar,
                        relationship = form.relationship?.trim()?.takeIf { it.isNotBlank() },
                        birthday = form.birthday?.takeIf { it.isNotBlank() },
                        note = form.note?.trim()?.takeIf { it.isNotBlank() }
                    )
                )
                if (!oldAvatar.isNullOrBlank() && oldAvatar != resolvedAvatar) {
                    withContext(Dispatchers.IO) { AttachmentStore.deleteFile(oldAvatar) }
                }
                onResult(true)
            } catch (e: Exception) {
                if (!newAvatar.isNullOrBlank() && newAvatar != oldAvatar) {
                    withContext(Dispatchers.IO) { AttachmentStore.deleteFile(newAvatar) }
                }
                onResult(false)
            }
        }
    }
}