package com.smartwatch.app.ble

import android.app.Activity
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.Vibrator
import android.provider.MediaStore
import android.util.Log
import android.view.KeyEvent
import com.smartwatch.app.SmartwatchApp
import com.smartwatch.app.camera.CameraShutterService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Watch → phone device-actions (opcode 0x06, byte1 = action int) — JYou RE.
 *
 * 1  Find my phone  — ring the PHONE (do NOT send findWatch to the watch)
 * 2  shutter (legacy)
 * 4  watch call end
 * 8  watch call answer
 * 5  weather request → keepFit.pushWeather() (GB setWeatherData)
 * 16 Music play/pause
 * 32 Music next
 * 64 Music previous
 * 68/69 volume up/down + mirror 0x49
 * 65 open system camera
 * 66/67 volume shutter inject (photo)
 *
 * Phone → watch: find-watch = opcode 0x04; volume mirror = 0x49 (sent on READY + change).
 */
class DeviceActionDispatcher(private val app: SmartwatchApp) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var lastShutterAt = 0L
    private var findAlarmPlayer: MediaPlayer? = null
    private var findAlarmStop: Runnable? = null

    /** Classic profile status: set when a watch profile reports CONNECTED, cleared on ACL drop. */
    @Volatile private var classicAclUp = false
    private var aclReceiverRegistered = false

    fun attach(activity: Activity) {
        registerAclReceiver()
        scope.launch {
            app.keepFit.deviceActions.collectLatest { action -> handle(action) }
        }
        scope.launch {
            app.keepFit.state.collectLatest { st ->
                if (st == LinkState.READY) {
                    sendVolumeMirror()
                    pushScreenLightTime()
                    app.keepFit.pushWeather()
                }
            }
        }
        // Mirror volume while READY (music controller on watch needs 0x49).
        scope.launch {
            val am = activity.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            var last = -1
            while (true) {
                kotlinx.coroutines.delay(2_000)
                if (app.keepFit.state.value != LinkState.READY) continue
                val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
                val maxV = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                if (cur != last) {
                    last = cur
                    app.keepFit.sendAsync(Packets.volume(cur, maxV, cur, maxV))
                }
            }
        }
        // Answer watch volume-ask (rx 0x49) + keep classic HFP up (watch music/find gate on it).
        scope.launch {
            app.keepFit.packets.collect { p ->
                if (p.isNotEmpty() && p[0] == 0x49.toByte()) {
                    sendVolumeMirror()
                }
            }
        }
        scope.launch {
            app.keepFit.state.collect { st ->
                if (st == LinkState.READY) {
                    // Do NOT page classic immediately: right after READY the LE link is
                    // bursting (postConnectInit + pullHistory) and the dual-mode chip
                    // starves classic page-scan →30 s page timeout (dumpsys A2dp rec).
                    // Wait for the burst to settle, then retry while classic is down.
                    kotlinx.coroutines.delay(12_000)
                    while (app.keepFit.state.value == LinkState.READY && !classicAclUp) {
                        connectClassicHfp(app)
                        kotlinx.coroutines.delay(60_000)
                    }
                }
            }
        }
    }

    /** Classic ACL broadcasts (either side initiates) — kick profiles + track up/down. */
    private fun registerAclReceiver() {
        if (aclReceiverRegistered) return
        aclReceiverRegistered = true
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
        }
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val dev: BluetoothDevice? = if (Build.VERSION.SDK_INT >= 33) {
                    intent?.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent?.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                }
                val a = dev?.address ?: return
                if (a !in watchAddrs()) return
                val up = intent?.action == BluetoothDevice.ACTION_ACL_CONNECTED
                dlog("acl $a up=$up")
                if (up) {
                    classicAclUp = true
                    // ACL already exists — bring HFP/A2DP up without paging the radio.
                    connectClassicHfp(app)
                } else {
                    classicAclUp = false
                }
            }
        }
        if (Build.VERSION.SDK_INT >= 33) {
            app.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            app.registerReceiver(receiver, filter)
        }
    }

    private fun dlog(msg: String) {
        Log.i("DeviceAction", msg)
        try {
            val f = java.io.File(app.getExternalFilesDir(null) ?: app.filesDir, "keepfit.log")
            f.appendText("${System.currentTimeMillis()} $msg\n")
        } catch (_: Throwable) {}
    }

    /**
     * Watch music/find UI shows "BT not connected" unless classic BT is up.
     * Dual-mode: LE = …:7A (bonded DUAL), Classic HFP/A2DP radio often …:2F.
     * Try both MACs × (HEADSET + A2DP), force connection policy ALLOWED.
     */
    private fun watchAddrs(): List<String> {
        val leAddr = app.settings.watchAddr.value ?: return emptyList()
        if (leAddr.isBlank()) return emptyList()
        // Classic twin: same OUI, last byte 0x7A → 0x2F (JYou dual-mode RE).
        val classicAddr = try {
            val parts = leAddr.split(":")
            if (parts.size == 6 && parts[5].equals("7A", ignoreCase = true)) {
                parts.take(5).joinToString(":") + ":2F"
            } else leAddr
        } catch (_: Throwable) { leAddr }
        return listOf(leAddr, classicAddr).distinct()
    }

    private fun connectClassicHfp(app: SmartwatchApp) {
        try {
            val bm = app.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return
            val addrs = watchAddrs()
            if (addrs.isEmpty()) return
            dlog("classic connect addrs=$addrs")
            for (a in addrs) {
                val dev = try { bm.adapter.getRemoteDevice(a) } catch (_: Throwable) { continue }
                for (pf in intArrayOf(BluetoothProfile.HEADSET, BluetoothProfile.A2DP)) {
                    bm.adapter.getProfileProxy(app, object : BluetoothProfile.ServiceListener {
                        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                            try {
                                // Force ALLOWED (100) — watch A2DP policy sits at -1/unknown.
                                try {
                                    val setPol = proxy.javaClass.getMethod(
                                        "setConnectionPolicy", BluetoothDevice::class.java, Int::class.javaPrimitiveType!!
                                    )
                                    setPol.isAccessible = true
                                    val polOk = setPol.invoke(proxy, dev, 100)
                                    dlog("pf=$profile $a setConnectionPolicy(100)=$polOk")
                                } catch (t: Throwable) {
                                    dlog("pf=$profile $a setConnectionPolicy fail cause=${t.cause ?: t}")
                                }
                                val state = proxy.getConnectionState(dev)
                                if (state == BluetoothProfile.STATE_CONNECTED) {
                                    dlog("pf=$profile $a already connected")
                                    if (profile == BluetoothProfile.HEADSET || profile == BluetoothProfile.A2DP) {
                                        classicAclUp = true
                                    }
                                } else {
                                    val m = proxy.javaClass.getMethod("connect", BluetoothDevice::class.java)
                                    m.isAccessible = true
                                    val ok = m.invoke(proxy, dev)
                                    dlog("pf=$profile $a connect() state=$state ok=$ok")
                                    // Retry once after 2s if false — stack may still be settling.
                                    if (ok == false) {
                                        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                                            try {
                                                val ok2 = m.invoke(proxy, dev)
                                                dlog("pf=$profile $a connect-retry ok=$ok2 state=${proxy.getConnectionState(dev)}")
                                            } catch (t: Throwable) {
                                                dlog("pf=$profile $a connect-retry fail cause=${t.cause ?: t}")
                                            }
                                        }, 2_000)
                                    }
                                }
                            } catch (t: Throwable) {
                                dlog("pf=$profile $a failed: $t cause=${t.cause ?: "none"}")
                            } finally {
                                // Keep proxy open briefly so delayed retry can run, then close.
                                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                                    try { bm.adapter.closeProfileProxy(profile, proxy) } catch (_: Throwable) {}
                                }, 4_000)
                            }
                        }
                        override fun onServiceDisconnected(profile: Int) {}
                    }, pf)
                }
            }
        } catch (t: Throwable) {
            dlog("connectClassicHfp failed: $t")
        }
    }

    fun detach(activity: Activity) {
        scope.cancel()
        stopFindAlarm()
    }

    private fun sendVolumeMirror() {
        try {
            val am = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val curMusic = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            val maxMusic = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            val curCall = am.getStreamVolume(AudioManager.STREAM_VOICE_CALL)
            val maxCall = am.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL)
            app.keepFit.sendAsync(Packets.volume(curMusic, maxMusic, curCall, maxCall))
        } catch (_: Throwable) {
        }
    }

    private fun pushScreenLightTime() {
        val secs = app.settings.screenLightTime
        if (secs > 0) {
            app.keepFit.sendAsync(Packets.screenLightTime(secs))
        }
    }

    private fun handle(action: Int) {
        when (action) {
            // Find-my-phone: watch asks the PHONE to ring — do not send findWatch.
            1 -> ringFindPhoneAlarm()
            2 -> onShutter()
            4 -> app.callBridge.onWatchEnd()
            8 -> app.callBridge.onWatchAnswer()
            5 -> app.keepFit.pushWeather() // GB: watch asks → re-send setWeatherData
            65 -> openSystemCamera()
            66, 67 -> {
                val now = SystemClock.elapsedRealtime()
                if (now - lastShutterAt < 1_200) return
                lastShutterAt = now
                injectVolumeShutter()
            }
            16, 32, 64, 68, 69, 70 -> {
                handleMusicAction(action)
                sendVolumeMirror()
            }
            else -> Log.i("DeviceAction", "unhandled action=$action")
        }
    }

    /** Watch music buttons → phone media keys (JYou dispatches KEYCODE_MEDIA_*). */
    private fun handleMusicAction(action: Int) {
        try {
            val am = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            when (action) {
                68 -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, 0)
                69 -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, 0)
                else -> {
                    val keyCode = when (action) {
                        16 -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
                        32 -> KeyEvent.KEYCODE_MEDIA_NEXT
                        64 -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
                        70 -> KeyEvent.KEYCODE_MEDIA_STOP
                        else -> return
                    }
                    am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
                    am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
                }
            }
            Log.i("DeviceAction", "music action=$action")
        } catch (t: Throwable) {
            Log.w("DeviceAction", "music action failed action=$action: $t")
        }
    }

    private fun injectMediaKey(keyCode: Int) {
        try {
            val imClass = Class.forName("android.hardware.input.InputManager")
            val instance = imClass.getMethod("getInstance").invoke(null)
            val inject = imClass.getMethod(
                "injectInputEvent",
                android.view.InputEvent::class.java,
                Int::class.javaPrimitiveType,
            )
            val now = SystemClock.uptimeMillis()
            inject.invoke(instance, KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0), 0)
            inject.invoke(instance, KeyEvent(now, now + 50, KeyEvent.ACTION_UP, keyCode, 0), 0)
        } catch (_: Throwable) {
            Log.w("DeviceAction", "injectMediaKey failed keyCode=$keyCode")
        }
    }

    /** Phone rings so the user can find it (watch sent action 1). */
    private fun ringFindPhoneAlarm() {
        // Stage logs: outer catch used to swallow the cause ("ringFindPhoneAlarm failed").
        Log.i("DeviceAction", "findPhone ring start")
        try {
            val vibrator = app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (vibrator != null && vibrator.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= 26) {
                    // Repeating pattern so a single missed pulse is still obvious.
                    vibrator.vibrate(
                        android.os.VibrationEffect.createWaveform(
                            longArrayOf(0, 400, 300, 400, 300, 400),
                            intArrayOf(0, 255, 0, 255, 0, 255),
                            -1,
                        ),
                    )
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(longArrayOf(0, 400, 300, 400, 300, 400), -1)
                }
                Log.i("DeviceAction", "findPhone vibrate ok")
            } else {
                Log.w("DeviceAction", "findPhone no vibrator")
            }
        } catch (e: Throwable) {
            Log.w("DeviceAction", "findPhone vibrate failed: $e")
        }
        try {
            stopFindAlarm()
            val am = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            var prev = AudioManager.STREAM_ALARM.let { am.getStreamVolume(it) }
            try {
                am.setStreamVolume(AudioManager.STREAM_ALARM, am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0)
            } catch (e: Throwable) {
                Log.w("DeviceAction", "findPhone setVolume failed: $e")
            }
            // Primary: looping MediaPlayer on alarm stream (loud, persistent).
            var played = false
            try {
                val mp = MediaPlayer()
                mp.setAudioAttributes(
                    android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_ALARM)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                mp.isLooping = true
                val uri: Uri = android.provider.Settings.System.DEFAULT_NOTIFICATION_URI
                mp.setDataSource(app, uri)
                mp.prepare()
                mp.start()
                findAlarmPlayer = mp
                val stop = Runnable {
                    try {
                        mp.stop()
                        mp.release()
                        am.setStreamVolume(AudioManager.STREAM_ALARM, prev, 0)
                    } catch (_: Throwable) {
                    }
                    findAlarmPlayer = null
                    findAlarmStop = null
                }
                findAlarmStop = stop
                Handler(Looper.getMainLooper()).postDelayed(stop, 10_000)
                played = true
                Log.i("DeviceAction", "findPhone mediaplayer ok")
            } catch (e: Throwable) {
                Log.w("DeviceAction", "findPhone mediaplayer failed: $e")
                try {
                    findAlarmPlayer?.release()
                } catch (_: Throwable) {
                }
                findAlarmPlayer = null
            }
            // Fallback: ToneGenerator beep loop if MediaPlayer path failed.
            if (!played) {
                try {
                    val tg = android.media.ToneGenerator(AudioManager.STREAM_ALARM, 80)
                    tg.startTone(android.media.ToneGenerator.TONE_PROP_ACK, 500)
                    val stopTg = Runnable {
                        try {
                            tg.stopTone()
                            tg.release()
                        } catch (_: Throwable) {
                        }
                        findAlarmStop = null
                    }
                    findAlarmStop = stopTg
                    Handler(Looper.getMainLooper()).postDelayed(stopTg, 10_000)
                    // Keep beeping every 800ms for 10s.
                    val beep = object : Runnable {
                        override fun run() {
                            try {
                                tg.startTone(android.media.ToneGenerator.TONE_PROP_ACK, 400)
                                Handler(Looper.getMainLooper()).postDelayed(this, 800)
                            } catch (_: Throwable) {
                            }
                        }
                    }
                    Handler(Looper.getMainLooper()).postDelayed(beep, 800)
                    Log.i("DeviceAction", "findPhone toneGenerator ok")
                } catch (e: Throwable) {
                    Log.w("DeviceAction", "findPhone toneGenerator failed: $e")
                }
            }
        } catch (e: Throwable) {
            Log.w("DeviceAction", "ringFindPhoneAlarm failed: $e")
        }
    }

    private fun stopFindAlarm() {
        try {
            findAlarmStop?.let { Handler(Looper.getMainLooper()).removeCallbacks(it) }
            findAlarmPlayer?.release()
        } catch (_: Throwable) {
        }
        findAlarmPlayer = null
        findAlarmStop = null
    }

    private fun onShutter() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastShutterAt < 1_200) return
        lastShutterAt = now
        injectVolumeShutter()
    }

    private fun openSystemCamera() {
        try {
            val i = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            app.startActivity(i)
            app.keepFit.sendAsync(Packets.camera(true))
        } catch (t: Throwable) {
            Log.w("DeviceAction", "openSystemCamera failed: $t")
        }
    }

    private fun injectVolumeShutter() {
        if (CameraShutterService.injectShutter()) return
        // Fallback: InputManager volume-down inject (same as CameraShutterService).
        try {
            val clazz = Class.forName("android.hardware.input.InputManager")
            val im = clazz.getMethod("getInstance").invoke(null)
            val inject = clazz.getMethod(
                "injectInputEvent",
                android.view.InputEvent::class.java,
                Int::class.javaPrimitiveType,
            )
            val now = SystemClock.uptimeMillis()
            val down = KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_VOLUME_DOWN, 0)
            val up = KeyEvent(now, now + 40, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_VOLUME_DOWN, 0)
            inject.invoke(im, down, 0)
            inject.invoke(im, up, 0)
        } catch (_: Throwable) {
            Log.w("DeviceAction", "injectVolumeShutter failed")
        }
    }
}
