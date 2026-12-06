package com.smartwatch.app.notify

import com.smartwatch.app.ble.Packets

/**
 * Maps Android notifications → KeepFit 0x12 type IDs + sanitized text.
 *
 * Improvements over JYouPro (which only forwards raw tickerText):
 *  1. WhatsApp stickers / media placeholders → readable phrase
 *     (JYouPro shows "send a sticker" or the empty placeholder).
 *  2. Long bodies → [fitBody] word-boundary truncation (watch screen is short).
 *  3. WhatsApp / VoIP calls → type-0 PHONE alert with clear wording.
 *     NEVER push 0x43 state=1 — GTR Mini firmware reboots (JYouPro only
 *     writes 0x43 zeros; native accept/decline needs classic HFP).
 */
object NotifyMapper {

    data class Mapped(val type: Int, val user: String, val text: String)

    /**
     * Watch text budget. The GTR Mini screen only renders a short body;
     * longer0x12 multi-packets are sent but cut off on-device (probed).
     * Word-boundary truncate + ellipsis so the start of the message stays readable.
     */
    const val WATCH_BODY_MAX = 120
    const val WATCH_TITLE_MAX = 17 // pack-2 title field is 17 bytes

    private val pkgType = mapOf(
        "com.whatsapp" to Packets.NOTIFY_WHATSAPP,
        "com.whatsapp.w4b" to Packets.NOTIFY_WHATSAPP,
        "com.facebook.orca" to Packets.NOTIFY_FACEBOOK,
        "com.facebook.katana" to Packets.NOTIFY_FACEBOOK,
        "org.telegram.messenger" to Packets.NOTIFY_TELEGRAM,
        "com.skype.raider" to Packets.NOTIFY_SKYPE,
        "jp.naver.line.android" to Packets.NOTIFY_LINE,
        "com.tencent.mm" to Packets.NOTIFY_WECHAT,
        "com.tencent.mobileqq" to Packets.NOTIFY_QQ,
        "com.twitter.android" to Packets.NOTIFY_TWITTER,
        "com.instagram.android" to Packets.NOTIFY_INSTAGRAM,
        "com.viber.voip" to 19,
        "com.snapchat.android" to 15,
        "com.zhiliaoapp.musically" to 27,
        "com.google.android.gm" to 28,
    )

    // WhatsApp / media placeholder strings (EN + common localizations JYouPro fails on)
    private val stickerPhrases = setOf(
        "sticker", "sticker sent", "sent a sticker", "send a sticker",
        "a sticker", "stickers", "📄 sticker",
    )
    private val mediaPhrases = mapOf(
        Regex("""^\s*(?:📷|photo|image|picture|gif)\s*$""", RegexOption.IGNORE_CASE) to "sent a photo",
        Regex("""^\s*(?:🎬|video|video note)\s*$""", RegexOption.IGNORE_CASE) to "sent a video",
        Regex("""^\s*(?:🎤|audio|voice message|voice note)\s*$""", RegexOption.IGNORE_CASE) to "sent a voice message",
        Regex("""^\s*(?:📄|document|file)\s*$""", RegexOption.IGNORE_CASE) to "sent a document",
        Regex("""^\s*(?:📍|location)\s*$""", RegexOption.IGNORE_CASE) to "sent a location",
        Regex("""^\s*(?:👤|contact|contact card)\s*$""", RegexOption.IGNORE_CASE) to "sent a contact",
        Regex("""^\s*(?:😀|emoji)\s*$""", RegexOption.IGNORE_CASE) to "sent an emoji",
        Regex("""^\s*/\s*$""") to "sent a sticker", // WhatsApp sometimes ships "/"
    )

    /** WhatsApp call / VoIP patterns → route to CallBridge, not 0x12. */
    private val voipCallPatterns = listOf(
        Regex("""incoming (?:voice|video) call""", RegexOption.IGNORE_CASE),
        Regex("""whatsapp (?:voice|video) call""", RegexOption.IGNORE_CASE),
        Regex("""^incoming call$""", RegexOption.IGNORE_CASE),
        Regex("""calling\.\.\.""", RegexOption.IGNORE_CASE),
        Regex("""tap to (?:answer|return to call)""", RegexOption.IGNORE_CASE),
        Regex("""\bvoip\b""", RegexOption.IGNORE_CASE),
    )

