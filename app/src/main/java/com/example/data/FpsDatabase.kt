package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [AppSettings::class, FpsSession::class], version = 1, exportSchema = false)
abstract class FpsDatabase : RoomDatabase() {
    abstract fun fpsDao(): FpsDao

    companion object {
        @Volatile
        private var INSTANCE: FpsDatabase? = null

        fun getDatabase(context: Context): FpsDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    FpsDatabase::class.java,
                    "fps_database"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
