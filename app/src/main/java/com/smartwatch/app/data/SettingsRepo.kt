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

    /** Raise-screen light time in seconds (0 = unset). Pushed on READY and on change. */
    var screenLightTime: Int = prefs.getInt("screen_light_time", 0)
        private set

    fun setScreenLightTime(secs: Int) {
        prefs.edit().putInt("screen_light_time", secs).apply()
        screenLightTime = secs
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
}
