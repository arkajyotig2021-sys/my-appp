package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class FpsRepository(private val fpsDao: FpsDao) {
    
    val settingsFlow: Flow<AppSettings> = fpsDao.getSettingsFlow().map { it ?: AppSettings() }
    
    val allSessionsFlow: Flow<List<FpsSession>> = fpsDao.getAllSessionsFlow()

    suspend fun getSettings(): AppSettings {
        return fpsDao.getSettingsDirect() ?: AppSettings()
    }

    suspend fun saveSettings(settings: AppSettings) {
        fpsDao.saveSettings(settings)
    }

    suspend fun saveSession(session: FpsSession) {
        fpsDao.insertSession(session)
    }

    suspend fun deleteSession(id: Int) {
        fpsDao.deleteSessionById(id)
    }

    suspend fun clearAllSessions() {
        fpsDao.deleteAllSessions()
    }
}
