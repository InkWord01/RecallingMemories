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

    /** 某个人物关联的全部记忆（按时间倒序），用于人物详情页时间线。 */
    @Transaction
    @Query("""
        SELECT m.* FROM memories m
        INNER JOIN memory_person_cross_ref mpr ON m.id = mpr.memoryId
        WHERE mpr.personId = :personId
        ORDER BY m.createdAt DESC
    """)
    fun getByPersonWithRelations(personId: String): Flow<List<MemoryWithRelations>>

    @Query("SELECT * FROM memories ORDER BY createdAt DESC")
    fun getAll(): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories WHERE id = :id")
    suspend fun getById(id: String): MemoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(memory: MemoryEntity): Long

    @Update
    suspend fun update(memory: MemoryEntity)

    /** 只更新地点相关列，避免覆盖附件、人物等关联数据。 */
    @Query("UPDATE memories SET locationName = :locationName, latitude = :latitude, longitude = :longitude WHERE id = :id")
    suspend fun updateLocation(id: String, locationName: String?, latitude: Double?, longitude: Double?)

    @Delete
    suspend fun delete(memory: MemoryEntity)

    @Query("DELETE FROM memories WHERE id = :id")
    suspend fun deleteById(id: String)
}
