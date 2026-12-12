package com.smartwatch.app.ble

/**
 * KeepFit / GTR Mini wire protocol — 20-byte packets on
 * service 000056ff-…, write 33f3, notify 33f4.
 * Formats reverse-engineered from JYouPro 3.40.1 (see docs/).
 */
object Packets {
    const val SERVICE = "000056ff-0000-1000-8000-00805f9b34fb"
    const val TX = "000033f3-0000-1000-8000-00805f9b34fb"
    const val RX = "000033f4-0000-1000-8000-00805f9b34fb"

    /** Default app id used by JYouPro-style handshake. */
    const val DEFAULT_APP_ID = "a1b2c3d4-e5f6-4a7b-8c9d-0e1f2a3b4c5d"

    fun pkt(op: Int, vararg payload: Int): ByteArray {
        val b = ByteArray(20)
        b[0] = op.toByte()
        for (i in payload.indices) {
            b[1 + i] = (payload[i] and 0xFF).toByte()
        }
        return b
    }

    fun u32le(v: Int): ByteArray = byteArrayOf(
        (v and 0xFF).toByte(),
        ((v shr 8) and 0xFF).toByte(),
        ((v shr 16) and 0xFF).toByte(),
        ((v shr 24) and 0xFF).toByte(),
    )

    /** Same as u32le but as Int payload bytes for pkt(...). */
    fun u32leInts(v: Int): IntArray = intArrayOf(
        v and 0xFF,
        (v shr 8) and 0xFF,
        (v shr 16) and 0xFF,
        (v shr 24) and 0xFF,
    )

    // ---- opcodes ----
    const val OP_TIME = 0x01
    const val OP_PROFILE = 0x02
    const val OP_FIND_PHONE = 0x04
    const val OP_ANTILOST = 0x05
    const val OP_CAMERA = 0x07
    const val OP_DEVICE_ACTION = 0x06
    const val OP_IDLE = 0x08
    const val OP_SLEEP = 0x09
    const val OP_BATTERY = 0x0B
    const val OP_DEVICE_INFO = 0x0C
    const val OP_ALARM = 0x0D
    const val OP_ACTIVITY = 0x10
    const val OP_NOTIFY = 0x12
    const val OP_HR_LIVE_ON = 0x14
    const val OP_HR_LIVE_OFF = 0x15
    const val OP_HR_HISTORY = 0x16
    const val OP_AUTO_HR = 0x19
    const val OP_GOAL = 0x1A
    const val OP_RAISE_WAKE = 0x1B
    const val OP_ALARM_CONTENT = 0x1C
    const val OP_HOUR_FMT = 0x1D
    const val OP_LANG = 0x21
    const val OP_WEATHER = 0x22
    const val OP_BP = 0x23
    const val OP_SPORT = 0x25
    const val OP_HR_ZONE = 0x26
    const val OP_REMINDER = 0x31
    const val OP_WALLPAPER = 0x36
    const val OP_SPO2 = 0x3E
    const val OP_FEATURE_BITS = 0x20
    const val OP_PING = 0x3A
    const val OP_CALL_STATE = 0x43
    const val OP_APP_ID = 0x48
    const val OP_VOLUME = 0x49
    const val OP_SUB = 0x78

    // notify type IDs (KeepFitConstants)
    const val NOTIFY_PHONE = 0
    const val NOTIFY_SMS = 1
    const val NOTIFY_WECHAT = 2
    const val NOTIFY_QQ = 3
    const val NOTIFY_FACEBOOK = 4
    const val NOTIFY_SKYPE = 5
    const val NOTIFY_TWITTER = 6
    const val NOTIFY_WHATSAPP = 7
    const val NOTIFY_LINE = 8
    const val NOTIFY_KAKAO = 9
    const val NOTIFY_INSTAGRAM = 13
    const val NOTIFY_TELEGRAM = 20
    const val NOTIFY_GENERIC = 10

    fun appId(id: String = DEFAULT_APP_ID): ByteArray {
        // Gadgetbridge: Arrays.copyOf(phoneUuid.bytes, 19) — 19 data bytes after cmd.
        val raw = id.encodeToByteArray()
        val padded = ByteArray(19)
        raw.copyInto(padded, 0, 0, minOf(raw.size, 19))
        return pkt(OP_APP_ID, *padded.map { it.toInt() and 0xFF }.toIntArray())
    }

