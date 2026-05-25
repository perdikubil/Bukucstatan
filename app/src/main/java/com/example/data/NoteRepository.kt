package com.example.data

import kotlinx.coroutines.flow.Flow

class NoteRepository(private val noteDao: NoteDao) {
    val allNotes: Flow<List<NoteEntity>> = noteDao.getAllNotes()
    val dailyNotes: Flow<List<NoteEntity>> = noteDao.getDailyNotes()
    val generalNotes: Flow<List<NoteEntity>> = noteDao.getGeneralNotes()
    val allCategories: Flow<List<String>> = noteDao.getAllCategories()

    suspend fun insert(note: NoteEntity): Long {
        return noteDao.insertNote(note)
    }

    suspend fun update(note: NoteEntity) {
        noteDao.updateNote(note)
    }

    suspend fun delete(note: NoteEntity) {
        noteDao.deleteNote(note)
    }

    suspend fun deleteById(id: Int) {
        noteDao.deleteNoteById(id)
    }

    suspend fun markSynced(id: Int) {
        noteDao.markSynced(id)
    }
}
