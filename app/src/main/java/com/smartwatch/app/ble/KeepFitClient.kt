package com.smartwatch.app.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

enum class LinkState { DISCONNECTED, CONNECTING, CONNECTED, READY }

/**
 * Watch→phone live workout stream (opcode 0x29): while a sport session is open
 * on the watch the firmware pushes ~1 s cadence (RE Task32: `29 01 <ts u32le>
 * <steps u32le> <calories u32le>`). [lastAt] = ms epoch of the latest frame;
 * [ended] flips true when the stream stops >8 s (workout finished on the watch).
 */
data class SportLive(
    val type: Int,
    val ts: Long,
    val steps: Int,
    val kcal: Int,
    val lastAt: Long,
    val ended: Boolean,
)

/**
 * Direct KeepFit GATT link: handshake with 0x48, pong 0x3a pings,
 * expose RX packets as a flow. No vendor SDK.
 */
/** One GPS track captured by the map workout screen: epoch-ms bounds + flat [lat, lng, lat, lng …]. */
data class GpsTrack(val t0: Long, val t1: Long, val pts: List<Double>)

class KeepFitClient(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeMutex = Mutex()
    /** Completes when onCharacteristicWrite fires for the in-flight TX. */
    private var writePending: kotlinx.coroutines.CompletableDeferred<Int>? = null

    /** File log — Honor encrypts logcat (HKS), so callbacks are traced to disk. */
    private fun log(msg: String) {
        try {
            val f = java.io.File(context.getExternalFilesDir(null) ?: context.filesDir, "keepfit.log")
            f.appendText("${System.currentTimeMillis()} $msg\n")
        } catch (_: Exception) {
        }
    }

    private var gatt: BluetoothGatt? = null
    private var txChar: BluetoothGattCharacteristic? = null

    private val _state = MutableStateFlow(LinkState.DISCONNECTED)
    val state: StateFlow<LinkState> = _state.asStateFlow()

    private val _packets = MutableSharedFlow<ByteArray>(extraBufferCapacity = 64)
    val packets: SharedFlow<ByteArray> = _packets.asSharedFlow()

    private val _battery = MutableStateFlow<Int?>(null)
    val battery: StateFlow<Int?> = _battery.asStateFlow()

    private val _hrBpm = MutableStateFlow<Int?>(null)
    val hrBpm: StateFlow<Int?> = _hrBpm.asStateFlow()

    private val _featureMask = MutableStateFlow<Long?>(null)
    val featureMask: StateFlow<Long?> = _featureMask.asStateFlow()

    // ── Watch-sourced health (JYouPro 0x03 / 0x10 / 0x16 / 0x23 / 0x3E) ──
    private val _stepsToday = MutableStateFlow<Int?>(null)
    val stepsToday: StateFlow<Int?> = _stepsToday.asStateFlow()
    private val _distanceM = MutableStateFlow<Float?>(null)
    val distanceM: StateFlow<Float?> = _distanceM.asStateFlow()
    private val _kcalToday = MutableStateFlow<Int?>(null)
    val kcalToday: StateFlow<Int?> = _kcalToday.asStateFlow()
    /** Last 7 days of steps (index 0 = today) from 0x39 day pulls + live 0x03. */
    private val _stepsWeek = MutableStateFlow<List<Int>>(emptyList())
    val stepsWeek: StateFlow<List<Int>> = _stepsWeek.asStateFlow()
    /** HR samples for today (bpm) from 0x16 history. */
    private val _hrHistory = MutableStateFlow<List<Pair<Long, Int>>>(emptyList())
    val hrHistory: StateFlow<List<Pair<Long, Int>>> = _hrHistory.asStateFlow()
    /** Sleep stage minutes for last night: deep/light/awake from 0x10 type-2 stream. */
    private val _sleepDeep = MutableStateFlow(0)
    val sleepDeep: StateFlow<Int> = _sleepDeep.asStateFlow()
    private val _sleepLight = MutableStateFlow(0)
    val sleepLight: StateFlow<Int> = _sleepLight.asStateFlow()
    private val _sleepAwake = MutableStateFlow(0)
    val sleepAwake: StateFlow<Int> = _sleepAwake.asStateFlow()
    private val _spo2Avg = MutableStateFlow<Int?>(null)
    val spo2Avg: StateFlow<Int?> = _spo2Avg.asStateFlow()
    private val _spo2Measuring = MutableStateFlow(false)
    val spo2Measuring: StateFlow<Boolean> = _spo2Measuring.asStateFlow()
    /** SpO2 history (utcSec → %) from 0x40 offline day pull. */
    private val _spo2History = MutableStateFlow<List<Pair<Long, Int>>>(emptyList())
    val spo2History: StateFlow<List<Pair<Long, Int>>> = _spo2History.asStateFlow()
    /** Multi-sport minute samples (utcSec, type, value) from 0x25 day pull. */
    private val _sportHistory = MutableStateFlow<List<Triple<Long, Int, Int>>>(emptyList())
    val sportHistory: StateFlow<List<Triple<Long, Int, Int>>> = _sportHistory.asStateFlow()
    private val _hrMeasuring = MutableStateFlow(false)
    val hrMeasuring: StateFlow<Boolean> = _hrMeasuring.asStateFlow()
    /** ms epoch of last valid 0x14 bpm — watchdog clears measuring if stream dies. */
    @Volatile private var lastHrSampleAt = 0L
    /** ms epoch when UI started an HR test (optimistic measuring; watchdog anchors here too). */
    @Volatile private var hrSessionStartAt = 0L

    /** UI tapped Start: flip button now; watchdog clears if no 0x14 sample within 5s. */
    fun hrTestStarted() {
        hrSessionStartAt = System.currentTimeMillis()
        _hrMeasuring.value = true
        log("hrTest start tap")
    }

    /**
     * Start-grace window: the watch needs ~11 s of sensor warmup after hrLive(true)
     * before its first 0x14 sample (measured on-device: tap → first sample ≈ +11 s,
     * same as sw55). During this window the command ACKs (rx0x15 close-ack, bpm=0
     * open/poke-acks) and the silent-watchdog must NOT drop the measuring flag —
     * otherwise the Start button sits idle while the watch measures, the user
     * re-taps, and every retap restarts the warmup, so a sample never lands.
     */
    private fun inHrStartGrace(): Boolean =
        hrSessionStartAt > 0 && System.currentTimeMillis() - hrSessionStartAt < 14_000L

    /** UI tapped Stop: flip button now; hrTestStopCmds() delivers the watch commands. */
    fun hrTestStopped() {
        _hrMeasuring.value = false
        log("hrTest stop tap")
    }

    /**
     * Stop commands for the HR test. Sent twice: the watch acked one stop with
     * rx0x15 but silently ignored another (log 7337859/7337918 — no ack), so
     * retry once before the autoHr-off cleanup.
     */
    fun hrTestStopCmds() {
        scope.launch {
            try {
                log("hrTest stop: close -> retry -> autoHr off")
                send(Packets.hrLive(false))
                delay(300)
                send(Packets.hrLive(false))
                delay(100)
                send(Packets.autoHr(false))
                log("hrTest stop cmds done")
            } catch (e: Exception) {
                log("hrTest stop cmds failed: $e")
            }
        }
    }

    /** True if a real 0x14 bpm sample arrived at/after [t] (for start-poke retry). */
    fun hasHrSampleSince(t: Long): Boolean = lastHrSampleAt >= t

    /** Watch → phone device-actions (opcode 0x06, byte1 = action int). */
    private val _deviceActions = MutableSharedFlow<Int>(extraBufferCapacity = 16)
    val deviceActions: SharedFlow<Int> = _deviceActions.asSharedFlow()

    /** One smartwatch found during Add Device scan. */
    data class FoundWatch(val address: String, val name: String, val rssi: Int)

    private val _foundWatches = MutableStateFlow<List<FoundWatch>>(emptyList())
    val foundWatches: StateFlow<List<FoundWatch>> = _foundWatches.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    /** Live watch-workout stream state (null = no0x29 seen this session). */
    private val _sportLive = MutableStateFlow<SportLive?>(null)
    val sportLive: StateFlow<SportLive?> = _sportLive.asStateFlow()

    /** ms epoch of last rx per opcode — response pacing for the history chain. */
    private val lastOpRx = java.util.concurrent.ConcurrentHashMap<Int, Long>()
    @Volatile private var lastSportRefreshAt = 0L

    private var lastPing = 0L
    private var keepaliveJob: kotlinx.coroutines.Job? = null
    private var hrWatchdogJob: kotlinx.coroutines.Job? = null
    private var scanStopJob: kotlinx.coroutines.Job? = null

    /** Auto-reconnect supervisor: true between connect() and explicit disconnect(). */
    @Volatile private var wantConnected = false
    @Volatile private var lastAddr: String? = null
    private var connectStartedAt = 0L
    private var supervisorRunning = false

    private val scanLock = Any()

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val dev = result.device ?: return
            val name = result.scanRecord?.deviceName ?: dev.name ?: return
            if (!isSmartWatchName(name)) return // filter buds / speakers / phones
            val item = FoundWatch(dev.address, name, result.rssi)
            synchronized(scanLock) {
                val cur = _foundWatches.value
                if (cur.none { it.address == item.address }) {
                    _foundWatches.value = (cur + item).sortedByDescending { it.rssi }
                }
            }
        }

        override fun onScanFailed(errorCode: Int) {
            _scanning.value = false
        }
    }

    /**
     * Smartwatch-only filter for the satellite scanner.
     * KeepFit bands advertise names like “GTR Mini”, “Watch”, “Band”, or a product code;
     * reject obvious audio / phone / PC gear.
     */
    private fun isSmartWatchName(raw: String): Boolean {
        val n = raw.lowercase()
        val deny = listOf(
            "buds", "headphone", "headset", "earbud", "airpods", "speaker",
            "soundbar", "audio", "car", "mouse", "keyboard", "tv ", "box",
            "hs-", "jbl", "harman", "sony wh", "wh-1000", "qc", "freebuds",
            "redmi buds", "oppo enco", "galaxy buds", "life p", "air3",
        )
        if (deny.any { n.contains(it) }) return false
        val allow = listOf(
            "watch", "band", "gtr", "fit", "tracker", "bracelet", "mibro",
            "smart", "wear", "clock", "mi band", "amazfit", "huami", "keepfit",
            "ibracelet", "gtr mini", "buds watch", // last is rare; still a watch
        )
        if (allow.any { n.contains(it) }) return true
        // Unknown short names: accept only if they look like product codes (e.g. “ELI-NX9” is phone — deny)
        val phoneish = listOf("phone", "sm-", "pixel", "iphone", "honor", "xiaomi", "redmi", "oppo", "vivo", "samsung")
        if (phoneish.any { n.contains(it) }) return false
        // Conservative: only accept if name is short and alphanumeric like a band model
        return n.length in 3..20 && n.any { it.isDigit() } && !n.contains("phone")
    }

    @SuppressLint("MissingPermission")
    fun startScan() {
        stopScan() // cancel any previous auto-stop so a new scan is not killed early
        try {
            val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
            val scanner = bm.adapter?.bluetoothLeScanner ?: return
            synchronized(scanLock) { _foundWatches.value = emptyList() }
            _scanning.value = true
            val settings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .build()
            scanner.startScan(null, settings, scanCallback)
            // auto-stop after 12s (job cancelled by next start/stopScan)
            scanStopJob = scope.launch {
                delay(12_000)
                stopScan()
            }
        } catch (_: Exception) {
            _scanning.value = false
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        scanStopJob?.cancel()
        scanStopJob = null
        if (!_scanning.value) return
        _scanning.value = false
        try {
            val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
            bm.adapter?.bluetoothLeScanner?.stopScan(scanCallback)
        } catch (_: Exception) {
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            log("connState status=$status newState=$newState")
            when (newState) {
                BluetoothGatt.STATE_CONNECTED -> {
                    // 20-byte frames fit default MTU 23 — do NOT requestMtu (stalls GATT queue).
                    // MUST discover services or handshake never runs and watch drops ~16 s.
                    val ok = try {
                        g.discoverServices()
                    } catch (e: Exception) {
                        log("discoverServices threw: $e")
                        false
                    }
                    log("discoverServices -> $ok")
                }
                BluetoothGatt.STATE_DISCONNECTED -> {
                    _state.value = LinkState.DISCONNECTED
                    keepaliveJob?.cancel()
                    txChar = null
                    try {
                        g.close()
                    } catch (_: Exception) {
                    }
                    if (gatt === g) gatt = null
                }
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            log("servicesDiscovered status=$status")
            if (status != BluetoothGatt.GATT_SUCCESS) {
                _state.value = LinkState.DISCONNECTED
                try {
                    g.disconnect()
                } catch (_: Exception) {
                }
                return
            }
            val service = g.getService(UUID.fromString(Packets.SERVICE))
            val all = g.services?.joinToString(",") { it.uuid.toString().substringBefore('-') } ?: ""
            log("services=[$all] keepFit=${service != null}")
            txChar = service?.getCharacteristic(UUID.fromString(Packets.TX))
            val rx = service?.getCharacteristic(UUID.fromString(Packets.RX))
            if (txChar == null || rx == null) {
                log("KEEPFIT SERVICE MISSING — disconnect")
                _state.value = LinkState.DISCONNECTED
                try {
                    g.disconnect()
                } catch (_: Exception) {
                }
                return
            }
            val notif = try {
                g.setCharacteristicNotification(rx, true)
            } catch (e: Exception) {
                log("setNotification threw: $e")
                false
            }
            log("setNotification=$notif")
            // CCCD 0x2902 = notify
            try {
                val cccd = rx.getDescriptor(UUID.fromString("00002902-0000-1000-8000-00805f9b34fb"))
                log("cccd=${cccd != null}")
                if (cccd != null) {
                    if (Build.VERSION.SDK_INT >= 33) {
                        g.writeDescriptor(cccd, byteArrayOf(0x01, 0x00))
                    } else {
                        @Suppress("DEPRECATION")
                        cccd.value = byteArrayOf(0x01, 0x00)
                        @Suppress("DEPRECATION")
                        g.writeDescriptor(cccd)
                    }
                }
            } catch (e: Exception) {
                log("cccd write threw: $e")
            }
            _state.value = LinkState.CONNECTED
            scope.launch {
                // Gadgetbridge postConnectInit parity (KeepFitDeviceSupport):
                // wait 2000 ms after notify-enable, then
                // appId → datetime → hourFormat → language → deviceInfo → battery
                // → stepGoal+userInfo → weather. History is NEVER pulled on connect
                // (user fetch only) — a 28-day burst made the watch drop cmds.
                log("handshake wait 2000ms…")
                delay(2000)
                send(Packets.appId())
                delay(400)
                _state.value = LinkState.READY
                log("READY")
                // OEM killers (Honor etc.) ignore the DOZE allowlist — the
                // foreground service is what actually keeps BLE alive in the
                // background. try/catch: background-start ban on S+ just skips.
                try {
                    val svc = android.content.Intent(context, com.smartwatch.app.WatchService::class.java)
                    androidx.core.content.ContextCompat.startForegroundService(context, svc)
                } catch (t: Throwable) {
                    log("start WatchService err: $t")
                }
                startKeepalive()
                val offMs = java.util.TimeZone.getDefault()
                    .getOffset(System.currentTimeMillis())
                send(Packets.timeSync(System.currentTimeMillis() / 1000, offMs))
                // GB setHourFormat polarity: 24h → 0, 12h → 1.
                // Our helper sends 1 for 24h, so pass the inverse.
                val uses24h = java.text.SimpleDateFormat("HH", java.util.Locale.getDefault())
                    .toPattern().startsWith("HH")
                send(Packets.hourFormat(!uses24h))
                val loc = java.util.Locale.getDefault()
                var country = loc.country
                if (loc.language == "zh") country = if (loc.displayCountry == "中国") "CN" else "TW"
                val tag = loc.language + "-" + country
                send(Packets.language(tag))
                send(Packets.deviceInfo())
                send(Packets.battery())
                // GB sendUserInfo: step goal + profile (opcode 2)
                send(Packets.stepGoal(8000))
                send(Packets.userInfo(male = true, age = 30, heightCm = 170, weightKg = 65))
                send(Packets.curSport())
                log("postConnectInit done tag=$tag hour24=$uses24h")
                // No history burst here. First light pull after link settles (GB-style
                // day-by-day, short window) so Home/This Week have data without overload.
                kotlinx.coroutines.delay(5_000)
                pullHistory(days = 3)
            }
        }

        override fun onDescriptorWrite(g: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            log("descWrite ${descriptor.uuid} status=$status")
        }

        override fun onCharacteristicWrite(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic, status: Int) {
            log("charWrite ${characteristic.uuid} status=$status")
            writePending?.complete(status)
            writePending = null
        }

        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            handleRx(value)
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            @Suppress("DEPRECATION")
            handleRx(characteristic.value ?: return)
        }
    }

    private fun handleRx(value: ByteArray) {
        val p = value.copyOf()
        if (p.isNotEmpty()) {
            val op = p[0].toInt() and 0xFF
            // b1 = sub-op (0x16: F0/AA/A0/FF/96 …) — tells a real row from a
            // watch-side FAIL (0x96), which used to be invisible in the log.
            val b1 = if (p.size > 1) Integer.toHexString(p[1].toInt() and 0xFF) else "--"
            log("rx op=0x${Integer.toHexString(op)} b1=0x$b1 len=${p.size}")
            lastOpRx[op] = System.currentTimeMillis()
            // Record opcodes keep full payload: 0x13 sport-report layout is not
            // RE'd yet — hex in the log is the capture we decode it from.
            // 0x0d/0x1c: alarm push/report — the watch reports its OWN alarms
            // (set on-watch) as this pair; byte3/4 = hour/minute we need.
            // 0x09/0x22/0x23 rx = echo/reply to the JYou10-byte alarm frames.
            if (op == 0x13 || op == 0x29 || op == 0x25 || op == 0x0d || op == 0x1c ||
                op == 0x09 || op == 0x22 || op == 0x23
            ) {
                log("rx hex " + p.joinToString(" ") { String.format("%02x", it) })
            }
        }
        _packets.tryEmit(p)
        when {
            p.isEmpty() -> Unit
            p[0] == Packets.OP_DEVICE_ACTION.toByte() && p.size > 1 -> {
                val action = p[1].toInt() and 0xFF
                log("deviceAction=$action")
                _deviceActions.tryEmit(action)
            }
            p[0] == 0x49.toByte() -> {
                // Watch asks for phone volume (onGetPhoneVolume) — reply with mirror.
                log("rx volume-ask 0x49")
                _packets.tryEmit(p)
            }
            p[0] == Packets.OP_PING.toByte() -> {
                lastPing = System.currentTimeMillis()
                scope.launch {
                    // GB: empty pong (cmd only) + re-setAppId — do NOT echo the ping.
                    send(Packets.ping())
                    send(Packets.appId()) // re-handshake on every ping (proven anti-sleep)
                }
            }
            p[0] == Packets.OP_BATTERY.toByte() && p.size > 1 -> {
                _battery.value = p[1].toInt() and 0xFF
            }
            p[0] == Packets.OP_FEATURE_BITS.toByte() && p.size >= 9 -> {
                var mask = 0L
                for (i in 0 until 8) {
                    mask = mask or ((p[1 + i].toLong() and 0xFF) shl (8 * i))
                }
                _featureMask.value = mask
            }
            p[0] == Packets.OP_HR_LIVE_ON.toByte() && p.size >= 6 -> {
                // LE-u32 ts @1..4, bpm @5 — bpm=0 = watch measure finished
                val bpm = p[5].toInt() and 0xFF
                if (bpm in 30..220) {
                    _hrBpm.value = bpm
                    _hrMeasuring.value = true
                    lastHrSampleAt = System.currentTimeMillis()
                    val ts = leU32(p, 1).toLong() and 0xFFFFFFFFL
                    _hrHistory.value = (_hrHistory.value + (ts to bpm)).takeLast(500)
                } else if (bpm == 0) {
                    // bpm=0 also arrives on hrLive(true) command ACKs. Clear only
                    // outside the start grace: during warmup an ack-clear leaves the
                    // Start button idle while the watch measures (user re-taps →
                    // warmup restarts → sample never lands). After grace the 5 s
                    // watchdog covers the real "watch finished silently" case.
                    if (!inHrStartGrace()) {
                        _hrMeasuring.value = false
                        _hrBpm.value = null
                    }
                }
            }
            p[0] == Packets.OP_HR_LIVE_OFF.toByte() -> {
                // 0x15 close ack — clear only outside the start grace (the start
                // sequence's own close-ack arrives ~55 ms after the tap).
                if (!inHrStartGrace()) _hrMeasuring.value = false
            }
            // Watch→phone live workout stream (RE Task32: type@1, ts u32le@2-5,
            // steps u32le@6-9, kcal u32le@10-13, ~1 s while a sport is open).
            p[0] == 0x29.toByte() && p.size >= 14 -> {
                val stL = leU32(p, 6)
                val kcL = leU32(p, 10)
                if (stL in 0..500_000 && kcL in 0..100_000) {
                    _sportLive.value = SportLive(
                        type = p[1].toInt() and 0xFF,
                        ts = leU32(p, 2).toLong() and 0xFFFFFFFFL,
                        steps = stL,
                        kcal = kcL,
                        lastAt = System.currentTimeMillis(),
                        ended = false,
                    )
                }
            }
            // getCurSportData response: ts u32le @1, steps u32le @5, distance cm u32le @9, kcal u16 @13 (layout from onGetCurSportData)
            p[0] == Packets.OP_CUR_SPORT.toByte() && p.size >= 9 -> {
                val steps = leU32(p, 5)
                if (steps in 0..500_000) _stepsToday.value = steps
                if (p.size >= 13) {
                    val distCm = leU32(p, 9)
                    if (distCm in 0..100_000_000) _distanceM.value = distCm / 100f
                }
                if (p.size >= 15) {
                    val kcal = (p[13].toInt() and 0xFF) or ((p[14].toInt() and 0xFF) shl 8)
                    if (kcal in 0..20_000) _kcalToday.value = kcal
                }
                val wk = _stepsWeek.value.toMutableList()
                if (wk.isEmpty()) _stepsWeek.value = listOf(steps, 0, 0, 0, 0, 0, 0)
                else { wk[0] = steps; _stepsWeek.value = wk }
            }
            // Activity day 0x10: localSec u32le @1..4, 15×1-min step counts @5..19
            p[0] == Packets.OP_ACTIVITY.toByte() && p.size >= 20 -> {
                parseActivityDay(p)
            }
            // Sleep day 0x11: same layout; bytes = stage codes (≥80 deep, ≥1 light, else awake)
            p[0] == 0x11.toByte() && p.size >= 20 -> {
                parseSleepDay(p)
            }
            // SpO2 offline day 0x40: localSec u32le @1..4, 15×1-min SpO2% @5..19
            p[0] == Packets.OP_SPO2_DAY.toByte() && p.size >= 20 -> {
                parseSpo2Day(p)
            }
            // Multi-sport day 0x25: localSec u32le @1..4, 6 packed (type,value) samples @5..16 + type-hi @17..19
            p[0] == Packets.OP_SPORT_DAY.toByte() && p.size >= 20 -> {
                parseSportDay(p)
            }
            // HR history 0x16 — vendor framing (BluetoothLeService RX "16"):
            //   F0 = day header (last block @6..7 LE) · AA = block header (block#@2, rows@7..8 LE)
            //   A0 = row: localSec u32le @2..5, idx @6..7, 12×10s BPM @8..19
            //        → two 1-min points: avg(@8..13) @ts, avg(@14..19) @ts+60
            //   FF = end · 96 = fail
            p[0] == Packets.OP_HR_HISTORY.toByte() && p.size >= 2 -> {
                val sub = p[1].toInt() and 0xFF
                when (sub) {
                    0xA0 -> if (p.size >= 20) {
                        val offMs = java.util.TimeZone.getDefault().rawOffset.toLong()
                        val localSec = leU32(p, 2).toLong()
                        val utc = localSec - offMs / 1000L
                        fun avg(from: Int): Int {
                            var sum = 0
                            for (i in from until from + 6) sum += p[i].toInt() and 0xFF
                            return (sum + 3) / 6
                        }
                        val hr1 = avg(8)
                        val hr2 = avg(14)
                        val samples = ArrayList<Pair<Long, Int>>(2)
                        if (hr1 in 30..220) samples += utc to hr1
                        if (hr2 in 30..220) samples += (utc + 60) to hr2
                        if (samples.isNotEmpty()) {
                            _hrHistory.value = (_hrHistory.value + samples)
                                .distinctBy { it.first }
                                .sortedBy { it.first }
                                .takeLast(2000)
                        }
                    }
                    0xFF, 0x96 -> { /* end / fail — no-op */ }
                }
            }
            // setSpoMode ack 0x23: byte1 = 2 measuring / 0 off
            p[0] == 0x23.toByte() && p.size >= 2 -> {
                _spo2Measuring.value = (p[1].toInt() and 0xFF) == 2
            }
            // Combined sensor result 0x24 (vendor onReceiveSensorData p1..p8):
            // HR, systolic, diastolic, SpO2, stress/fatigue, ... — SpO2 = byte4
            p[0] == 0x24.toByte() && p.size >= 5 -> {
                val hr = p[1].toInt() and 0xFF
                val spo2 = p[4].toInt() and 0xFF
                if (spo2 in 70..100) {
                    _spo2Avg.value = spo2
                    val now = System.currentTimeMillis() / 1000L
                    _spo2History.value = (_spo2History.value + (now to spo2))
                        .distinctBy { it.first }
                        .sortedBy { it.first }
                        .takeLast(2000)
                }
                if (hr in 30..220) _hrBpm.value = hr
            }
            // Legacy 0x3E state / 0x3F live reading (older path)
            p[0] == Packets.OP_SPO2.toByte() && p.size >= 2 -> {
                _spo2Measuring.value = (p[1].toInt() and 0xFF) == 1
                if (p.size >= 6) {
                    val v = p[5].toInt() and 0xFF
                    if (v in 70..100) _spo2Avg.value = v
                }
            }
            p[0] == 0x3F.toByte() && p.size >= 2 -> {
                val v = p[1].toInt() and 0xFF
                if (v in 70..100) {
                    _spo2Avg.value = v
                    val now = System.currentTimeMillis() / 1000L
                    _spo2History.value = (_spo2History.value + (now to v))
                        .distinctBy { it.first }
                        .sortedBy { it.first }
                        .takeLast(2000)
                }
            }
        }
    }

    private fun leU32(p: ByteArray, off: Int): Int {
        if (off + 3 >= p.size) return 0
        return (p[off].toInt() and 0xFF) or
            ((p[off + 1].toInt() and 0xFF) shl 8) or
            ((p[off + 2].toInt() and 0xFF) shl 16) or
            ((p[off + 3].toInt() and 0xFF) shl 24)
    }

    /** Local wall-clock sec → stepsWeek day index (0=today … 6=6 days ago), or -1. */
    private fun dayIndexFromLocal(localSec: Long): Int {
        val off = java.util.TimeZone.getDefault().rawOffset.toLong()
        val utcMs = (localSec * 1000L) - off
        val cal = java.util.Calendar.getInstance()
        cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
        cal.set(java.util.Calendar.MINUTE, 0)
        cal.set(java.util.Calendar.SECOND, 0)
        cal.set(java.util.Calendar.MILLISECOND, 0)
        val todayStartMs = cal.timeInMillis
        val days = ((todayStartMs - utcMs) / 86_400_000L).toInt()
        return if (days in 0..6) days else -1
    }

    private fun ensureWeek(): MutableList<Int> {
        val cur = _stepsWeek.value
        return if (cur.size == 7) cur.toMutableList() else MutableList(7) { 0 }
    }

    /** 0x10 activity: sum 15 minute-step bytes into stepsWeek by calendar day. */
    private fun parseActivityDay(p: ByteArray) {
        try {
            val localSec = leU32(p, 1).toLong() and 0xFFFFFFFFL
            val wk = ensureWeek()
            var dirty = false
            for (i in 0 until 15) {
                val steps = p[5 + i].toInt() and 0xFF
                if (steps == 0) continue
                val day = dayIndexFromLocal(localSec + i * 60L)
                if (day in 0..6) {
                    wk[day] = (wk[day] + steps).coerceAtMost(500_000)
                    dirty = true
                }
            }
            if (dirty) _stepsWeek.value = wk
        } catch (_: Throwable) {
        }
    }

    /** 0x11 sleep: stage codes per minute; only count last 36 h (last night). */
    private fun parseSleepDay(p: ByteArray) {
        try {
            val localSec = leU32(p, 1).toLong() and 0xFFFFFFFFL
            val offMs = java.util.TimeZone.getDefault().rawOffset.toLong()
            val utc = localSec - offMs / 1000L
            val now = System.currentTimeMillis() / 1000L
            if (utc < now - 36 * 3600L || utc > now + 3600L) return
            var deep = _sleepDeep.value
            var light = _sleepLight.value
            var awake = _sleepAwake.value
            for (i in 0 until 15) {
                val stage = p[5 + i].toInt() and 0xFF
                when {
                    stage >= 80 -> deep++
                    stage >= 1 -> light++
                    else -> awake++
                }
            }
            _sleepDeep.value = deep
            _sleepLight.value = light
            _sleepAwake.value = awake
        } catch (_: Throwable) {
        }
    }

    /** 0x40 SpO2 offline: 15 one-minute SpO2% samples; avg over recent values. */
    private fun parseSpo2Day(p: ByteArray) {
        try {
            val localSec = leU32(p, 1).toLong() and 0xFFFFFFFFL
            val offMs = java.util.TimeZone.getDefault().rawOffset.toLong()
            val samples = ArrayList<Pair<Long, Int>>(15)
            for (i in 0 until 15) {
                val v = p[5 + i].toInt() and 0xFF
                if (v in 70..100) {
                    samples += (localSec - offMs / 1000L + i * 60L) to v
                }
            }
            if (samples.isEmpty()) return
            val merged = (_spo2History.value + samples)
                .distinctBy { it.first }
                .sortedBy { it.first }
                .takeLast(2000)
            _spo2History.value = merged
            val recent = merged.takeLast(96).map { it.second } // last ~96 min
            if (recent.isNotEmpty()) _spo2Avg.value = recent.average().toInt()
        } catch (_: Throwable) {
        }
    }

    // ── Sport record deletion (Sport page 🗑) ─────────────────────────────
    // Records are re-arrived on every pullHistory, so a delete must persist
    // and filter at append-time — otherwise the row returns on the next sync.
    // Keyed by the row's minute timestamp (unique; rows are per-minute).
    private val sportPrefs = context.getSharedPreferences("keepfit_sport", Context.MODE_PRIVATE)
    @Volatile private var deletedSportTs: Set<Long> =
        sportPrefs.getStringSet("deleted_ts", emptySet())!!.mapNotNull { it.toLongOrNull() }.toSet()

    fun deleteSportSession(startTs: Long, endTs: Long, type: Int) {
        val doomed = _sportHistory.value.filter {
            it.first in startTs..endTs && it.second == type
        }.map { it.first }
        if (doomed.isEmpty()) return
        deletedSportTs = deletedSportTs + doomed.toSet()
        sportPrefs.edit()
            .putStringSet("deleted_ts", deletedSportTs.map { it.toString() }.toSet())
            .apply()
        _sportHistory.value = _sportHistory.value.filter { it.first !in deletedSportTs }
        log("sport: deleted session $startTs..$endTs type=$type (${doomed.size} rows)")
    }

    // ── Saved GPS tracks (map workout screen → record detail route) ──────
    fun saveTrack(t0: Long, t1: Long, pts: List<Double>) {
        if (pts.size < 4) return
        try {
            val capped = if (pts.size > 3000) pts.takeLast(3000) else pts
            val arr = org.json.JSONArray(sportPrefs.getString("gps_tracks", "[]"))
            arr.put(
                org.json.JSONObject()
                    .put("t0", t0)
                    .put("t1", t1)
                    .put("pts", org.json.JSONArray(capped)),
            )
            while (arr.length() > 8) arr.remove(0)
            sportPrefs.edit().putString("gps_tracks", arr.toString()).apply()
            log("gps: saved track $t0..$t1 (${capped.size / 2} pts)")
        } catch (t: Throwable) {
            log("gps save err: $t")
        }
    }

    /** Tracks whose time range overlaps the session window (+2 min slack), oldest first. */
    fun tracksFor(startSec: Long, endSec: Long): List<GpsTrack> {
        return try {
            val arr = org.json.JSONArray(sportPrefs.getString("gps_tracks", "[]"))
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.getJSONObject(i)
                val t0 = o.getLong("t0")
                val t1 = o.getLong("t1")
                if (t0 / 1000 <= endSec + 120 && t1 / 1000 >= startSec - 120) {
                    val p = o.getJSONArray("pts")
                    GpsTrack(t0, t1, (0 until p.length()).map { p.getDouble(it) })
                } else null
            }.sortedBy { it.t0 }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    /**
     * 0x25 multi-sport — **GB parseSportBlock**:
     * type = low nibble of byte[5+2i] only (0–15; 1=walk, 2=run);
     * steps = (byte[6+2i]<<4) | (byte[5+2i]>>4). Bytes 17–19 are NOT type-hi
     * (folding them produced bogus types → This Week outdoor-run confusion).
     */
    private fun parseSportDay(p: ByteArray) {
        try {
            val localSec = leU32(p, 1).toLong() and 0xFFFFFFFFL
            val offMs = java.util.TimeZone.getDefault().rawOffset.toLong()
            val rows = ArrayList<Triple<Long, Int, Int>>(6)
            for (i in 0 until 6) {
                val a = p[5 + i * 2].toInt() and 0xFF
                val b = p[6 + i * 2].toInt() and 0xFF
                val type = a and 0x0F
                val value = ((b shl 4) + (a shr 4)) and 0xFFF
                if (type != 0 || value != 0) {
                    val utc = localSec - offMs / 1000L + i * 60L
                    rows += Triple(utc, type, value)
                }
            }
            if (rows.isNotEmpty()) {
                _sportHistory.value = (_sportHistory.value + rows.filter { it.first !in deletedSportTs })
                    .distinctBy { it.first }
                    .sortedBy { it.first }
                    .takeLast(2000)
            }
        } catch (_: Throwable) {
        }
    }

    /**
     * User/GB-style history pull (NOT on connect): day-by-day activity → sport →
     * HR → SpO2 for [days] days (GB default chain is 0..2).
     */
    fun pullHistory(days: Int = 3) {
        scope.launch {
            if (_state.value != LinkState.READY) return@launch
            log("pullHistory days=$days")
            _sleepDeep.value = 0
            _sleepLight.value = 0
            _sleepAwake.value = 0
            val n = days.coerceIn(1, 7)
            for (d in 0 until n) {
                // Response-paced GB chain: wait for each reply to drain before the
                // next request. The old blind350 ms burst overran the watch while
                // it was still writing flash → only day0 landed ("u can only pull
                // data of that day" — yesterday's HR never arrived).
                var t = lastOpRx[0x10] ?: 0L
                send(Packets.requestDay("activity", d))
                awaitOpQuiet(0x10, t)
                t = lastOpRx[0x25] ?: 0L
                send(Packets.requestDay("sport", d))
                awaitOpQuiet(0x25, t)
                t = lastOpRx[0x16] ?: 0L
                send(Packets.requestDay("hr", d))
                awaitOpQuiet(0x16, t, quietMs = 500, maxMs = 4000)
                t = lastOpRx[0x40] ?: 0L
                send(Packets.requestDay("spo2", d))
                awaitOpQuiet(0x40, t)
                delay(200)
            }
            log("pullHistory done")
        }
    }

    /**
     * Suspend until opcode [op] has a frame newer than [beforeSend] that has
     * then been quiet for [quietMs] (multi-frame replies like0x16 drain first),
     * giving up after [maxMs] so a silent watch can't stall the chain.
     */
    private suspend fun awaitOpQuiet(op: Int, beforeSend: Long, quietMs: Long = 350, maxMs: Long = 2500) {
        val t0 = System.currentTimeMillis()
        while (System.currentTimeMillis() - t0 < maxMs) {
            val last = lastOpRx[op] ?: 0L
            if (last > beforeSend && System.currentTimeMillis() - last >= quietMs) return
            delay(50)
        }
    }

    /**
     * Fetch sport days (kind=sport) up to [targetDays) response-paced for the
     * Sport page's Week/Month/Year browsing. Stops early after [stopAfterEmpty]
     * consecutive empty days — the watch's detail horizon (typically ~30 days);
     * grinding through a year of empties would take forever. Days0–2 come from
     * the connect-time pullHistory (sportRangeFetched starts at 2).
     */
    @Volatile var sportRangeFetched = 2
        private set
    private val _sportRangePulling = MutableStateFlow(false)
    val sportRangePulling: StateFlow<Boolean> = _sportRangePulling.asStateFlow()

    suspend fun ensureSportRange(targetDays: Int, stopAfterEmpty: Int = 14) {
        if (targetDays <= sportRangeFetched) return
        _sportRangePulling.value = true
        try {
            var empty = 0
            var d = sportRangeFetched + 1
            while (d < targetDays && empty < stopAfterEmpty) {
                val before = _sportHistory.value.size
                val t = lastOpRx[0x25] ?: 0L
                send(Packets.requestDay("sport", d))
                awaitOpQuiet(0x25, t)
                if (_sportHistory.value.size == before) empty++ else empty = 0
                sportRangeFetched = d
                d++
            }
            log("sportRange: to day ${sportRangeFetched - 1} (target $targetDays, emptyStreak=$empty)")
        } finally {
            _sportRangePulling.value = false
        }
    }

    private fun startKeepalive() {
        keepaliveJob?.cancel()
        keepaliveJob = scope.launch {
            while (true) {
                delay(8_000)
                try {
                    // Diagnostics: shows whether the >75s re-handshake fires and how
                    // fresh lastPing is (watch's pong appears to be rx0x22, not 0x3a).
                    val age = (System.currentTimeMillis() - lastPing) / 1000
                    log("keepalive cycle lastPing ${age}s ago")
                    // if watch silent >75s, force re-handshake
                    if (System.currentTimeMillis() - lastPing > 75_000) {
                        send(Packets.appId())
                    }
                    send(Packets.ping())
                } catch (e: Exception) {
                    log("keepalive send failed: $e -> force link drop")
                    // Half-dead link: force the GATT state change so the supervisor
                    // sees DISCONNECTED and reconnects (old code just broke out and
                    // left READY stuck forever).
                    try {
                        gatt?.disconnect()
                    } catch (_: Exception) {
                    }
                    break
                }
            }
        }
        // HR watchdog on its own 2 s loop (samples arrive ~1.7 s apart): clear
        // "Measuring…" within ~7 s of the watch going silent. The old check sat
        // in the keepalive loop with a 12 s threshold and never logged — the UI
        // stayed stuck for minutes (user report, log …6621799 → …7337859).
        hrWatchdogJob?.cancel()
        hrWatchdogJob = scope.launch {
            while (true) {
                delay(2_000)
                try {
                    if (_hrMeasuring.value) {
                        val anchor = if (lastHrSampleAt > hrSessionStartAt) lastHrSampleAt else hrSessionStartAt
                        val silent = System.currentTimeMillis() - anchor
                        if (anchor > 0 && silent > 5_000 && !inHrStartGrace()) {
                            log("hr watchdog: no sample ${silent / 1000}s -> clear measuring")
                            _hrMeasuring.value = false
                        }
                    }
                    // Watch-workout tracking: while0x29 flows, refresh day totals
                    // (0x03) every ~10 s so Home stays live mid-workout; when the
                    // stream stops >8 s the workout ended on the watch → re-pull
                    // history after5 s so the finished record lands in the app.
                    val sl = _sportLive.value
                    if (sl != null && !sl.ended) {
                        val silent = System.currentTimeMillis() - sl.lastAt
                        if (silent > 8_000) {
                            _sportLive.value = sl.copy(ended = true)
                            log("sportLive: workout stream ended (${silent / 1000}s silent) -> pullHistory in5s")
                            scope.launch {
                                delay(5_000)
                                pullHistory(days = 3)
                            }
                        } else if (System.currentTimeMillis() - lastSportRefreshAt > 10_000) {
                            lastSportRefreshAt = System.currentTimeMillis()
                            sendAsync(Packets.curSport())
                        }
                    }
                } catch (t: Throwable) {
                    log("hr watchdog err: $t")
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun send(data: ByteArray) {
        val g = gatt ?: return
        val ch = txChar ?: return
        val txOp = data[0].toInt() and 0xFF
        log("tx op=0x${Integer.toHexString(txOp)} len=${data.size}")
        // Full hex for alarm packets — proves what actually hit the air.
        // 0x09/0x22/0x23 = the Gadgetbridge/JYou10-byte alarm frames that
        // this watch is proven to store (0x0d/0x1c kept for comparison).
        if (txOp == 0x0d || txOp == 0x1c || txOp == 0x09 || txOp == 0x22 || txOp == 0x23) {
            log("tx hex " + data.joinToString(" ") { String.format("%02x", it) })
        }
        writeMutex.withLock {
            // One outstanding GATT write at a time — wait for onCharacteristicWrite
            // or multi-packet pushes (alarm 0x0D+0x1C) silently drop the rest.
            val done = kotlinx.coroutines.CompletableDeferred<Int>()
            writePending = done
            try {
                if (Build.VERSION.SDK_INT >= 33) {
                    g.writeCharacteristic(ch, data, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT)
                } else {
                    @Suppress("DEPRECATION")
                    ch.value = data
                    ch.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                    g.writeCharacteristic(ch)
                }
            } catch (_: Exception) {
                // fall back to write-without-response
                try {
                    if (Build.VERSION.SDK_INT >= 33) {
                        g.writeCharacteristic(ch, data, BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE)
                    } else {
                        @Suppress("DEPRECATION")
                        ch.value = data
                        ch.writeType = BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                        g.writeCharacteristic(ch)
                    }
                    writePending = null
                    kotlinx.coroutines.delay(20)
                    return
                } catch (_: Exception) {
                    writePending = null
                    return
                }
            }
            // Wait up to 800ms for onCharacteristicWrite before next packet
            withTimeoutOrNull(800) { done.await() }
            if (writePending === done) writePending = null
        }
    }

    fun sendAsync(data: ByteArray) {
        scope.launch { send(data) }
    }

    /** Re-query Home chips (battery / features / today) without tearing down the link. */
    fun refreshStatus() {
        scope.launch {
            try {
                send(Packets.battery())
                send(Packets.featureBits())
                send(Packets.curSport())
                // Soft history refresh when user pulls Home (GB: fetch on demand only).
                pullHistory(days = 3)
            } catch (_: Exception) {
            }
        }
    }

    /**
     * GB setWeatherData (0x22) — sent on init if weather known and whenever the
     * watch asks (device-action 5). Placeholder temps until a real weather source
     * is wired; layout matches GB byte-for-byte (temps are °C, not Kelvin here —
     * GB stores raw °C in the min/max/cur slots for KeepFit).
     */
    fun pushWeather() {
        scope.launch {
            try {
                val now = System.currentTimeMillis() / 1000L
                // GB layout: ts | zeros | min, max, aq, pm25, uv, aqi, cur (°C)
                send(
                    Packets.weather(
                        ts = now,
                        low = 24, high = 32,
                        aq = 0, pm25 = 0, uv = 0, aqi = 0,
                        cur = 28,
                    )
                )
                log("pushWeather ok")
            } catch (e: Exception) {
                log("pushWeather failed: $e")
            }
        }
    }

    /**
     * Cold-start resume (no UI): the user already paired — arm the supervisor
     * so it reconnects on its own. Called from SmartwatchApp.onCreate, which
     * also runs when START_STICKY revives the process via WatchService.
     */
    fun autoConnect(address: String) {
        if (_state.value != LinkState.DISCONNECTED) return
        wantConnected = true
        lastAddr = address
        startSupervisor()
    }

    @SuppressLint("MissingPermission")
    fun connect(address: String) {
        if (_state.value != LinkState.DISCONNECTED) return
        wantConnected = true
        lastAddr = address
        startSupervisor()
        _state.value = LinkState.CONNECTING
        connectStartedAt = System.currentTimeMillis()
        // Drop any stale GATT from a previous attempt before opening a new one
        try {
            gatt?.close()
        } catch (_: Exception) {
        }
        gatt = null
        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val adapter = bm.adapter ?: run {
            _state.value = LinkState.DISCONNECTED
            return
        }
        val device: BluetoothDevice = adapter.getRemoteDevice(address)
        log("connectGatt $address")
        try {
            gatt = device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        } catch (t: Throwable) {
            log("connectGatt threw: $t")
            gatt = null
            _state.value = LinkState.DISCONNECTED
            return
        }
        if (gatt == null) {
            log("connectGatt returned null")
            _state.value = LinkState.DISCONNECTED
        }
    }

    /**
     * Auto-reconnect: the watch terminates LE on its own (status=19 ~18 s after
     * connect) and nothing used to bring it back — every drop needed a manual tap.
     * Runs for the process lifetime once connect() has been called; retries every
     * 4 s while the user still wants the link (explicit disconnect/unpair stops it)
     * and resets CONNECTING attempts that never got a GATT callback (12 s).
     */
    private fun startSupervisor() {
        if (supervisorRunning) return
        supervisorRunning = true
        log("supervisor start")
        scope.launch {
            while (true) {
                delay(4_000)
                try {
                    if (!wantConnected) continue
                    // Bluetooth off → idle instead of failing every 4 s;
                    // resumes automatically when the adapter comes back.
                    val btOn = (context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager)
                        .adapter?.isEnabled == true
                    if (!btOn) continue
                    when (_state.value) {
                        LinkState.DISCONNECTED -> {
                            val a = lastAddr ?: continue
                            log("supervisor reconnect $a")
                            connect(a)
                        }
                        LinkState.CONNECTING -> {
                            if (System.currentTimeMillis() - connectStartedAt > 12_000) {
                                log("supervisor connect-timeout -> reset")
                                try {
                                    gatt?.close()
                                } catch (_: Exception) {
                                }
                                gatt = null
                                txChar = null
                                _state.value = LinkState.DISCONNECTED
                            }
                        }
                        else -> {}
                    }
                } catch (t: Throwable) {
                    log("supervisor err: $t")
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        wantConnected = false // explicit drop (unpair / manual disconnect) — no auto-revive
        keepaliveJob?.cancel()
        try {
            gatt?.disconnect()
            gatt?.close()
        } catch (_: Exception) {
        }
        gatt = null
        txChar = null
        _state.value = LinkState.DISCONNECTED
    }
}
