package com.recallingmemories.data.db

import com.recallingmemories.data.model.MemoryPersonCrossRef
import com.recallingmemories.data.model.PersonEntity
import androidx.room.*
import kotlinx.coroutines.flow.Flow

data class PersonWithMemoryCount(
    val id: String,
    val name: String,
    val phone: String?,
    val contactIdentifier: String?,
    val avatarPath: String?,
    val relationship: String?,
    val birthday: String?,
    val note: String?,
    val memoryCount: Int,
    /** 最近一条关联记忆的时间戳，用于「最近同行」排序；无关联记忆时为空。 */
    val latestMemoryAt: Long?
)

@Dao
interface PersonDao {
    @Query("SELECT * FROM persons ORDER BY name ASC")
    fun getAll(): Flow<List<PersonEntity>>

    @Query("SELECT * FROM persons WHERE id = :id")
    fun observeById(id: String): Flow<PersonEntity?>

    @Query("""
        SELECT p.id, p.name, p.phone, p.contactIdentifier, p.avatarPath, p.relationship, p.birthday, p.note,
               COUNT(mpr.memoryId) as memoryCount,
               MAX(m.createdAt) as latestMemoryAt
        FROM persons p
        LEFT JOIN memory_person_cross_ref mpr ON p.id = mpr.personId
        LEFT JOIN memories m ON m.id = mpr.memoryId
        GROUP BY p.id
        ORDER BY p.name ASC
    """)
    fun getAllWithMemoryCount(): Flow<List<PersonWithMemoryCount>>

    @Query("SELECT * FROM persons WHERE id = :id")
    suspend fun getById(id: String): PersonEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(person: PersonEntity): Long

    @Update
    suspend fun update(person: PersonEntity)

    @Delete
    suspend fun delete(person: PersonEntity)

    @Query("DELETE FROM persons WHERE id = :id")
    suspend fun deleteById(id: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCrossRef(crossRef: MemoryPersonCrossRef)

    @Query("DELETE FROM memory_person_cross_ref WHERE memoryId = :memoryId")
    suspend fun deleteAllRefsForMemory(memoryId: String)

    @Query("SELECT * FROM persons WHERE contactIdentifier = :identifier LIMIT 1")
    suspend fun getByContactIdentifier(identifier: String): PersonEntity?
}