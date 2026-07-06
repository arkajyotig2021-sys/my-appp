package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "fps_sessions")
data class FpsSession(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val sessionName: String,
    val avgFps: Double,
    val minFps: Int,
    val maxFps: Int,
    val durationSeconds: Int,
    val timestamp: Long = System.currentTimeMillis()
)
