package com.smartwatch.app

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.smartwatch.app.call.CellularCallMonitor
import com.smartwatch.app.ble.DeviceActionDispatcher
import com.smartwatch.app.ui.screens.RootNav
import com.smartwatch.app.ui.theme.SmartwatchTheme

class MainActivity : ComponentActivity() {

    private lateinit var cellular: CellularCallMonitor
    private lateinit var actions: DeviceActionDispatcher

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { perms ->
            if (perms[Manifest.permission.READ_PHONE_STATE] == true) {
                cellular.start(this)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as SmartwatchApp
        cellular = CellularCallMonitor(app)
        actions = DeviceActionDispatcher(app)
        actions.attach(this)

        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        )

        setContent {
            SmartwatchTheme {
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
        app.settings.watchAddr.value?.let { addr ->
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
