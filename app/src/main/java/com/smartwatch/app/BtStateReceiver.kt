package com.smartwatch.app

import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log

/**
 * Bluetooth on/off gate for the keep-alive service (see WatchService):
 *  - BT turns OFF  → stop the foreground service — with no radio there is no
 *    point running in the background (notification gone, wakelock released,
 *    supervisor idles).
 *  - BT turns ON   → start it again; SmartwatchApp.onCreate (re)arms the
 *    reconnect supervisor, so the link comes back without opening the app.
 *
 * Registered both dynamically in SmartwatchApp (fires whenever the process is
 * alive) and in the manifest (best-effort process wake when BT flips on).
 * The user's battery-optimization exemption makes the restart legal from the
 * background on Android 12+.
 */
class BtStateReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != BluetoothAdapter.ACTION_STATE_CHANGED) return
        when (intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)) {
            BluetoothAdapter.STATE_ON -> {
                try {
                    val svc = Intent(context, WatchService::class.java)
                    androidx.core.content.ContextCompat.startForegroundService(context, svc)
                    Log.i(TAG, "BT on -> keep-alive service (re)started")
                } catch (t: Throwable) {
                    // Android 12+ background-start ban if no exemption applies yet.
                    Log.w(TAG, "BT on -> service start skipped: $t")
                }
            }
            BluetoothAdapter.STATE_OFF, BluetoothAdapter.STATE_TURNING_OFF -> {
                context.stopService(Intent(context, WatchService::class.java))
                Log.i(TAG, "BT off -> keep-alive service stopped")
            }
        }
    }

    companion object {
        private const val TAG = "BtGate"
    }
}