    /** JYou setUserInfo (GB KeepFitDeviceSupport): [genderAge, heightCm, weightKg, unit]. */
    fun userInfo(male: Boolean, age: Int, heightCm: Int, weightKg: Int, unit: Int = 0): ByteArray {
        val genderAge = (if (male) 0x80 else 0) or (age and 0x7F)
        return pkt(OP_PROFILE, genderAge, heightCm, weightKg, unit)
    }

    fun ping(): ByteArray = pkt(OP_PING)

    fun battery(): ByteArray = pkt(OP_BATTERY)

    /** GB getDeviceInfo (0x0C) — firmware/CID/DID; sent during postConnectInit. */
    fun deviceInfo(): ByteArray = pkt(OP_DEVICE_INFO)

    fun featureBits(): ByteArray = pkt(OP_FEATURE_BITS)

    /**
     * setDateTime — **GB KeepFit format**: `[0x01, localSec u32le]` (4 data bytes only).
     * localSec = (utcMillis + tzOffsetMillis) / 1000 (local wall-clock).
     * (JYouPro also appended a tz-hours byte; GB omits it and works on GTR Mini.)
     */
    fun timeSync(epochUtc: Long, tzOffsetMs: Int): ByteArray {
        val localSec = ((epochUtc * 1000 + tzOffsetMs) / 1000).toInt()
        return pkt(OP_TIME, *u32leInts(localSec))
    }

    /**
     * Auto-HR schedule (GB setAutoHeartMode → 0x19):
     * `[0x19, startH, startM, endH, endM, enable, interval, duration]`.
     * GB clamp: if duration ≥ interval → duration = interval−1,
     * or (interval=15, duration=2) when interval ≤ 1. GB uses duration=2.
     */
    fun autoHr(enable: Boolean, intervalMin: Int = 1): ByteArray {
        var interval = intervalMin.coerceIn(1, 254)
        var duration = 2
        if (duration >= interval) {
            if (interval > 1) duration = interval - 1
            else {
                interval = 15
                duration = 2
            }
        }
        return pkt(OP_AUTO_HR, 0, 0, 23, 59, if (enable) 1 else 0, interval, duration)
    }

    /**
     * Live HR (GB setLiveHeartRateEnabled):
     * start `[0x14, 0,0,0,0, slot]` · stop `[0x15, 0,0,0,0, slot]`.
     * slot **0 = HR test**, **1 = realtime continuous** (GB onHeartRateTest vs onEnableRealtimeHR).
     */
    fun hrLive(on: Boolean, slot: Int = 0): ByteArray =
        if (on) {
            pkt(OP_HR_LIVE_ON, 0, 0, 0, 0, slot)
        } else {
            pkt(OP_HR_LIVE_OFF, 0, 0, 0, 0, slot)
        }

    /** getCurSportData → current steps/distance/calories push (JYouPro opcode 0x03). */
    const val OP_CUR_SPORT = 0x03
    fun curSport(): ByteArray = pkt(OP_CUR_SPORT)

    /**
     * getDataByDay / offline pulls (vendor BluetoothLeService):
     *   type 1 activity+sleep → TX 0x10 day  (RX 0x10 step-mins + 0x11 sleep-mins)
     *   type 2 HR hist        → TX 0x16 day  (RX F0/AA/A0/FF framing)
     *   type 12 temperature   → TX 0x39 day  (NOT steps)
     *   SpO2 offline          → TX 0x40 day  (RX 0x40, 15×1-min % @5..19)
     *   multi-sport day       → TX 0x25 day  (RX 0x25 packed 6 samples)
     * payload byte1 = day offset (0 = today).
     */
    fun requestDay(kind: String, dayOffset: Int = 0): ByteArray = when (kind) {
        "activity", "sleep", "steps" -> pkt(OP_ACTIVITY, dayOffset)
        "hr" -> pkt(OP_HR_HISTORY, dayOffset)
        "spo2" -> pkt(OP_SPO2_DAY, dayOffset)
        "sport" -> pkt(OP_SPORT_DAY, dayOffset)
        "temp" -> pkt(OP_TEMP_DAY, dayOffset)
        else -> pkt(OP_ACTIVITY, dayOffset)
    }

