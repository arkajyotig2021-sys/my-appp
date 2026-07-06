package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import com.example.data.FpsDatabase
import com.example.data.FpsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class UnlockReceiver : BroadcastReceiver() {
    private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == Intent.ACTION_USER_PRESENT || action == Intent.ACTION_BOOT_COMPLETED) {
            // Check if the permission is granted
            if (Settings.canDrawOverlays(context)) {
                val database = FpsDatabase.getDatabase(context)
                val repository = FpsRepository(database.fpsDao())
                
                receiverScope.launch {
                    val settings = repository.getSettings()
                    if (settings.enableOverlay) {
                        val serviceIntent = Intent(context, FloatingFpsService::class.java)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            context.startForegroundService(serviceIntent)
                        } else {
                            context.startService(serviceIntent)
                        }
                    }
                }
            }
        }
    }
}
