package com.example.lovecare.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val message: String,
    val triggerAtMillis: Long,
    val channelId: String = "care_channel",
    val category: String = "CARE", // CARE, LOVE, CALL, MESSAGE, EVENT
    val isEnabled: Boolean = true,
    val lastContactedAtMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)
