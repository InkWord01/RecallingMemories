package com.recallingmemories.ui.people

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.data.db.PersonWithMemoryCount
import com.recallingmemories.data.model.PersonEntity
import com.recallingmemories.data.repository.PersonRepository
import com.recallingmemories.service.AttachmentStore
import com.recallingmemories.service.ContactCandidate
import com.recallingmemories.service.ContactsService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** 从本机通讯录导入一批联系人的结果统计。 */
data class ContactImportSummary(
    val imported: Int,
    val skipped: Int,
    val failed: Int
)

sealed class ContactLoadState {
    object Idle : ContactLoadState()
    object Loading : ContactLoadState()
    data class Loaded(val contacts: List<ContactCandidate>) : ContactLoadState()
}

@HiltViewModel
class PeopleManagementViewModel @Inject constructor(
    private val personRepository: PersonRepository,
    private val contactsService: ContactsService
) : ViewModel() {

    private val _people = MutableStateFlow<List<PersonEntity>>(emptyList())
    val people: StateFlow<List<PersonEntity>> = _people.asStateFlow()

    private val _peopleWithCount = MutableStateFlow<List<PersonWithMemoryCount>>(emptyList())
    val peopleWithCount: StateFlow<List<PersonWithMemoryCount>> = _peopleWithCount.asStateFlow()

    private val _contactLoadState = MutableStateFlow<ContactLoadState>(ContactLoadState.Idle)
    val contactLoadState: StateFlow<ContactLoadState> = _contactLoadState.asStateFlow()

    private val _importingContacts = MutableStateFlow(false)
    val importingContacts: StateFlow<Boolean> = _importingContacts.asStateFlow()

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

    /** 读取本机通讯录（需要已授予 READ_CONTACTS 权限）。已有结果时不重复读取。 */
    fun loadContacts() {
        val current = _contactLoadState.value
        if (current is ContactLoadState.Loading || current is ContactLoadState.Loaded) return
        _contactLoadState.value = ContactLoadState.Loading
        viewModelScope.launch {
            val contacts = contactsService.loadContacts()
            _contactLoadState.value = ContactLoadState.Loaded(contacts)
        }
    }

    /** 关闭导入弹窗后重置，下次打开重新读取通讯录。 */
    fun resetContactLoadState() {
        if (!_importingContacts.value) {
            _contactLoadState.value = ContactLoadState.Idle
        }
    }

    /**
     * 把选中的通讯录联系人写入人物表：姓名、主手机号、去重标识与头像（复制到内部存储）。
     * 已存在相同 contactIdentifier 的联系人会跳过，避免重复导入。
     */
    fun importContacts(
        selected: List<ContactCandidate>,
        onResult: (ContactImportSummary) -> Unit = {}
    ) {
        if (selected.isEmpty() || _importingContacts.value) {
            onResult(ContactImportSummary(imported = 0, skipped = 0, failed = 0))
            return
        }
        _importingContacts.value = true
        viewModelScope.launch {
            val summary = withContext(Dispatchers.IO) {
                var imported = 0
                var skipped = 0
                var failed = 0
                for (candidate in selected) {
                    val name = candidate.name.trim()
                    if (name.isEmpty()) {
                        failed++
                        continue
                    }
                    val identifier = candidate.identifier
                    val existing = runCatching { personRepository.getByContactIdentifier(identifier) }.getOrNull()
                    if (existing != null) {
                        skipped++
                        continue
                    }
                    val avatarPath = candidate.photoUri
                        ?.takeIf { it.isNotBlank() }
                        ?.let { contactsService.copyAvatar(it) }
                    val ok = runCatching {
                        personRepository.insert(
                            PersonEntity(
                                name = name,
                                phone = candidate.primaryPhone.trim().takeIf { it.isNotEmpty() },
                                contactIdentifier = identifier,
                                avatarPath = avatarPath
                            )
                        )
                    }.isSuccess
                    if (ok) {
                        imported++
                    } else {
                        failed++
                        if (!avatarPath.isNullOrBlank()) {
                            AttachmentStore.deleteFile(avatarPath)
                        }
                    }
                }
                ContactImportSummary(imported = imported, skipped = skipped, failed = failed)
            }
            _importingContacts.value = false
            onResult(summary)
        }
    }

    fun addPerson(
        name: String,
        avatarPath: String? = null,
        relationship: String? = null,
        birthday: String? = null,
        note: String? = null,
        phone: String? = null,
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
                        phone = phone?.trim()?.takeIf { it.isNotBlank() },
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
        newPhone: String? = person.phone,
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
                        phone = newPhone?.trim()?.takeIf { it.isNotBlank() },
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