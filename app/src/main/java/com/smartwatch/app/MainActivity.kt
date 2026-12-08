package com.smartwatch.app

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.smartwatch.app.call.CellularCallMonitor
import com.smartwatch.app.ble.DeviceActionDispatcher
import com.smartwatch.app.ui.screens.RootNav
import com.smartwatch.app.ui.theme.SmartwatchTheme

class MainActivity : ComponentActivity() {

    private lateinit var cellular: CellularCallMonitor
    private lateinit var actions: DeviceActionDispatcher

    /** Called from the pre-entry permission screen after runtime grants. */
    fun onPermissionsChanged() {
        if (androidx.core.content.ContextCompat.checkSelfPermission(
                this, Manifest.permission.READ_PHONE_STATE
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            cellular.start(this)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as SmartwatchApp
        cellular = CellularCallMonitor(app)
        actions = DeviceActionDispatcher(app)
        actions.attach(this)

        // Runtime permissions are requested from the pre-entry PermissionScreen
        // (Gadgetbridge-style), not automatically here.

        setContent {
            val themeMode by app.settings.themeMode.collectAsState()
            SmartwatchTheme(mode = themeMode) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    RootNav(app = app)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        cellular.start(this)
        val app = application as SmartwatchApp
        app.settings.watchAddr.value?.takeIf { it.isNotBlank() }?.let { addr ->
            // Recover real device name for the entry card (once)
            if (app.settings.watchName.value == null) {
                try {
                    val bm = getSystemService(android.bluetooth.BluetoothManager::class.java)
                    val n = bm?.adapter?.getRemoteDevice(addr)?.name
                    if (!n.isNullOrBlank()) app.settings.setWatchName(n)
                } catch (_: Throwable) {
                }
            }
            if (app.keepFit.state.value == com.smartwatch.app.ble.LinkState.DISCONNECTED) {
                app.keepFit.connect(addr)
            }
        }
    }

    override fun onStop() {
        cellular.stop(this)
        super.onStop()
    }

    override fun onDestroy() {
        actions.detach(this)
        super.onDestroy()
    }
}
