package com.smartwatch.app.call

import com.smartwatch.app.ble.KeepFitClient

/**
 * Tracks call/VoIP activity. Does NOT drive the watch in-call UI over LE:
 * non-zero 0x43 reboots the GTR Mini (JYouPro only writes zeros); native
 * accept/decline comes from classic HFP when the watch is paired.
 * VoIP alerts are type-0 text via WatchNotifyListener.
 */
class CallBridge(@Suppress("unused") private val client: KeepFitClient) {

    @Volatile private var activeVoip = false

    /** Cellular state (TelephonyManager) — HFP already shows call UI on watch. */
    fun onCellularState(state: Int, number: String? = null) = Unit

    fun onVoipIncoming() {
        activeVoip = true
    }

    fun onVoipEnded() {
        activeVoip = false
    }

    /** Watch answer (device-action 8) — system/HFP handles cellular answer. */
    fun onWatchAnswer() = Unit

    /** Watch end (device-action 4). */
    fun onWatchEnd() {
        activeVoip = false
    }
}
