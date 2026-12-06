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
 *  - long bodies → word-boundary truncate to watch screen budget (fitBody)
 *  - VoIP calls → type-0 PHONE alert (NEVER 0x43 state=1: reboots the watch)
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

        // --- VoIP / WhatsApp call: type-0 PHONE alert, never 0x43 state=1 ---
        if (NotifyMapper.isVoipCall(pkg, title, text, category)) {
            calls.onVoipIncoming()
            val who = NotifyMapper.fitTitle(title.trim().ifEmpty { pkg.substringAfterLast('.') })
            val body = NotifyMapper.fitBody(
                when {
                    text.contains("video", ignoreCase = true) -> "WhatsApp video call"
                    text.contains("voice", ignoreCase = true) -> "WhatsApp voice call"
                    else -> "Incoming call"
                }
            )
            val id = (System.currentTimeMillis() and 0x7FFFFFFF).toString()
            scope.launch {
                for (p in Packets.notifyPackets(id, Packets.NOTIFY_PHONE, who, body)) {
                    client.send(p)
                    delay(80)
                }
            }
            return
        }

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