    private val callCategory = "call"

    /**
     * @return null when this notification is a call and must go through CallBridge.
     */
    fun map(
        pkg: String,
        title: String,
        text: String,
        category: String? = null,
        isWhatsApp: Boolean = pkg.startsWith("com.whatsapp"),
    ): Mapped? {
        if (isVoipCall(pkg, title, text, category)) {
            // Fallback if caller didn't handle VoIP first: PHONE type, not dropped.
            val type = Packets.NOTIFY_PHONE
            val user = fitTitle(title.trim().ifEmpty { pkg.substringAfterLast('.') })
            val body = fitBody(
                if (text.contains("call", ignoreCase = true)) text else "Incoming call"
            )
            return Mapped(type, user, body)
        }

        val type = pkgType[pkg] ?: guessType(pkg)
        val user = fitTitle(title.trim().ifEmpty { pkg.substringAfterLast('.') })
        val raw = if (isWhatsApp) sanitizeWhatsApp(text) else text.trim().ifEmpty { "(empty)" }
        return Mapped(type, user, fitBody(raw))
    }

    /** Hard-cut title to the 17-byte pack-2 field (UTF-8 safe). */
    fun fitTitle(title: String): String {
        val bytes = title.encodeToByteArray()
        if (bytes.size <= WATCH_TITLE_MAX) return title
        var end = WATCH_TITLE_MAX
        // back up to UTF-8 boundary
        while (end > 0 && (bytes[end].toInt() and 0xC0) == 0x80) end--
        return bytes.copyOf(end).decodeToString() + "…"
    }

    /**
     * Fit body to what the watch screen can show: word-boundary truncate
     * at [WATCH_BODY_MAX] chars with a trailing ellipsis. Multi-line → first line first.
     */
    fun fitBody(text: String, max: Int = WATCH_BODY_MAX): String {
        val oneLine = text.replace('\n', ' ').replace('\r', ' ').trim()
        if (oneLine.length <= max) return oneLine
        val cut = oneLine.substring(0, max)
        val sp = cut.lastIndexOf(' ')
        // only prefer word boundary if it keeps most of the budget
        val base = if (sp >= max * 2 / 3) cut.substring(0, sp) else cut
        return base.trimEnd() + "…"
    }

    fun isVoipCall(pkg: String, title: String, text: String, category: String?): Boolean {
        val wa = pkg.startsWith("com.whatsapp")
        val tg = pkg == "org.telegram.messenger" || pkg == "org.telegram.messenger.web"
        val messenger = pkg == "com.facebook.orca"
        if (!(wa || tg || messenger)) {
            // still catch category=call from any dialer/VoIP app
            return category == callCategory
        }
        if (category == callCategory) return true
        val blob = "$title\n$text"
        return voipCallPatterns.any { it.containsMatchIn(blob) }
    }

    /** Rewrite WhatsApp sticker/media placeholders into readable phrases. */
    fun sanitizeWhatsApp(raw: String): String {
        val t = raw.trim()
        if (t.isEmpty()) return "sent a sticker" // WA stickers often ship empty text
        val lower = t.lowercase()
        if (lower in stickerPhrases) return "sent a sticker"
        for ((re, repl) in mediaPhrases) {
            if (re.matches(t)) return repl
        }
        // "…: " leftover after ticker split, or literal placeholder the watch firmware shows
        if (lower.contains("send a sticker") || lower.contains("sent sticker")) return "sent a sticker"
        return t
    }

    private fun guessType(pkg: String): Int = when {
        pkg.startsWith("com.google.android.apps.messaging") -> Packets.NOTIFY_SMS
        pkg == "com.android.mms" || pkg == "com.android.messaging" -> Packets.NOTIFY_SMS
        else -> Packets.NOTIFY_GENERIC
    }
}
