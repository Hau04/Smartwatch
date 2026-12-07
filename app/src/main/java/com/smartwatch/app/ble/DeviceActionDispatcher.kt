package com.smartwatch.app.ble

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.provider.MediaStore
import com.smartwatch.app.SmartwatchApp
import com.smartwatch.app.camera.CameraShutterService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Watch → phone device-actions (KeepFit opcode 0x06, byte1 = action int):
 *  1 find-phone, 2 shutter, 4 end-call, 5 weather-request, 8 answer,
 *  16/32/64 music, 65/66 camera, 67 time-sync, 68/69 volume.
 *
 * Remote shutter (option 1): action 65 opens the SYSTEM camera;
 * action 2 injects VOLUME_DOWN via Accessibility (selfie-stick style).
 */
class DeviceActionDispatcher(private val app: SmartwatchApp) {

    private var receiver: BroadcastReceiver? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    fun attach(context: Context) {
        if (receiver != null) return
        val r = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                val action = intent.getIntExtra("action", -1)
                if (action >= 0) handle(action)
            }
        }
        receiver = r
        val filter = IntentFilter("com.smartwatch.app.DEVICE_ACTION")
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            context.registerReceiver(r, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(r, filter)
        }
        // GATT path: KeepFitClient parses opcode 0x06 → deviceActions flow
        scope.launch {
            app.keepFit.deviceActions.collect { action -> handle(action) }
        }
    }

    fun detach(context: Context) {
        receiver?.let {
            try { context.unregisterReceiver(it) } catch (_: Exception) {}
        }
        receiver = null
    }

    fun handle(action: Int) {
        when (action) {
            1 -> app.keepFit.sendAsync(Packets.findPhone(3))
            2 -> onShutter()
            4 -> app.callBridge.onWatchEnd()
            8 -> app.callBridge.onWatchAnswer()
            5 -> { /* weather request — WeatherPush handles */ }
            65 -> openSystemCamera()
            66 -> {
                // Cannot force-quit OEM camera; disable watch camera mode only
                app.keepFit.sendAsync(Packets.camera(false))
            }
            67 -> {
                val tz = java.util.TimeZone.getDefault()
                val offsetH = tz.getOffset(System.currentTimeMillis()) / 3_600_000
                app.keepFit.sendAsync(
                    Packets.timeSync(System.currentTimeMillis() / 1000, offsetH)
                )
            }
            68, 69 -> {
                // Real volume keys (media stream) — optional; shutter uses inject instead
                val am = app.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
                val dir = if (action == 68) android.media.AudioManager.ADJUST_RAISE
                else android.media.AudioManager.ADJUST_LOWER
                am.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, dir, 0)
            }
        }
    }

    /** Action 65: jump to stock camera (full res / full modes). */
    private fun openSystemCamera() {
        try {
            val i = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            app.startActivity(i)
            // Arm watch-side camera trigger (opcode 0x07) so shutter (2) is sent
            app.keepFit.sendAsync(Packets.camera(true))
        } catch (_: Exception) {
            try {
                val i = Intent("android.media.action.STILL_IMAGE_CAMERA")
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                app.startActivity(i)
                app.keepFit.sendAsync(Packets.camera(true))
            } catch (_: Exception) {
            }
        }
    }

    /** Action 2: selfie-stick volume shutter into whatever camera is focused. */
    private fun onShutter() {
        if (CameraShutterService.injectShutter()) return
        // Accessibility not enabled — nothing reliable we can do for OEM camera
    }
}
