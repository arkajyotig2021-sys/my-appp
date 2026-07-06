package com.example.util

import android.view.Choreographer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class FpsTracker {
    private val choreographer = Choreographer.getInstance()
    private var lastFrameTimeNanos: Long = 0
    private var frameCount = 0
    private var lastFpsCalculationTimeNanos: Long = 0

    private val _fps = MutableStateFlow(0)
    val fps: StateFlow<Int> = _fps

    private val _frameTimesMs = MutableStateFlow<List<Float>>(emptyList())
    val frameTimesMs: StateFlow<List<Float>> = _frameTimesMs

    private val frameTimesList = mutableListOf<Float>()
    private val maxHistorySize = 50

    private var isRunning = false

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!isRunning) return

            if (lastFrameTimeNanos != 0L) {
                val frameDeltaNanos = frameTimeNanos - lastFrameTimeNanos
                val frameTimeMs = frameDeltaNanos / 1_000_000f
                
                // Add to history
                frameTimesList.add(frameTimeMs)
                if (frameTimesList.size > maxHistorySize) {
                    frameTimesList.removeAt(0)
                }
                _frameTimesMs.value = frameTimesList.toList()

                // Calculate FPS
                frameCount++
                val elapsedNanos = frameTimeNanos - lastFpsCalculationTimeNanos
                if (elapsedNanos >= 500_000_000L) { // calculate every 500ms for responsiveness
                    val calculatedFps = (frameCount * 1_000_000_000L) / elapsedNanos
                    _fps.value = calculatedFps.toInt()
                    frameCount = 0
                    lastFpsCalculationTimeNanos = frameTimeNanos
                }
            } else {
                lastFpsCalculationTimeNanos = frameTimeNanos
            }
            lastFrameTimeNanos = frameTimeNanos
            choreographer.postFrameCallback(this)
        }
    }

    fun start() {
        if (isRunning) return
        isRunning = true
        lastFrameTimeNanos = 0
        frameCount = 0
        lastFpsCalculationTimeNanos = 0
        frameTimesList.clear()
        choreographer.postFrameCallback(frameCallback)
    }

    fun stop() {
        isRunning = false
        choreographer.removeFrameCallback(frameCallback)
    }
}
