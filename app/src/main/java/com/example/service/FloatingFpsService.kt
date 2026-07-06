package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.data.FpsDatabase
import com.example.data.FpsRepository
import com.example.util.FpsTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class FloatingFpsService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var windowManager: WindowManager
    private var fpsTextView: TextView? = null
    private lateinit var fpsTracker: FpsTracker
    private lateinit var repository: FpsRepository

    override fun onCreate() {
        super.onCreate()
        
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, createNotification())

        if (!android.provider.Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        
        val database = FpsDatabase.getDatabase(this)
        repository = FpsRepository(database.fpsDao())

        fpsTracker = FpsTracker()
        fpsTracker.start()

        setupFloatingView()
        observeFpsAndSettings()
    }

    private fun setupFloatingView() {
        if (!android.provider.Settings.canDrawOverlays(this)) {
            return
        }
        fpsTextView = TextView(this).apply {
            text = "0 FPS"
            setTextColor(Color.GREEN)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            setShadowLayer(3f, 1f, 1f, Color.BLACK)
            setPadding(16, 16, 16, 16)
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            x = 30 
            y = 120
        }

        windowManager.addView(fpsTextView, params)
    }

    private fun observeFpsAndSettings() {
        // Observe settings changes
        serviceScope.launch {
            repository.settingsFlow.collectLatest { settings ->
                fpsTextView?.apply {
                    val color = try {
                        Color.parseColor(settings.textColorHex)
                    } catch (e: Exception) {
                        Color.GREEN
                    }
                    setTextColor(color)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, settings.textSizeSp.toFloat())
                }
            }
        }

        // Observe FPS changes
        serviceScope.launch {
            fpsTracker.fps.collectLatest { fpsVal ->
                val settings = repository.getSettings()
                val formatted = try {
                    String.format(settings.textFormat, fpsVal)
                } catch (e: Exception) {
                    "$fpsVal FPS"
                }
                fpsTextView?.text = formatted
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        fpsTracker.stop()
        serviceScope.cancel()
        fpsTextView?.let {
            try {
                windowManager.removeView(it)
            } catch (e: Exception) {
                // Ignore
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "FPS Floating Monitor",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows floating FPS overlay over other apps"
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("FPS Overlay Active")
            .setContentText("The live FPS counter is currently drawn over other applications.")
            .setSmallIcon(android.R.drawable.presence_video_online)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(Notification.CATEGORY_SERVICE)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "fps_monitor_channel"
        private const val NOTIFICATION_ID = 4589
    }
}
