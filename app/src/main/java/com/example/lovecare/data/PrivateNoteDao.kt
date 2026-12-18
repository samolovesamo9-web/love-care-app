package com.example.lovecare.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface PrivateNoteDao {
    @Query("SELECT * FROM private_notes ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<PrivateNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(note: PrivateNoteEntity): Long

    @Delete
    suspend fun delete(note: PrivateNoteEntity)
}
