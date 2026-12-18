package com.example.lovecare.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "private_notes")
data class PrivateNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val content: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)
