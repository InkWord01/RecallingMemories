package com.recallingmemories.data.repository

import com.recallingmemories.data.db.PersonDao
import com.recallingmemories.data.db.PersonWithMemoryCount
import com.recallingmemories.data.model.PersonEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PersonRepository @Inject constructor(
    private val personDao: PersonDao
) {
    fun getAll(): Flow<List<PersonEntity>> =
        personDao.getAll()

    fun observeById(id: String): Flow<PersonEntity?> =
        personDao.observeById(id)

    fun getAllWithMemoryCount(): Flow<List<PersonWithMemoryCount>> =
        personDao.getAllWithMemoryCount()

    suspend fun getById(id: String): PersonEntity? =
        personDao.getById(id)

    suspend fun insert(person: PersonEntity): Long =
        personDao.insert(person)

    suspend fun update(person: PersonEntity) =
        personDao.update(person)

    suspend fun delete(person: PersonEntity) =
        personDao.delete(person)

    suspend fun deleteById(id: String) =
        personDao.deleteById(id)

    suspend fun getByContactIdentifier(identifier: String): PersonEntity? =
        personDao.getByContactIdentifier(identifier)
}
