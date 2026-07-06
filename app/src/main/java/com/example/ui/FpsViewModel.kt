package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppSettings
import com.example.data.FpsDatabase
import com.example.data.FpsRepository
import com.example.data.FpsSession
import com.example.util.FpsTracker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FpsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: FpsRepository
    val settingsState: StateFlow<AppSettings>
    val sessionsState: StateFlow<List<FpsSession>>

    private val fpsTracker = FpsTracker()
    val currentFps: StateFlow<Int> = fpsTracker.fps
    val frameTimesMs: StateFlow<List<Float>> = fpsTracker.frameTimesMs

    // Benchmarking session state
    private val _isBenchmarking = MutableStateFlow(false)
    val isBenchmarking: StateFlow<Boolean> = _isBenchmarking

    private val _benchmarkSeconds = MutableStateFlow(0)
    val benchmarkSeconds: StateFlow<Int> = _benchmarkSeconds

    private val benchmarkFpsList = mutableListOf<Int>()
    private var benchmarkJob: Job? = null

    // Stress test intensity state
    private val _stressIntensity = MutableStateFlow(0f) // 0 to 1
    val stressIntensity: StateFlow<Float> = _stressIntensity

    init {
        val database = FpsDatabase.getDatabase(application)
        repository = FpsRepository(database.fpsDao())
        
        settingsState = repository.settingsFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())
            
        sessionsState = repository.allSessionsFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        // Start tracking
        fpsTracker.start()
    }

    fun updateTextColor(hex: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val current = repository.getSettings()
            repository.saveSettings(current.copy(textColorHex = hex))
        }
    }

    fun updateTextSize(sizeSp: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            val current = repository.getSettings()
            repository.saveSettings(current.copy(textSizeSp = sizeSp))
        }
    }

    fun updateTextFormat(format: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val current = repository.getSettings()
            repository.saveSettings(current.copy(textFormat = format))
        }
    }

    fun toggleOverlay(enable: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val current = repository.getSettings()
            repository.saveSettings(current.copy(enableOverlay = enable))
        }
    }

    fun setStressIntensity(intensity: Float) {
        _stressIntensity.value = intensity
    }

    fun startBenchmark() {
        if (_isBenchmarking.value) return
        _isBenchmarking.value = true
        _benchmarkSeconds.value = 0
        benchmarkFpsList.clear()

        benchmarkJob = viewModelScope.launch {
            while (_isBenchmarking.value) {
                delay(1000)
                _benchmarkSeconds.value += 1
                benchmarkFpsList.add(currentFps.value)
            }
        }
    }

    fun stopAndSaveBenchmark(sessionName: String) {
        if (!_isBenchmarking.value) return
        _isBenchmarking.value = false
        benchmarkJob?.cancel()

        val fpsList = benchmarkFpsList.toList()
        if (fpsList.isNotEmpty()) {
            val avg = fpsList.average()
            val min = fpsList.minOrNull() ?: 0
            val max = fpsList.maxOrNull() ?: 0
            val duration = _benchmarkSeconds.value

            viewModelScope.launch(Dispatchers.IO) {
                repository.saveSession(
                    FpsSession(
                        sessionName = if (sessionName.trim().isEmpty()) "Session #${System.currentTimeMillis().toString().takeLast(4)}" else sessionName,
                        avgFps = avg,
                        minFps = min,
                        maxFps = max,
                        durationSeconds = duration
                    )
                )
            }
        }
    }

    fun cancelBenchmark() {
        _isBenchmarking.value = false
        benchmarkJob?.cancel()
    }

    fun deleteSession(id: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteSession(id)
        }
    }

    fun clearAllSessions() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearAllSessions()
        }
    }

    override fun onCleared() {
        super.onCleared()
        fpsTracker.stop()
    }
}
