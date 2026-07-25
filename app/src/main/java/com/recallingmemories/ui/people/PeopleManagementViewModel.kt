package com.recallingmemories.ui.people

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.data.db.PersonWithMemoryCount
import com.recallingmemories.data.model.PersonEntity
import com.recallingmemories.data.repository.PersonRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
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

    fun addPerson(name: String, avatarPath: String? = null) {
        if (name.isBlank()) return
        viewModelScope.launch {
            personRepository.insert(PersonEntity(name = name.trim(), avatarPath = avatarPath))
        }
    }

    fun deletePerson(person: PersonEntity) {
        viewModelScope.launch {
            // 删除人物时一并清理头像文件。
            person.avatarPath?.let { com.recallingmemories.service.AttachmentStore.deleteFile(it) }
            personRepository.delete(person)
        }
    }

    /**
     * 更新人物。newAvatarPath 为 null 时保留原头像；传空串 "" 表示清除头像。
     */
    fun updatePerson(person: PersonEntity, newName: String, newAvatarPath: String? = null) {
        if (newName.isBlank()) return
        viewModelScope.launch {
            val resolvedAvatar = when {
                newAvatarPath == null -> person.avatarPath // 保留原头像
                newAvatarPath.isEmpty() -> null            // 清除头像
                else -> newAvatarPath
            }
            personRepository.update(person.copy(name = newName.trim(), avatarPath = resolvedAvatar))
        }
    }
}
