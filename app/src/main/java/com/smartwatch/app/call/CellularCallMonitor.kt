package com.smartwatch.app.call

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.smartwatch.app.SmartwatchApp

/**
 * Cellular call state → CallBridge. Registered from MainActivity when
 * READ_PHONE_STATE is granted.
 */
class CellularCallMonitor(private val app: SmartwatchApp) {

    private var listener: PhoneStateListener? = null
    private var callback: TelephonyCallback? = null
    private var registered = false

    @Suppress("MissingPermission")
    fun start(context: Context) {
        if (registered) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE)
            != PackageManager.PERMISSION_GRANTED
        ) return
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        if (Build.VERSION.SDK_INT >= 31) {
            val cb = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                override fun onCallStateChanged(state: Int) {
                    app.callBridge.onCellularState(state)
                }
            }
            callback = cb
            tm.registerTelephonyCallback(context.mainExecutor, cb)
        } else {
            @Suppress("DEPRECATION")
            val l = object : PhoneStateListener() {
                @Deprecated("Deprecated in Java")
                override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                    app.callBridge.onCellularState(state, phoneNumber)
                }
            }
            listener = l
            @Suppress("DEPRECATION")
            tm.listen(l, PhoneStateListener.LISTEN_CALL_STATE)
        }
        registered = true
    }

    fun stop(context: Context) {
        if (!registered) return
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        if (Build.VERSION.SDK_INT >= 31) {
            callback?.let { tm.unregisterTelephonyCallback(it) }
        } else {
            @Suppress("DEPRECATION")
            listener?.let { tm.listen(it, PhoneStateListener.LISTEN_NONE) }
        }
        registered = false
    }
}
