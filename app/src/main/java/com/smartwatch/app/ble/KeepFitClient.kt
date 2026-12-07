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
 * Direct KeepFit GATT link: handshake with 0x48, pong 0x3a pings,
 * expose RX packets as a flow. No vendor SDK.
 */
class KeepFitClient(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeMutex = Mutex()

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
    private val _hrMeasuring = MutableStateFlow(false)
    val hrMeasuring: StateFlow<Boolean> = _hrMeasuring.asStateFlow()

    /** Watch → phone device-actions (opcode 0x06, byte1 = action int). */
    private val _deviceActions = MutableSharedFlow<Int>(extraBufferCapacity = 16)
    val deviceActions: SharedFlow<Int> = _deviceActions.asSharedFlow()

    /** One smartwatch found during Add Device scan. */
    data class FoundWatch(val address: String, val name: String, val rssi: Int)

    private val _foundWatches = MutableStateFlow<List<FoundWatch>>(emptyList())
    val foundWatches: StateFlow<List<FoundWatch>> = _foundWatches.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private var lastPing = 0L
    private var keepaliveJob: kotlinx.coroutines.Job? = null
    private var scanStopJob: kotlinx.coroutines.Job? = null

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
                log("handshake appId…")
                send(Packets.appId())
                delay(400)
                _state.value = LinkState.READY
                log("READY")
                startKeepalive()
                send(Packets.battery())
                send(Packets.featureBits())
                // Pull watch-side records (JYouPro getDataByDay / getCurSportData)
                send(Packets.curSport())
                send(Packets.requestDay("steps", 0))
                send(Packets.requestDay("hr", 0))
                send(Packets.requestDay("activity", 0))
                send(Packets.requestDay("activity", 1))
            }
        }

        override fun onDescriptorWrite(g: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            log("descWrite ${descriptor.uuid} status=$status")
        }

        override fun onCharacteristicWrite(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic, status: Int) {
            log("charWrite ${characteristic.uuid} status=$status")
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
        log("rx op=0x${if (p.isNotEmpty()) Integer.toHexString(p[0].toInt() and 0xFF) else "??"} len=${p.size}")
        _packets.tryEmit(p)
        when {
            p.isEmpty() -> Unit
            p[0] == Packets.OP_DEVICE_ACTION.toByte() && p.size > 1 -> {
                val action = p[1].toInt() and 0xFF
                _deviceActions.tryEmit(action)
            }
            p[0] == Packets.OP_PING.toByte() -> {
                lastPing = System.currentTimeMillis()
                scope.launch {
                    send(p) // pong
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
                // LE-u32 ts @1..4, bpm @5
                val bpm = p[5].toInt() and 0xFF
                if (bpm in 30..220) {
                    _hrBpm.value = bpm
                    _hrMeasuring.value = true
                    val ts = leU32(p, 1).toLong() and 0xFFFFFFFFL
                    _hrHistory.value = (_hrHistory.value + (ts to bpm)).takeLast(500)
                }
            }
            p[0] == Packets.OP_HR_LIVE_OFF.toByte() -> {
                _hrMeasuring.value = false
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
            // getDataByDay steps (0x39): dayOffset @1, steps u32le @2 (best-effort; firmware variants)
            p[0] == Packets.OP_STEPS_DAY.toByte() && p.size >= 6 -> {
                val day = p[1].toInt() and 0xFF
                val steps = leU32(p, 2)
                if (day <= 6 && steps in 0..500_000) {
                    val wk = if (_stepsWeek.value.size == 7) _stepsWeek.value.toMutableList() else MutableList(7) { 0 }
                    wk[day] = steps
                    _stepsWeek.value = wk
                }
            }
            // HR history 0x16: dayOffset @1 then samples (bpm stream; capture bpm wherever 30..220)
            p[0] == Packets.OP_HR_HISTORY.toByte() && p.size > 6 -> {
                val day = p[1].toInt() and 0xFF
                val samples = ArrayList<Pair<Long, Int>>()
                var i = 2
                val base = System.currentTimeMillis() / 1000 - day * 86400L
                while (i + 1 < p.size) {
                    val bpm = p[i].toInt() and 0xFF
                    if (bpm in 30..220) samples += (base - (i * 60L)) to bpm
                    i++
                }
                if (samples.isNotEmpty()) {
                    _hrHistory.value = (_hrHistory.value + samples).sortedBy { it.first }.takeLast(1000)
                }
            }
            // Activity/sleep day 0x10: parse minute rows if present (type=2 sleep via step field)
            p[0] == Packets.OP_ACTIVITY.toByte() && p.size > 10 -> {
                parseActivityDay(p)
            }
            // SpO2 history 0x23/0x24 or live 0x3E push
            (p[0] == 0x23.toByte() || p[0] == 0x24.toByte()) && p.size >= 6 -> {
                val v = p[5].toInt() and 0xFF
                if (v in 70..100) _spo2Avg.value = v
            }
            p[0] == Packets.OP_SPO2.toByte() && p.size >= 2 -> {
                // echo/state: byte1 = enable
                _spo2Measuring.value = (p[1].toInt() and 0xFF) == 1
                if (p.size >= 6) {
                    val v = p[5].toInt() and 0xFF
                    if (v in 70..100) _spo2Avg.value = v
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

    /**
     * Best-effort sleep/activity day parse.
     * JYouPro SportHistoryItem rows: ts, type, step(stage), …
     * If layout is ts u32le @1 + type @5 + stage @6, count stages for type==2.
     */
    private fun parseActivityDay(p: ByteArray) {
        try {
            if (p.size < 8) return
            val type = p[5].toInt() and 0xFF
            if (type == 2 || type == 0x02) {
                val stage = p[6].toInt() and 0xFF // 0 wake, 1 light, ≥80 deep (RE §2)
                when {
                    stage >= 80 -> _sleepDeep.value = _sleepDeep.value + 1
                    stage >= 1 -> _sleepLight.value = _sleepLight.value + 1
                    else -> _sleepAwake.value = _sleepAwake.value + 1
                }
            }
        } catch (_: Throwable) {
        }
    }

    private fun startKeepalive() {
        keepaliveJob?.cancel()
        keepaliveJob = scope.launch {
            while (true) {
                delay(30_000)
                try {
                    // if watch silent >75s, force re-handshake
                    if (System.currentTimeMillis() - lastPing > 75_000) {
                        send(Packets.appId())
                    }
                    send(Packets.ping())
                } catch (_: Exception) {
                    break
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun send(data: ByteArray) {
        val g = gatt ?: return
        val ch = txChar ?: return
        writeMutex.withLock {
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
                // retry without response
                try {
                    if (Build.VERSION.SDK_INT >= 33) {
                        g.writeCharacteristic(ch, data, BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE)
                    } else {
                        @Suppress("DEPRECATION")
                        ch.value = data
                        ch.writeType = BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                        g.writeCharacteristic(ch)
                    }
                } catch (_: Exception) {
                }
            }
        }
    }

    fun sendAsync(data: ByteArray) {
        scope.launch { send(data) }
    }

    @SuppressLint("MissingPermission")
    fun connect(address: String) {
        if (_state.value != LinkState.DISCONNECTED) return
        _state.value = LinkState.CONNECTING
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
        gatt = device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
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