    const val OP_SPO2_DAY = 0x40
    const val OP_SPORT_DAY = 0x25
    const val OP_TEMP_DAY = 0x39

    /** Wallpaper / dial OTA state (JYouPro setDeviceWallpaperState / setDeviceDialState). */
    fun wallpaperState(state: Int): ByteArray = pkt(OP_WALLPAPER, state)
    fun dialState(state: Int): ByteArray = pkt(OP_DIAL, state)
    const val OP_DIAL = 0x35

    fun hrZone(enable: Boolean, low: Int, high: Int): ByteArray =
        pkt(OP_HR_ZONE, if (enable) 1 else 0, low, high)

    fun stepGoal(steps: Int): ByteArray = pkt(OP_GOAL, *u32leInts(steps))

    fun hourFormat(hour24: Boolean): ByteArray = pkt(OP_HOUR_FMT, if (hour24) 1 else 0)

    fun antilost(on: Boolean): ByteArray = pkt(OP_ANTILOST, if (on) 1 else 0)

    fun findPhone(seconds: Int): ByteArray = pkt(OP_FIND_PHONE, seconds.coerceIn(0, 10))

    fun camera(on: Boolean): ByteArray = pkt(OP_CAMERA, if (on) 1 else 0)

    fun raiseWake(
        lift: Boolean = true,
        vibrate: Boolean = true,
        dnd: Boolean = false,
        dndStartH: Int = 0, dndStartM: Int = 0,
        dndEndH: Int = 0, dndEndM: Int = 0,
        callNotMuted: Boolean = true,
        shortVib: Boolean = false,
        wearMode: Int = 0,
        lightDegree: Int = 2, // 1→20%,2→40%,3→60%,4→80%,5→100%
    ): ByteArray = pkt(
        OP_RAISE_WAKE,
        if (lift) 1 else 0,
        if (vibrate) 1 else 0, 0, 0,
        if (dnd) 1 else 0, dndStartH, dndStartM, dndEndH, dndEndM,
        if (callNotMuted) 1 else 0,
        if (shortVib) 1 else 0,
        wearMode,
        // setDeviceInfo2 maps level → percent at byte 13 (not raw 1–5)
        when (lightDegree) { 1 -> 20; 2 -> 40; 3 -> 60; 5 -> 100; else -> 80 },
    )

    fun bp(mode: Int): ByteArray = pkt(OP_BP, mode) // 0 off, 1 start, 2/3 mid, never 4 (reset)

    /**
     * SpO2 measure = vendor setSpoMode/openSpo: TX 0x23 byte1 = 2 (on) / 0 (off).
     * RX 0x23 ack · 0x24 sensor frames. (Old 0x3E path does NOT open the page.)
     */
    fun spo2(on: Boolean): ByteArray = pkt(OP_BP, if (on) 2 else 0)

    /**
     * Call state ping. shortcut: only state=0 is safe — non-zero reboots GTR Mini,
     * upgrade when classic-HFP/ConnectionService docs exist.
     */
    fun callState(state: Int, a: Int = 0, b: Int = 0, c: Int = 0): ByteArray =
        pkt(OP_CALL_STATE, state, a, b, c)

    fun volume(curMusic: Int, maxMusic: Int, curCall: Int, maxCall: Int): ByteArray =
        pkt(OP_VOLUME, curMusic, maxMusic, curCall, maxCall)

    /**
     * SetScreenLightTime — 0x78 sub 10, byte2 = seconds (5/10/15/30 accepted by GTR Mini).
     * JYouPro stores seconds-ish; we send the second count directly.
     */
    fun screenLightTime(seconds: Int): ByteArray =
        pkt(OP_SUB, 10, seconds.coerceIn(1, 60))

    fun touchMode(mode: Int): ByteArray = pkt(OP_SUB, 9, mode)

