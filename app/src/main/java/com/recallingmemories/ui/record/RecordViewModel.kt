package com.recallingmemories.ui.record

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.data.model.AttachmentEntity
import com.recallingmemories.data.model.MemoryEntity
import com.recallingmemories.data.model.PersonEntity
import com.recallingmemories.data.repository.AttachmentRepository
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.data.repository.PersonRepository
import com.recallingmemories.domain.model.SpacetimeAnchor
import com.recallingmemories.service.AttachmentStore
import com.recallingmemories.service.LocationService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.util.Date
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class RecordViewModel @Inject constructor(
    private val memoryRepository: MemoryRepository,
    private val personRepository: PersonRepository,
    private val attachmentRepository: AttachmentRepository,
    private val locationService: LocationService
) : ViewModel() {

    val draftText = mutableStateOf("")
    val spacetimeAnchor = mutableStateOf<SpacetimeAnchor?>(null)
    val selectedPeople = mutableStateListOf<PersonEntity>()
    val selectedMood = mutableStateOf<String?>(null)
    val isRecording = mutableStateOf(false)
    val attachments = mutableStateListOf<AttachmentEntity>()
    val availablePeople = mutableStateListOf<PersonEntity>()
    val tags = mutableStateListOf<String>()

    val moodOptions = listOf("💡顿悟", "🔥激动", "😌平静", "🌙怅然", "🌿温柔")

    init {
        loadPeople()
    }

    private fun loadPeople() {
        viewModelScope.launch {
            personRepository.getAll().collect { people ->
                availablePeople.clear()
                availablePeople.addAll(people)
            }
        }
    }

    fun addPerson(person: PersonEntity) {
        if (selectedPeople.none { it.id == person.id }) {
            selectedPeople.add(person)
        }
    }

    fun addAttachmentFromUri(uri: android.net.Uri, context: android.content.Context) {
        viewModelScope.launch {
            try {
                val attachment = AttachmentStore.saveFromUri(context, uri)
                attachment?.let {
                    attachments.add(it)
                }
            } catch (e: Exception) {
                // Handle error
            }
        }
    }

    fun removeAttachment(attachment: AttachmentEntity) {
        attachments.remove(attachment)
    }

    fun addTag(tag: String) {
        if (tag.isNotBlank() && !tags.contains(tag)) {
            tags.add(tag)
        }
    }

    fun removeTag(tag: String) {
        tags.remove(tag)
    }

    fun updateDraft(text: String) {
        draftText.value = text
    }

    fun appendToDraft(text: String) {
        draftText.value = if (draftText.value.isEmpty()) {
            text
        } else {
            "${draftText.value} $text"
        }
    }

    fun captureSpacetimeAnchor() {
        viewModelScope.launch {
            val anchor = SpacetimeAnchor(timestamp = Date())
            spacetimeAnchor.value = anchor

            try {
                val location = locationService.requestCurrentLocation()
                location?.let {
                    val poi = locationService.reverseGeocode(it)
                    spacetimeAnchor.value = anchor.copy(
                        coordinate = Pair(it.latitude, it.longitude),
                        locationName = poi
                    )
                }
            } catch (e: Exception) {
                // Silent fail - location is optional
            }
        }
    }

    fun toggleMood(mood: String) {
        selectedMood.value = if (selectedMood.value == mood) null else mood
    }

    fun removePerson(person: PersonEntity) {
        selectedPeople.remove(person)
    }

    fun save() {
        if (draftText.value.isBlank() && attachments.isEmpty()) return

        viewModelScope.launch {
            val memoryEntity = MemoryEntity(
                id = UUID.randomUUID().toString(),
                text = draftText.value,
                createdAt = spacetimeAnchor.value?.timestamp?.time ?: System.currentTimeMillis(),
                locationName = spacetimeAnchor.value?.locationName,
                latitude = spacetimeAnchor.value?.coordinate?.first,
                longitude = spacetimeAnchor.value?.coordinate?.second,
                weatherIcon = spacetimeAnchor.value?.weatherIcon,
                moodTag = selectedMood.value,
                tags = tags.joinToString(",")
            )

            memoryRepository.insert(memoryEntity)

            // Set people associations
            val personIds = selectedPeople.map { it.id }
            memoryRepository.setPeople(memoryEntity.id, personIds)

            // Insert attachments
            attachments.forEach { attachment ->
                attachmentRepository.insert(attachment.copy(memoryId = memoryEntity.id))
            }

            // Reset form
            draftText.value = ""
            selectedPeople.clear()
            selectedMood.value = null
            attachments.clear()
            tags.clear()
            captureSpacetimeAnchor()
        }
    }
}
