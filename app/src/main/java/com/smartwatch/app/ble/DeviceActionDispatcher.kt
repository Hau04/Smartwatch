package com.smartwatch.app.ble

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import com.smartwatch.app.SmartwatchApp

/**
 * Watch → phone device-actions (KeepFit 0x?? action ints from JYouPro dispatcher):
 *  1 find-phone, 2 shutter, 4 end-call, 5 weather-request, 8 answer,
 *  16/32/64 music, 65/66 camera, 67 time-sync, 68/69 volume.
 *
 * The watch pushes these as a local broadcast / GATT write; we register a
 * receiver for the vendor action string and also poll packet flow for the
 * action opcode when wired through KeepFitClient.packets.
 */
class DeviceActionDispatcher(private val app: SmartwatchApp) {

    private var receiver: BroadcastReceiver? = null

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
    }

    fun detach(context: Context) {
        receiver?.let {
            try { context.unregisterReceiver(it) } catch (_: Exception) {}
        }
        receiver = null
    }

    fun handle(action: Int) {
        when (action) {
            1 -> app.keepFit.sendAsync(Packets.findPhone(3)) // phone rings (we're the phone side: play alarm — see FindPhonePlayer)
            4 -> app.callBridge.onWatchEnd()                 // end call
            8 -> app.callBridge.onWatchAnswer()              // answer ringing
            5 -> { /* weather request — WeatherPush handles */ }
            67 -> { // time sync
                val tz = java.util.TimeZone.getDefault()
                val offsetH = tz.getOffset(System.currentTimeMillis()) / 3_600_000
                app.keepFit.sendAsync(
                    Packets.timeSync(System.currentTimeMillis() / 1000, offsetH)
                )
            }
        }
    }
}
