package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_settings")
data class AppSettings(
    @PrimaryKey val id: Int = 0,
    val textColorHex: String = "#00FF00",
    val textSizeSp: Int = 24,
    val textFormat: String = "%d FPS",
    val enableOverlay: Boolean = false
)
