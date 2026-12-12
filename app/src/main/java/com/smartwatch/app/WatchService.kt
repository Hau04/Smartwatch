package com.smartwatch.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.os.PowerManager

/**
 * Persistent foreground service (type connectedDevice). OEM skins (Honor
 * especially) kill background apps even when they are on the DOZE allowlist —
 * the "ignore battery optimization" dialog alone is not enough. A foreground
 * service holding a partial wakelock is the reliable way to keep the BLE link
 * alive with the screen off.
 *
 * Started on the first link READY; START_STICKY lets the system revive it
 * after a low-memory kill — the restarted process re-runs
 * SmartwatchApp.onCreate → autoConnect → supervisor, so the watch link comes
 * back on its own.
 */
class WatchService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "Watch connection",
                NotificationManager.IMPORTANCE_LOW, // silent, no heads-up — just keeps us alive
            ).apply { setShowBadge(false) },
        )
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle("Smartwatch service")
            .setContentText("Keeping the watch connection alive")
            .setOngoing(true)
            .build()
        startForeground(1, notification)
        // CPU stays awake so GATT callbacks and keepalives can run while dozed.
        wakeLock = (getSystemService(POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "smartwatch:ble")
            .apply { acquire() } // released in onDestroy; the service owns its lifetime
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        wakeLock?.let { if (it.isHeld) it.release() }
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "watch_link"
    }
}
