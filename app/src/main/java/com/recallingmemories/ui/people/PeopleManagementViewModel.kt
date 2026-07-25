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

    fun addPerson(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            personRepository.insert(PersonEntity(name = name.trim()))
        }
    }

    fun deletePerson(person: PersonEntity) {
        viewModelScope.launch {
            personRepository.delete(person)
        }
    }

    fun updatePerson(person: PersonEntity, newName: String) {
        if (newName.isBlank()) return
        viewModelScope.launch {
            personRepository.update(person.copy(name = newName.trim()))
        }
    }
}
