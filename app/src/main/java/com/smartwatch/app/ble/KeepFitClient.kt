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
                if (bpm in 30..220) _hrBpm.value = bpm
            }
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
