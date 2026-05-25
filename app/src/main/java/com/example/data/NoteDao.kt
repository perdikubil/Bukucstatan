package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY timestamp DESC")
    fun getAllNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE isDaily = 1 ORDER BY dateFormatted DESC, timestamp DESC")
    fun getDailyNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE isDaily = 0 ORDER BY timestamp DESC")
    fun getGeneralNotes(): Flow<List<NoteEntity>>

    @Query("SELECT DISTINCT category FROM notes")
    fun getAllCategories(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: NoteEntity): Long

    @Update
    suspend fun updateNote(note: NoteEntity)

    @Delete
    suspend fun deleteNote(note: NoteEntity)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteNoteById(id: Int)

    @Query("UPDATE notes SET isSynced = 1 WHERE id = :id")
    suspend fun markSynced(id: Int)
}