    /** GB setLanguage: `lang-CC` UTF-8 padded to **19 bytes** (Arrays.copyOf → 19). */
    fun language(tag: String): ByteArray {
        val raw = tag.encodeToByteArray()
        val padded = ByteArray(19)
        raw.copyInto(padded, 0, 0, minOf(raw.size, 19))
        return pkt(OP_LANG, *padded.map { it.toInt() and 0xFF }.toIntArray())
    }

    fun sleepWindow(
        noonStartH: Int, noonStartM: Int, noonEndH: Int, noonEndM: Int,
        nightStartH: Int, nightStartM: Int, nightEndH: Int, nightEndM: Int,
    ): ByteArray = pkt(
        OP_SLEEP,
        noonStartH, noonStartM, noonEndH, noonEndM,
        nightStartH, nightStartM, nightEndH, nightEndM,
    )

    /**
     * setIdleTime — vendor JYouPro: `setIdleTime(snooze * 60, …)` i.e. period in **seconds**.
     * `periodMin == 0` disables. Window is hours/minutes.
     */
    fun sedentary(periodMin: Int, startH: Int, startM: Int, endH: Int, endM: Int): ByteArray {
        val secs = (if (periodMin <= 0) 0 else periodMin * 60)
        val s = u32le(secs)
        return pkt(OP_IDLE, s[0].toInt(), s[1].toInt(), s[2].toInt(), s[3].toInt(), startH, startM, endH, endM)
    }

    /**
     * setReminder — vendor: `setReminder(snooze * 60, sh, sm, eh, em, type, type)`.
     * Last two payload bytes are **type** (1=drink, 2=medicine), not type+0.
     * `periodMin == 0` disables.
     */
    fun reminder(
        periodMin: Int,
        startH: Int, startM: Int, endH: Int, endM: Int,
        type: Int, // 1=drink 2=medicine
    ): ByteArray {
        val secs = (if (periodMin <= 0) 0 else periodMin * 60)
        val s = u32le(secs)
        return pkt(
            OP_REMINDER,
            s[0].toInt(), s[1].toInt(), s[2].toInt(), s[3].toInt(),
            startH, startM, endH, endM, type, type,
        )
    }

    /**
     * GB setWeatherData (0x22) — 17 data bytes, **no dayIndex**:
     * `[ts u32le | 0,0,0,0 | min°C, max°C, aq, pm25 u16le, uv, aqi u16le, cur°C]`.
     * Temps are Celsius (GB WeatherSpec is Kelvin and subtracts 273).
     */
    fun weather(
        ts: Long,
        low: Int, high: Int,
        aq: Int, pm25: Int, uv: Int, aqi: Int, cur: Int,
    ): ByteArray {
        val t = u32le(ts.toInt())
        val p = u32le(pm25)
        val q = u32le(aqi)
        return pkt(
            OP_WEATHER,
            t[0].toInt(), t[1].toInt(), t[2].toInt(), t[3].toInt(),
            0, 0, 0, 0,
            low, high, aq,
            p[0].toInt(), p[1].toInt(),
            uv,
            q[0].toInt(), q[1].toInt(),
            cur,
        )
    }

    /**
     * Multi-packet message notification (0x12).
     * pack1: [12, total, 1, 0, type, id…]
     * pack2: title (≤17 B @ offset 3)
     * pack3+: content chunks of 17 B.
     */
    fun notifyPackets(nlId: String, type: Int, title: String, content: String): List<ByteArray> {
        val idBytes = nlId.encodeToByteArray().take(15)
        val titleBytes = title.encodeToByteArray().take(17)
        val contentBytes = content.encodeToByteArray()
        val len = contentBytes.size
        val total = when {
            len == 0 -> 3
            len % 17 != 0 -> len / 17 + 3
            else -> len / 17 + 2
        }
        val out = ArrayList<ByteArray>(total)
        val p1 = ByteArray(20)
        p1[0] = OP_NOTIFY.toByte()
        p1[1] = total.toByte()
        p1[2] = 1
        p1[3] = 0
        p1[4] = type.toByte()
        idBytes.forEachIndexed { i, b -> p1[5 + i] = b }
        out += p1

        val p2 = ByteArray(20)
        p2[0] = OP_NOTIFY.toByte()
        p2[1] = total.toByte()
        p2[2] = 2
        titleBytes.forEachIndexed { i, b -> p2[3 + i] = b }
        out += p2

        if (len == 0) {
            val p3 = ByteArray(20)
            p3[0] = OP_NOTIFY.toByte()
            p3[1] = total.toByte()
            p3[2] = 3
            out += p3
        } else {
            var off = 0
            var packNo = 3
            while (off < len && packNo <= total) {
                val chunk = contentBytes.copyOfRange(off, minOf(off + 17, len))
                val p = ByteArray(20)
                p[0] = OP_NOTIFY.toByte()
                p[1] = total.toByte()
                p[2] = packNo.toByte()
                chunk.forEachIndexed { i, b -> p[3 + i] = b }
                out += p
                off += 17
                packNo++
            }
        }
        return out
    }

