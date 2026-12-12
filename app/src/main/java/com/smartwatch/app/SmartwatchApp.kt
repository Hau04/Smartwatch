package com.smartwatch.app

import android.app.Application
import com.smartwatch.app.ble.KeepFitClient
import com.smartwatch.app.call.CallBridge
import com.smartwatch.app.data.SettingsRepo

class SmartwatchApp : Application() {
    lateinit var keepFit: KeepFitClient
        private set
    lateinit var callBridge: CallBridge
        private set
    lateinit var settings: SettingsRepo
        private set

    override fun onCreate() {
        super.onCreate()
        settings = SettingsRepo(this)
        keepFit = KeepFitClient(this)
        callBridge = CallBridge(keepFit)
        // Cold-start resume: after a service/process restart the supervisor
        // reconnects to the saved watch without waiting for the UI.
        settings.watchAddr.value?.takeIf { it.isNotBlank() }?.let { keepFit.autoConnect(it) }
        // BT gate: while this process lives, the keep-alive service follows
        // the radio (stops on BT off, restarts on BT on — see BtStateReceiver).
        androidx.core.content.ContextCompat.registerReceiver(
            this,
            BtStateReceiver(),
            android.content.IntentFilter(android.bluetooth.BluetoothAdapter.ACTION_STATE_CHANGED),
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }
}
