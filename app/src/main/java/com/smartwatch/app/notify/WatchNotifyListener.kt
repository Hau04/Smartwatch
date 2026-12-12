package com.smartwatch.app.notify

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.smartwatch.app.SmartwatchApp
import com.smartwatch.app.ble.Packets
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

        // --- Media / player now-playing spam ---
        // While watching a movie or listening to music, players re-post the track
        // title on every seek/pause. Those are transport status, not messages.
        if (isMediaPlayerNotification(n, pkg, extras)) return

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

        // Do Not Disturb — quiet hours hold message pushes back (the VoIP
        // call alert above still passes, matching the watch's separate call flag)
        val dev2 = app.settings.getDev2()
        if (dev2.dnd) {
            val cal = java.util.Calendar.getInstance()
            val cur = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
            val s = dev2.dsh * 60 + dev2.dsm
            val e = dev2.deh * 60 + dev2.dem
            val quiet = if (s <= e) cur in s until e else cur >= s || cur < e
            if (quiet) return
        }

        val mapped = NotifyMapper.map(pkg, title, text, category)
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

    /**
     * True for player/transport "now playing" notifications that should never
     * reach the watch (movie title / song name spam while media is active).
     */
    private fun isMediaPlayerNotification(
        n: Notification,
        pkg: String,
        extras: android.os.Bundle?,
    ): Boolean {
        // Standard transport category (media controls / playback status)
        if (n.category == Notification.CATEGORY_TRANSPORT) return true
        // MediaSession token attached (Spotify, YT Music, VLC, system player…)
        if (extras != null && extras.containsKey(Notification.EXTRA_MEDIA_SESSION)) return true
        // MediaStyle / DecoratedMediaCustomViewStyle templates
        val template = extras?.getCharSequence(Notification.EXTRA_TEMPLATE)?.toString() ?: ""
        if (template.contains("MediaStyle", ignoreCase = true) ||
            template.contains("DecoratedMedia", ignoreCase = true)
        ) return true
        // Ongoing progress bars from known players / player-like package names
        val ongoing = (n.flags and Notification.FLAG_ONGOING_EVENT) != 0
        if (ongoing) {
            val lower = pkg.lowercase()
            val mediaPkg = lower.contains("music") || lower.contains("player") ||
                lower.contains("video") || lower.contains("spotify") ||
                lower.contains("youtube") || lower.contains("netflix") ||
                lower.contains("vlc") || lower.contains("poweramp") ||
                lower.contains("tidal") || lower.contains("deezer") ||
                lower.contains("amazon.music") || lower.contains("audible") ||
                lower.contains("kodi") || lower.contains("plex")
            if (mediaPkg) return true
        }
        return false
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