    /** Alias used by Device UI. */
    fun alarmPackets(id: Int, enable: Boolean, hour: Int, minute: Int, label: String = ""): List<ByteArray> =
        alarm(id, hour, minute, single = true, enable = enable, label = label)

    fun alarm(
        id: Int,
        hour: Int, minute: Int,
        single: Boolean = true,
        days: BooleanArray = BooleanArray(7), // Sun..Sat
        enable: Boolean = true,
        label: String = "",
    ): List<ByteArray> {
        val main = pkt(
            OP_ALARM,
            id,
            if (enable) 1 else 0,
            hour, minute,
            if (days[0]) 1 else 0, if (days[1]) 1 else 0, if (days[2]) 1 else 0,
            if (days[3]) 1 else 0, if (days[4]) 1 else 0, if (days[5]) 1 else 0,
            if (days[6]) 1 else 0,
            if (single) 1 else 0,
        )
        // JYouPro setNormalAlarm0: content only when label non-empty (length 0 → nPiece 0, no 0x1C)
        if (label.isEmpty()) return listOf(main)
        // [0x1C, (end<<7)|(chunk<<4)|id, text…] up to 3 chunks of 18 B
        val bytes = label.encodeToByteArray().take(54)
        val out = mutableListOf(main)
        if (bytes.isEmpty()) return out
        val nPiece = (bytes.size + 17) / 18
        var off = 0
        for (chunk in 0 until nPiece) {
            val end = if (chunk == nPiece - 1) 1 else 0
            val take = minOf(18, bytes.size - off)
            val c = ByteArray(20)
            c[0] = OP_ALARM_CONTENT.toByte()
            c[1] = ((end shl 7) or (chunk shl 4) or id).toByte()
            for (i in 0 until take) c[2 + i] = bytes[off + i]
            out += c
            off += take
        }
        return out
    }

    /**
     * Gadgetbridge/JYou alarm wire — the format THIS watch actually stores
     * (verified: alarm appeared on-watch via Gadgetbridge; the 20-byte 0x0D
     * JYouPro packet is echoed by the firmware but never stored).
     *
     * Frame (10 B): [cmd, hour i32BE, minute i32BE, sum(bytes0..8)].
     * slot 0..2 -> cmd 0x09 / 0x22 / 0x23; disabled = hour/minute -1
     * (0xFFFFFFFF each). Daily only — the JYou dialect has no day mask.
     */
    fun alarmJyou(slot: Int, hour: Int, minute: Int, enabled: Boolean): ByteArray {
        val cmd = when (slot) {
            0 -> 0x09
            1 -> 0x22
            2 -> 0x23
            else -> return ByteArray(0)
        }
        val h = if (enabled) hour else -1
        val m = if (enabled) minute else -1
        val p = byteArrayOf(
            cmd.toByte(),
            ((h ushr 24) and 0xFF).toByte(), ((h ushr 16) and 0xFF).toByte(),
            ((h ushr 8) and 0xFF).toByte(), (h and 0xFF).toByte(),
            ((m ushr 24) and 0xFF).toByte(), ((m ushr 16) and 0xFF).toByte(),
            ((m ushr 8) and 0xFF).toByte(), (m and 0xFF).toByte(),
            0,
        )
        var sum = 0
        for (i in 0 until 9) sum += p[i].toInt()
        p[9] = sum.toByte()
        return p
    }
}
