package com.recallingmemories.data.db

import com.recallingmemories.data.model.MemoryEntity
import com.recallingmemories.data.model.MemoryPersonCrossRef
import com.recallingmemories.data.model.MemoryWithRelations
import com.recallingmemories.data.model.PersonEntity
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface MemoryDao {
    @Transaction
    @Query("SELECT * FROM memories ORDER BY createdAt DESC")
    fun getAllWithRelations(): Flow<List<MemoryWithRelations>>

    @Transaction
    @Query("SELECT * FROM memories WHERE id = :id")
    suspend fun getByIdWithRelations(id: String): MemoryWithRelations?

    @Query("SELECT * FROM memories ORDER BY createdAt DESC")
    fun getAll(): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories WHERE id = :id")
    suspend fun getById(id: String): MemoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(memory: MemoryEntity): Long

    @Update
    suspend fun update(memory: MemoryEntity)

    @Delete
    suspend fun delete(memory: MemoryEntity)

    @Query("DELETE FROM memories WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("""
        SELECT * FROM memories
        WHERE text LIKE '%' || :keyword || '%'
        OR locationName LIKE '%' || :keyword || '%'
        OR moodTag LIKE '%' || :keyword || '%'
        OR tags LIKE '%' || :keyword || '%'
        ORDER BY createdAt DESC
    """)
    fun search(keyword: String): Flow<List<MemoryEntity>>

    @Transaction
    @Query("SELECT * FROM memories WHERE moodTag = :mood ORDER BY createdAt DESC")
    fun getByMood(mood: String): Flow<List<MemoryWithRelations>>

    @Transaction
    @Query("SELECT * FROM memories WHERE locationName = :location ORDER BY createdAt DESC")
    fun getByLocation(location: String): Flow<List<MemoryWithRelations>>

    @Transaction
    @Query("SELECT * FROM memories WHERE createdAt BETWEEN :startTime AND :endTime ORDER BY createdAt DESC")
    fun getByDateRange(startTime: Long, endTime: Long): Flow<List<MemoryWithRelations>>
}
