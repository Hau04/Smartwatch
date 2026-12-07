package com.smartwatch.app.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothStatusCodes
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

    private var lastPing = 0L
    private var keepaliveJob: kotlinx.coroutines.Job? = null

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothGatt.STATE_DISCONNECTED) {
                _state.value = LinkState.DISCONNECTED
                keepaliveJob?.cancel()
                txChar = null
                gatt = null
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) return
            val service = g.getService(UUID.fromString(Packets.SERVICE))
            txChar = service?.getCharacteristic(UUID.fromString(Packets.TX))
            val rx = service?.getCharacteristic(UUID.fromString(Packets.RX))
            if (txChar == null || rx == null) {
                _state.value = LinkState.DISCONNECTED
                return
            }
            g.setCharacteristicNotification(rx, true)
            _state.value = LinkState.CONNECTED
            scope.launch {
                // handshake first, then start keepalive
                send(Packets.appId())
                delay(400)
                _state.value = LinkState.READY
                startKeepalive()
                // seed queries
                send(Packets.battery())
                send(Packets.featureBits())
            }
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
        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val adapter = bm.adapter ?: run {
            _state.value = LinkState.DISCONNECTED
            return
        }
        val device: BluetoothDevice = adapter.getRemoteDevice(address)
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
