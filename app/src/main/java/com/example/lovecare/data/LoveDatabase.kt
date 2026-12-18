package com.example.lovecare.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ReminderEntity::class, PrivateNoteEntity::class],
    version = 2,
    exportSchema = false
)
abstract class LoveDatabase : RoomDatabase() {
    abstract fun reminderDao(): ReminderDao
    abstract fun privateNoteDao(): PrivateNoteDao

    companion object {
        @Volatile
        private var INSTANCE: LoveDatabase? = null

        fun getInstance(context: Context): LoveDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    LoveDatabase::class.java,
                    "eftekerni_db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
