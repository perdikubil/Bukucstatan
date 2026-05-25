package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val content: String,
    val category: String, // e.g., "Kerja", "Pribadi", "Ide", "Keuangan"
    val timestamp: Long = System.currentTimeMillis(),
    val dateFormatted: String, // e.g., "YYYY-MM-DD" or similar readable date
    val isDaily: Boolean = false, // true if grouped in the "Buku Harian" section
    val isSynced: Boolean = false
)
