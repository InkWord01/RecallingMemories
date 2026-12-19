package com.recallingmemories.ui.people

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.data.db.PersonWithMemoryCount
import com.recallingmemories.data.model.PersonEntity
import com.recallingmemories.data.repository.PersonRepository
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
class PeopleManagementViewModel @Inject constructor(
    private val personRepository: PersonRepository
) : ViewModel() {

    private val _people = MutableStateFlow<List<PersonEntity>>(emptyList())
    val people: StateFlow<List<PersonEntity>> = _people.asStateFlow()

    private val _peopleWithCount = MutableStateFlow<List<PersonWithMemoryCount>>(emptyList())
    val peopleWithCount: StateFlow<List<PersonWithMemoryCount>> = _peopleWithCount.asStateFlow()

    init {
        loadPeople()
    }

    private fun loadPeople() {
        viewModelScope.launch {
            personRepository.getAll().collect { entities ->
                _people.value = entities
            }
        }
        viewModelScope.launch {
            personRepository.getAllWithMemoryCount().collect { entities ->
                _peopleWithCount.value = entities
            }
        }
    }

    fun addPerson(
        name: String,
        avatarPath: String? = null,
        relationship: String? = null,
        birthday: String? = null,
        note: String? = null,
        onResult: (Boolean) -> Unit = {}
    ) {
        if (name.isBlank()) {
            onResult(false)
            return
        }
        viewModelScope.launch {
            val ok = runCatching {
                personRepository.insert(
                    PersonEntity(
                        name = name.trim(),
                        avatarPath = avatarPath?.takeIf { it.isNotBlank() },
                        relationship = relationship?.trim()?.takeIf { it.isNotBlank() },
                        birthday = birthday?.takeIf { it.isNotBlank() },
                        note = note?.trim()?.takeIf { it.isNotBlank() }
                    )
                )
            }.isSuccess
            if (!ok && !avatarPath.isNullOrBlank()) {
                withContext(Dispatchers.IO) { AttachmentStore.deleteFile(avatarPath) }
            }
            onResult(ok)
        }
    }

    fun deletePerson(person: PersonEntity) {
        viewModelScope.launch {
            // 先删数据库记录，成功后再清理头像文件，避免 DB 删除失败时文件已丢失。
            personRepository.delete(person)
            person.avatarPath?.takeIf { it.isNotBlank() }?.let { path ->
                withContext(Dispatchers.IO) { AttachmentStore.deleteFile(path) }
            }
        }
    }

    /**
     * 更新人物。newAvatarPath 为 null 时保留原头像；传空串 "" 表示清除头像。
     */
    fun updatePerson(
        person: PersonEntity,
        newName: String,
        newAvatarPath: String? = null,
        newRelationship: String? = person.relationship,
        newBirthday: String? = person.birthday,
        newNote: String? = person.note,
        onResult: (Boolean) -> Unit = {}
    ) {
        if (newName.isBlank()) {
            onResult(false)
            return
        }
        viewModelScope.launch {
            val oldAvatar = person.avatarPath
            val resolvedAvatar = when {
                newAvatarPath == null -> oldAvatar // 保留原头像
                newAvatarPath.isBlank() -> null     // 清除头像
                else -> newAvatarPath
            }
            try {
                personRepository.update(
                    person.copy(
                        name = newName.trim(),
                        avatarPath = resolvedAvatar,
                        relationship = newRelationship?.trim()?.takeIf { it.isNotBlank() },
                        birthday = newBirthday?.takeIf { it.isNotBlank() },
                        note = newNote?.trim()?.takeIf { it.isNotBlank() }
                    )
                )
                // 仅在更新成功后清理旧头像文件（替换或清除场景）。
                if (!oldAvatar.isNullOrBlank() && oldAvatar != resolvedAvatar) {
                    withContext(Dispatchers.IO) { AttachmentStore.deleteFile(oldAvatar) }
                }
                onResult(true)
            } catch (e: Exception) {
                // 更新失败时清理本次新复制但未入库的头像文件，避免孤立文件。
                if (!newAvatarPath.isNullOrBlank() && newAvatarPath != oldAvatar) {
                    withContext(Dispatchers.IO) { AttachmentStore.deleteFile(newAvatarPath) }
                }
                onResult(false)
            }
        }
    }
}