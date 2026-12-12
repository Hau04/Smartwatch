package com.smartwatch.app.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * User preferences — HR, goal, pairing, theme.
 * Wire note (JYouPro RE): 0x19 duration byte is always 1 (SDK ignores its duration arg);
 * continuous cadence is the **interval** byte (we send 1 min, window 00:00–23:59).
 *
 * theme_mode: "system" | "dark" | "light" (Me → Settings → Theme)
 */
class SettingsRepo(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("smartwatch", Context.MODE_PRIVATE)

    private val _hrEnabled = MutableStateFlow(prefs.getBoolean("hr_enabled", true))
    val hrEnabled: StateFlow<Boolean> = _hrEnabled

    private val _goal = MutableStateFlow(prefs.getInt("goal", 8000))
    val goal: StateFlow<Int> = _goal

    private val _watchAddr = MutableStateFlow(prefs.getString("watch_addr", null))
    val watchAddr: StateFlow<String?> = _watchAddr

    /** Real device name from BLE scan (null until paired). */
    private val _watchName = MutableStateFlow(prefs.getString("watch_name", null))
    val watchName: StateFlow<String?> = _watchName

    private val _themeMode = MutableStateFlow(prefs.getString("theme_mode", "system") ?: "system")
    val themeMode: StateFlow<String> = _themeMode

    /** Raise-screen light time in seconds (0 = unset). Legacy pref — UI removed (watch handles it standalone). */
    var screenLightTime: Int = prefs.getInt("screen_light_time", 0)
        private set

    fun setScreenLightTime(secs: Int) {
        prefs.edit().putInt("screen_light_time", secs).apply()
        screenLightTime = secs
    }

    /**
     * Shake → camera shutter (watch shake/volume-shutter actions). Persisted so
     * app updates keep the preference; defaults ON (matches pre-persist behaviour).
     */
    private val _shakePhoto = MutableStateFlow(prefs.getBoolean("shake_photo", true))
    val shakePhoto: StateFlow<Boolean> = _shakePhoto

    fun setShakePhoto(v: Boolean) {
        prefs.edit().putBoolean("shake_photo", v).apply()
        _shakePhoto.value = v
    }

    /** First-run permission gate: false until user finishes the pre-entry permission screen. */
    private val _permsDone = MutableStateFlow(prefs.getBoolean("perms_done", false))
    val permsDone: StateFlow<Boolean> = _permsDone

    fun setPermsDone(v: Boolean) {
        prefs.edit().putBoolean("perms_done", v).apply()
        _permsDone.value = v
    }

    fun setHrEnabled(v: Boolean) {
        prefs.edit().putBoolean("hr_enabled", v).apply()
        _hrEnabled.value = v
    }

    fun setGoal(v: Int) {
        prefs.edit().putInt("goal", v).apply()
        _goal.value = v
    }

    fun setWatchAddr(addr: String) {
        prefs.edit().putString("watch_addr", addr).apply()
        _watchAddr.value = addr
    }

    fun setWatchName(name: String?) {
        prefs.edit().putString("watch_name", name).apply()
        _watchName.value = name
    }

    fun setThemeMode(mode: String) {
        prefs.edit().putString("theme_mode", mode).apply()
        _themeMode.value = mode
    }

    // Reminders & Alerts (Device → Alarms / Sedentary / Drink & medicine)
    fun getAlarmsJson(): String =
        prefs.getString("alarms_json", null) ?: "[]"

    fun setAlarmsJson(v: String) {
        prefs.edit().putString("alarms_json", v).apply()
    }

    fun getSedentaryJson(): String =
        prefs.getString("sedentary_json", null) ?: ""

    fun setSedentaryJson(v: String) {
        prefs.edit().putString("sedentary_json", v).apply()
    }

    fun getRemindersJson(): String =
        prefs.getString("reminders_json", null) ?: ""

    fun setRemindersJson(v: String) {
        prefs.edit().putString("reminders_json", v).apply()
    }

    // Device-info2 (0x1B) shared state — ONE source of truth so the DND,
    // raise-to-wake and light-degree screens never clobber each other's fields
    // (JYouPro setDeviceInfo2 carries the whole payload in a single packet).
    fun getDev2(): Dev2Cfg {
        val raw = prefs.getString("dev2_json", null) ?: return Dev2Cfg()
        return try {
            val o = org.json.JSONObject(raw)
            Dev2Cfg(
                b1 = o.optBoolean("b1", true),
                b2 = o.optBoolean("b2", true),
                dnd = o.optBoolean("dnd", false),
                dsh = o.optInt("dsh", 23),
                dsm = o.optInt("dsm", 0),
                deh = o.optInt("deh", 7),
                dem = o.optInt("dem", 0),
                b10 = o.optBoolean("b10", true),
                b11 = o.optBoolean("b11", false),
                wearMode = o.optInt("wear", 0),
                lightLevel = o.optInt("light", 4),
            )
        } catch (_: Exception) {
            Dev2Cfg()
        }
    }

    fun setDev2(v: Dev2Cfg) {
        prefs.edit().putString(
            "dev2_json",
            org.json.JSONObject().apply {
                put("b1", v.b1)
                put("b2", v.b2)
                put("dnd", v.dnd)
                put("dsh", v.dsh)
                put("dsm", v.dsm)
                put("deh", v.deh)
                put("dem", v.dem)
                put("b10", v.b10)
                put("b11", v.b11)
                put("wear", v.wearMode)
                put("light", v.lightLevel)
            }.toString(),
        ).apply()
    }
}

/**
 * Parsed device-info2 (0x1B) payload — byte map from JYouPro setDeviceInfo2:
 * b1 = screen light, b2 = vibrate, dnd + window, b10 = call alert (raw byte),
 * b11 = short vibrate, wearMode, lightLevel 1..5 → 20/40/60/80/100 %.
 */
data class Dev2Cfg(
    val b1: Boolean = true,
    val b2: Boolean = true,
    val dnd: Boolean = false,
    val dsh: Int = 23,
    val dsm: Int = 0,
    val deh: Int = 7,
    val dem: Int = 0,
    val b10: Boolean = true,
    val b11: Boolean = false,
    val wearMode: Int = 0,
    val lightLevel: Int = 4,
)
