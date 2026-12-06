package com.smartwatch.app.call

import com.smartwatch.app.ble.KeepFitClient
import com.smartwatch.app.ble.Packets

/**
 * Phone → watch call UI.
 *
 * Cellular: TelephonyCallback → [onCellularState].
 * WhatsApp / Telegram / Messenger VoIP: NotificationListenerService detects
 * CATEGORY_CALL (or text patterns) → [onVoipIncoming] — watch gets the same
 * accept/decline in-call screen as a normal call (opcode 0x43), which JYouPro
 * never does (it just dumps "Incoming video call" as a 0x12 text push).
 *
 * Watch → phone actions (KeepFit device-action):
 *  8 = answer ringing, 4 = end call — dispatched from BleActionDispatcher.
 */
class CallBridge(private val client: KeepFitClient) {

    enum class Cellular { IDLE, RINGING, OFFHOOK }

    @Volatile private var activeVoip = false
    @Volatile private var lastState: Int = -1

    /** Cellular phone state (TelephonyManager.CALL_STATE_*). */
    fun onCellularState(state: Int, number: String? = null) {
        val mapped = when (state) {
            1 -> STATE_INCOMING   // RINGING
            2 -> STATE_ACTIVE     // OFFHOOK
            else -> STATE_IDLE
        }
        // If a VoIP call is showing, don't let cellular idle clear it
        if (activeVoip && mapped == STATE_IDLE) return
        push(mapped)
    }

    /**
     * VoIP incoming detected from notification listener.
     *
     * HARDWARE CONSTRAINT (2026-12-06): do NOT send 0x43 state=1 — the GTR Mini
     * firmware reboots (JYouPro only ever writes 0x43 zeros). Native accept/decline
     * needs classic-HFP call indicators, which LE cannot inject. Until a
     * ConnectionService approach exists, VoIP is surfaced as a type-0 PHONE
     * notification by the listener instead of an in-call UI.
     */
    fun onVoipIncoming() {
        activeVoip = true
        // intentionally no 0x43 non-zero push — see comment above
    }

    /** VoIP notification removed / answered on phone. */
    fun onVoipEnded() {
        if (!activeVoip) return
        activeVoip = false
        push(STATE_IDLE)
    }

    /** Answer pressed on watch (device-action 8). Best-effort for cellular. */
    fun onWatchAnswer() {
        // Cellular ringing answer is handled by the system telecom path in
        // [AnswerController]; for VoIP the HeadsUpAction attempts the
        // notification's answer action. Here we only promote UI state.
        push(STATE_ACTIVE)
    }

    /** End pressed on watch (device-action 4). */
    fun onWatchEnd() {
        activeVoip = false
        push(STATE_IDLE)
    }

    private fun push(state: Int) {
        if (state == lastState) return
        lastState = state
        client.sendAsync(Packets.callState(state))
    }

    companion object {
        // Empirically accepted by GTR Mini (feature_test 0x43):
        // 0 = idle/ended → watch leaves call UI
        // 1 = incoming   → watch shows accept / decline
        // 2 = active     → watch shows in-call (after answer)
        const val STATE_IDLE = 0
        const val STATE_INCOMING = 1
        const val STATE_ACTIVE = 2
    }
}
