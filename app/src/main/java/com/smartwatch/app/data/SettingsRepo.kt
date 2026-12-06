package com.smartwatch.app.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** User preferences — HR is on/off only (no interval picker; firmware ignores it). */
class SettingsRepo(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("smartwatch", Context.MODE_PRIVATE)

    private val _hrEnabled = MutableStateFlow(prefs.getBoolean("hr_enabled", true))
    val hrEnabled: StateFlow<Boolean> = _hrEnabled

    private val _goal = MutableStateFlow(prefs.getInt("goal", 8000))
    val goal: StateFlow<Int> = _goal

    private val _autoConnect = MutableStateFlow(prefs.getBoolean("auto_connect", true))
    val autoConnect: StateFlow<Boolean> = _autoConnect

    private val _watchAddr = MutableStateFlow(prefs.getString("watch_addr", null))
    val watchAddr: StateFlow<String?> = _watchAddr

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
}
