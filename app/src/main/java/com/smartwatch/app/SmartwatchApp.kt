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
    }
}
