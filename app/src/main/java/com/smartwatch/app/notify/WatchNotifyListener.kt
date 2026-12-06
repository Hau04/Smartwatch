package com.smartwatch.app.notify

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.smartwatch.app.SmartwatchApp
import com.smartwatch.app.call.CallBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Forwards phone notifications to the watch.
 *
 * WhatsApp optimizations vs JYouPro NLService:
 *  - stickers/media → readable "sent a sticker" etc. (NotifyMapper)
 *  - VoIP calls → CallBridge 0x43 accept/decline UI instead of 0x12 text
 */
class WatchNotifyListener : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var lastKey = ""
    private var lastAt = 0L

    override fun onListenerConnected() {
        // replay active calls so a reconnect mid-call still shows UI
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return // our own
        val n = sbn.notification ?: return
        val extras = n.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
        val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            ?: extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?: n.tickerText?.toString()
            ?: ""
        val category = n.category

        val app = application as? SmartwatchApp ?: return
        val client = app.keepFit
        val calls = app.callBridge

        // --- VoIP / WhatsApp call → in-call UI (not a text push) ---
        if (NotifyMapper.isVoipCall(pkg, title, text, category)) {
            calls.onVoipIncoming()
            return
        }
        // call cancelled / answered elsewhere
        if (category == "call" && sbn.isClearable) {
            // posted then removed quickly — removal path handles end
        }

        // clearable call notifications that disappear → end call UI
        // (onNotificationRemoved covers this)

        val mapped = NotifyMapper.map(pkg, title, text, category) ?: return
        val key = "$pkg|${mapped.user}|${mapped.text}"
        val now = System.currentTimeMillis()
        if (key == lastKey && now - lastAt < 20_000) return
        lastKey = key
        lastAt = now

        val id = (now and 0x7FFFFFFF).toString()
        val packets = Packets.notifyPackets(id, mapped.type, mapped.user, mapped.text)
        scope.launch {
            for (p in packets) {
                client.send(p)
                delay(80)
            }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        val pkg = sbn?.packageName ?: return
        val n = sbn.notification ?: return
        if (n.category == "call" || pkg.startsWith("com.whatsapp")) {
            val text = n.extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
            val title = n.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
            if (NotifyMapper.isVoipCall(pkg, title, text, n.category)) {
                (application as? SmartwatchApp)?.callBridge?.onVoipEnded()
            }
        }
    }
}
