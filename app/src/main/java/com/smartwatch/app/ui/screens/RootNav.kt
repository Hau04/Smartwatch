package com.smartwatch.app.ui.screens

import android.app.Activity
import androidx.core.content.ContextCompat
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.provider.Settings as AndroidSettings
import android.content.pm.PackageManager
import android.Manifest
import android.graphics.Color as AndroidColor
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartwatch.app.SmartwatchApp
import com.smartwatch.app.ble.LinkState
import com.smartwatch.app.ble.Packets
import com.smartwatch.app.ui.theme.AccentAmber
import com.smartwatch.app.ui.theme.AccentBlue
import com.smartwatch.app.ui.theme.AccentGreen
import com.smartwatch.app.ui.theme.AccentOrange
import com.smartwatch.app.ui.theme.AccentRed
import com.smartwatch.app.ui.theme.AccentViolet
import com.smartwatch.app.ui.theme.Bg0
import com.smartwatch.app.ui.theme.DarkBg0
import com.smartwatch.app.ui.theme.DarkBg1
import com.smartwatch.app.ui.theme.DarkBg2
import com.smartwatch.app.ui.theme.DarkTextMuted
import com.smartwatch.app.ui.theme.DarkTextPrimary
import com.smartwatch.app.ui.theme.Surface2
import com.smartwatch.app.ui.theme.DarkSurface2
import com.smartwatch.app.ui.theme.TextMuted
import com.smartwatch.app.ui.theme.TextPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin

/** Dark palette follows Me → Settings → Theme (system|dark|light), not only system. */
internal val LocalAppDark = compositionLocalOf { false }

@Composable
private fun cardColor(): Color = if (LocalAppDark.current) DarkBg1 else Color.White

@Composable
private fun pageBg(): Color = if (LocalAppDark.current) DarkBg0 else Bg0

@Composable
private fun txtColor(): Color = if (LocalAppDark.current) DarkTextPrimary else TextPrimary

@Composable
private fun mutColor(): Color = if (LocalAppDark.current) DarkTextMuted else TextMuted

@Composable
private fun lineColor(): Color = if (LocalAppDark.current) Color(0xFF232331) else Color(0xFFE4DCC8)

@Composable
private fun card2Color(): Color = if (LocalAppDark.current) DarkBg2 else Color(0xFFF7F3EA)

private val TAB_ROUTES = listOf("home", "health", "sport", "device", "me")

private data class SportMode(val name: String, val emoji: String, val outdoor: Boolean)

private val SPORT_MODES = listOf(
    SportMode("Walk", "🚶", true),
    SportMode("Run", "🏃", true),
    SportMode("Cycling", "🚴", true),
    SportMode("Mountaineering", "🧗", true),
    SportMode("Badminton", "🏸", false),
    SportMode("Pingpong", "🏓", false),
    SportMode("Basketball", "🏀", false),
    SportMode("Football", "⚽", false),
    SportMode("Jump rope", "🪢", false),
    SportMode("Tennis", "🎾", false),
    SportMode("Yoga", "🧘", false),
    SportMode("Golf", "⛳", false),
    SportMode("Volleyball", "🏐", false),
    SportMode("Pilates", "🧘", false),
    SportMode("Skiing", "⛷️", true),
)

private val HEALTH_STAGES = listOf(
    Triple("heart", "Heart rate", "❤️"),
    Triple("hrtest", "Heart rate test", "🧪"),
    Triple("sleep", "Sleep", "🌙"),
    Triple("spo2", "Blood oxygen", "🫁"),
    Triple("data", "Data", "📊"),
)

private val WEEK_DAYS = listOf("M", "T", "W", "T", "F", "S", "S")

/** 0x25 multi-sport type → (name, emoji). Vendor step classes: 0=walk, 1=run, 8=bike. */
private fun sportLabel(type: Int): Pair<String, String> = when (type) {
    0 -> "Walk" to "🚶"
    1 -> "Run" to "🏃"
    2 -> "Jogging" to "🏃"
    3 -> "Hiking" to "🥾"
    4 -> "Trail Run" to "🏃"
    5 -> "Treadmill" to "🏃"
    6 -> "Indoor Run" to "🏃"
    7 -> "Fitness" to "🏋️"
    8 -> "Cycling" to "🚴"
    9 -> "Indoor Cycling" to "🚴"
    10 -> "Swimming" to "🏊"
    11 -> "Rowing" to "🚣"
    12 -> "Jump Rope" to "🪢"
    13 -> "Yoga" to "🧘"
    14 -> "Strength" to "🏋️"
    15 -> "Elliptical" to "🏃"
    else -> "Sport $type" to "🏅"
}

private fun isNotificationListenerOn(context: android.content.Context): Boolean {
    return try {
        val flat = AndroidSettings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners",
        )
        !flat.isNullOrBlank() && flat.contains(context.packageName)
    } catch (_: Throwable) {
        false
    }
}

@Composable
fun RootNav(app: SmartwatchApp) {
    val permsDone by app.settings.permsDone.collectAsState()
    var route by remember { mutableStateOf("home") }
    var openedSportRec by remember { mutableStateOf<Triple<Long, Int, Int>?>(null) }
    var openWeekRec by remember { mutableStateOf(false) }
    val themeMode by app.settings.themeMode.collectAsState()
    val dark = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }

    var runSport by remember { mutableStateOf(SPORT_MODES[1]) }
    var runRunning by remember { mutableStateOf(false) }
    var runPaused by remember { mutableStateOf(false) }
    var runElapsed by remember { mutableStateOf(0L) }
    var runAvg by remember { mutableStateOf("—") }
    var runMax by remember { mutableStateOf("—") }
    var runMin by remember { mutableStateOf("—") }

    val view = LocalView.current
    SideEffect {
        try {
            val activity = view.context as? Activity ?: return@SideEffect
            @Suppress("DEPRECATION")
            activity.window.statusBarColor = AndroidColor.parseColor(if (dark) "#05060A" else "#F3EFE6")
            @Suppress("DEPRECATION")
            activity.window.navigationBarColor = AndroidColor.parseColor(if (dark) "#0A0A10" else "#EFE8DA")
            if (!dark) {
                @Suppress("DEPRECATION")
                activity.window.decorView.systemUiVisibility =
                    android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or
                        android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            }
        } catch (_: Throwable) {
        }
    }

    CompositionLocalProvider(LocalAppDark provides dark) {
        Box(Modifier.fillMaxSize().background(pageBg())) {
            if (!permsDone) {
                val act = LocalView.current.context as? Activity
                PermissionScreen(
                    onDone = {
                        app.settings.setPermsDone(true)
                        (act as? com.smartwatch.app.MainActivity)?.onPermissionsChanged()
                    },
                )
            } else {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (route) {
                        "home", "home-empty" -> HomeScreen(
                            app,
                            empty = route == "home-empty",
                            onGo = { route = it },
                        )
                        "add" -> AddDeviceScreen(
                            app,
                            onBack = {
                                route = if (app.settings.watchAddr.value.isNullOrBlank()) "home-empty" else "home"
                            },
                        )
                        "health" -> HealthScreen(app)
                        "sport" -> SportScreen(
                            app = app,
                            onOpenSport = { mode ->
                                runSport = mode
                                runRunning = false
                                runPaused = false
                                runElapsed = 0L
                                runAvg = "—"; runMax = "—"; runMin = "—"
                                route = "run"
                            },
                            onOpenWeekRec = {
                                openWeekRec = true
                                openedSportRec = null
                                route = "recdetail"
                            },
                            onOpenSportRec = { rec ->
                                openWeekRec = false
                                openedSportRec = rec
                                route = "recdetail"
                            },
                        )
                        "device" -> DeviceScreen(app, onGo = { route = it })
                        "raise" -> RaiseScreen(onBack = { route = "device" })
                        "alarms" -> AlarmsScreen(app, onBack = { route = "device" })
                        "sedentary" -> SedentaryScreen(app, onBack = { route = "device" })
                        "reminders" -> DrinkMedicineScreen(app, onBack = { route = "device" })
                        "me" -> MeScreen(app, onGo = { route = it })
                        "notify" -> NotifyScreen(onBack = { route = "me" })
                        "healthset" -> HealthSetScreen(onBack = { route = "me" })
                        "run" -> RunScreen(
                            sport = runSport,
                            running = runRunning,
                            paused = runPaused,
                            elapsed = runElapsed,
                            avg = runAvg, maxBpm = runMax, minBpm = runMin,
                            onRunningChange = {
                                runRunning = it
                                if (it) {
                                    runPaused = false
                                    runElapsed = 0L
                                    runAvg = "—"; runMax = "—"; runMin = "—"
                                }
                            },
                            onPausedChange = { runPaused = it },
                            onTick = { e, a, mx, mn ->
                                runElapsed = e; runAvg = a; runMax = mx; runMin = mn
                            },
                            onStop = {
                                // Finished phone run → real Records list, not fake demo.
                                openWeekRec = false
                                openedSportRec = null
                                route = "recdetail"
                            },
                            onBack = { route = "sport" },
                        )
                        "exdetail" -> ExDetailScreen(
                            title = "${runSport.emoji} ${if (runSport.name == "Run") "Outdoor Run" else runSport.name}",
                            outdoor = runSport.outdoor,
                            elapsed = runElapsed,
                            avg = runAvg,
                            onBack = { route = "sport" },
                        )
                        "recdetail" -> RecDetailScreen(
                            app = app,
                            rec = openedSportRec,
                            weekMode = openWeekRec,
                            onBack = { route = "sport" },
                        )
                        else -> HomeScreen(app, empty = false, onGo = { route = it })
                    }
                }
                if (route in TAB_ROUTES || route == "notify" || route == "healthset") {
                    BottomNav(
                        current = when (route) {
                            "notify", "healthset" -> "me"
                            "home-empty" -> "home"
                            else -> route
                        },
                        onGo = { r -> route = r },
                    )
                }
            }
            } // end !permsDone else
        }
    }
}

// ───────────────────────── PRE-ENTRY PERMISSIONS (Gadgetbridge-style) ─────────────────────────

@Composable
private fun PermissionScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    fun refresh() { tick++ }

    val btOk = remember(tick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) ==
            PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED
    }
    val notifOk = remember(tick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }
    val phoneOk = remember(tick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) ==
            PackageManager.PERMISSION_GRANTED
    }
    val listenerOk = remember(tick) { isNotificationListenerOn(context) }

    val runtimeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        refresh()
        (context as? com.smartwatch.app.MainActivity)?.onPermissionsChanged()
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        // Header matches entry page (S logo + title)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(30.dp).background(AccentAmber, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) { Text("S", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF16161A)) }
            Spacer(Modifier.width(8.dp))
            Text("Smartwatch", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = txtColor())
        }
        Text(
            "Enable permissions so the app can find your watch,\nnotify you, and show call alerts.",
            fontSize = 13.sp,
            color = mutColor(),
            modifier = Modifier.padding(horizontal = 18.dp),
            lineHeight = 18.sp,
        )

        SectionTitle("Required access")

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = cardColor()),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        ) {
            Column {
                PermRow(
                    emoji = "📶",
                    title = "Nearby devices",
                    desc = "Scan & connect to your smartwatch (Bluetooth)",
                    ok = btOk,
                    onEnable = {
                        runtimeLauncher.launch(
                            arrayOf(
                                Manifest.permission.BLUETOOTH_SCAN,
                                Manifest.permission.BLUETOOTH_CONNECT,
                            ),
                        )
                    },
                )
                PermRow(
                    emoji = "🔔",
                    title = "Notifications",
                    desc = "Push phone alerts to the watch",
                    ok = notifOk,
                    onEnable = {
                        runtimeLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                    },
                )
                PermRow(
                    emoji = "📞",
                    title = "Phone state",
                    desc = "Show incoming calls on the watch",
                    ok = phoneOk,
                    onEnable = {
                        runtimeLauncher.launch(arrayOf(Manifest.permission.READ_PHONE_STATE))
                    },
                )
                PermRow(
                    emoji = "📋",
                    title = "Notification access",
                    desc = "Read notifications to forward to the watch",
                    ok = listenerOk,
                    onEnable = {
                        val i = android.content.Intent(AndroidSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                        i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(i)
                    },
                )
            }
        }

        Spacer(Modifier.height(20.dp))
        val allOk = btOk && notifOk && phoneOk && listenerOk
        ActChip(if (allOk) "Continue" else "Continue anyway") { onDone() }
        Spacer(Modifier.height(8.dp))
        Text(
            if (allOk) "All set — tap to open the app"
            else "You can grant the rest later in system settings",
            fontSize = 12.sp,
            color = mutColor(),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
        )
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun PermRow(
    emoji: String,
    title: String,
    desc: String,
    ok: Boolean,
    onEnable: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(38.dp)
                .background(
                    if (ok) AccentGreen.copy(alpha = 0.15f) else AccentAmber.copy(alpha = 0.15f),
                    RoundedCornerShape(10.dp),
                ),
            contentAlignment = Alignment.Center,
        ) { Text(emoji, fontSize = 17.sp) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = txtColor())
            Text(desc, fontSize = 11.5.sp, color = mutColor(), lineHeight = 15.sp)
        }
        Spacer(Modifier.width(8.dp))
        if (ok) {
            Text("✓ Granted", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AccentGreen)
        } else {
            Box(
                Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(AccentAmber)
                    .clickable { onEnable() }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            ) {
                Text(
                    "Enable",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF16161A),
                )
            }
        }
    }
}

// ───────────────────────── SPORT RECORD DETAIL (session from 0x25 samples) ─────────────────────────

/** One aggregated multi-sport session (consecutive same-type 0x25 minutes, gap ≤ 5 min). */
private data class SportSession(
    val type: Int,
    val startTs: Long,
    val endTs: Long,
    val minutes: Int,
    val sampleValues: List<Int>,
    val avgHr: Int?,
    val maxHr: Int?,
    val kcal: Int,
    val steps: Int,
    val km: Float?,
) {
    val durationSec: Long get() = minutes * 60L
    val paceMinPerKm: String?
        get() = km?.takeIf { it >= 0.1f }?.let {
            val totalMin = durationSec / 60.0
            val perKm = totalMin / it
            val m = perKm.toInt()
            val s = ((perKm - m) * 60).toInt()
            "%d:%02d".format(m, s)
        }
}

/** Group 0x25 minute samples into sessions: same type, gap ≤ 5 minutes. */
private fun aggregateSportSessions(
    samples: List<Triple<Long, Int, Int>>,
    hrHistory: List<Pair<Long, Int>>,
    stepHistory: List<Pair<Long, Int>>,
): List<SportSession> {
    if (samples.isEmpty()) return emptyList()
    val sorted = samples.sortedBy { it.first }
    val sessions = mutableListOf<MutableList<Triple<Long, Int, Int>>>()
    var cur = mutableListOf(sorted[0])
    for (i in 1 until sorted.size) {
        val prev = cur.last()
        val next = sorted[i]
        val sameType = next.second == prev.second
        val gapMin = (next.first - prev.first) / 60
        if (sameType && gapMin in 1..5) {
            cur.add(next)
        } else {
            sessions.add(cur)
            cur = mutableListOf(next)
        }
    }
    sessions.add(cur)

    return sessions.map { group ->
        val type = group.first().second
        val start = group.first().first
        val end = group.last().first
        val values = group.map { it.third }
        val hrs = hrHistory.filter { it.first in start..end }.map { it.second }
        val stepsIn = stepHistory.filter { it.first in start..end }.map { it.second }
        val steps = if (stepsIn.size >= 2) (stepsIn.max() - stepsIn.min()).coerceAtLeast(0) else 0
        val sumVal = values.sum()
        val kcal = when {
            values.all { it in 0..80 } && sumVal > 0 -> sumVal
            else -> estimateKcal(type, group.size)
        }
        val km = when (type) {
            0, 1, 2, 4, 5, 6, 8, 9 -> {
                if (steps > 0) steps * 0.00075f
                else estimateKm(type, group.size)
            }
            else -> null
        }
        SportSession(
            type = type,
            startTs = start,
            endTs = end,
            minutes = group.size,
            sampleValues = values,
            avgHr = hrs.average().takeIf { hrs.isNotEmpty() }?.toInt(),
            maxHr = hrs.maxOrNull(),
            kcal = kcal,
            steps = steps,
            km = km?.takeIf { it > 0.05f },
        )
    }
}

private fun estimateKcal(type: Int, minutes: Int): Int {
    val perMin = when (type) {
        0 -> 3.5f
        1, 2, 4, 5, 6 -> 8f
        3 -> 6f
        7, 14, 15 -> 5f
        8, 9 -> 7f
        10 -> 9f
        11 -> 7f
        12 -> 10f
        13 -> 3f
        else -> 5f
    }
    return (minutes * perMin).toInt().coerceAtLeast(1)
}

private fun estimateKm(type: Int, minutes: Int): Float? = when (type) {
    0 -> minutes * 0.07f
    1, 2, 4, 5, 6 -> minutes * 0.15f
    3 -> minutes * 0.09f
    8, 9 -> minutes * 0.35f
    else -> null
}

private fun findSessionFor(
    sessions: List<SportSession>,
    ts: Long,
    type: Int,
): SportSession? =
    sessions.firstOrNull { ts in it.startTs..it.endTs && it.type == type }
        ?: sessions.filter { it.type == type }
            .minByOrNull { kotlin.math.abs(it.startTs - ts) }
            ?.takeIf { kotlin.math.abs(it.startTs - ts) <= 30 * 60 }

private fun fmtDuration(sec: Long): String {
    val h = sec / 3600
    val m = (sec % 3600) / 60
    val s = sec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

@Composable
private fun RecDetailScreen(
    app: SmartwatchApp,
    rec: Triple<Long, Int, Int>?,
    weekMode: Boolean = false,
    onBack: () -> Unit,
) {
    val sportHist = app.keepFit.sportHistory.collectAsState().value
    val hrHist = app.keepFit.hrHistory.collectAsState().value
    val sessions = remember(sportHist, hrHist) {
        aggregateSportSessions(sportHist, hrHist, emptyList())
    }
    val weekSessions = remember(sessions) {
        val now = System.currentTimeMillis() / 1000
        val weekAgo = now - 7 * 24 * 3600L
        sessions.filter { it.endTs >= weekAgo }.sortedByDescending { it.startTs }
    }
    val selected = remember(sessions, rec) {
        if (rec != null) findSessionFor(sessions, rec.first, rec.second) else null
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        AppHeader(if (weekMode) "This Week" else "Exercise details", onBack = onBack)

        if (weekMode) {
            val totMin = weekSessions.sumOf { it.minutes }
            val totKcal = weekSessions.sumOf { it.kcal }
            val totKm = weekSessions.mapNotNull { it.km }.sum()
            val hrs = weekSessions.mapNotNull { it.avgHr }
            val avgHr = hrs.average().takeIf { hrs.isNotEmpty() }?.toInt()
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF1A2230)),
            ) {
                Column(Modifier.padding(18.dp)) {
                    Text("📅 Week summary", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text(
                        "${weekSessions.size} session${if (weekSessions.size == 1) "" else "s"} from watch",
                        fontSize = 12.sp, color = Color(0xFF9AA0B4),
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        HeroStat(if (totKm > 0.05f) "%.2f".format(totKm) else "—", "km")
                        HeroStat(fmtDuration(totMin * 60L), "time")
                        HeroStat(avgHr?.toString() ?: "—", "avg bpm", Color(0xFFF87171))
                        HeroStat("$totKcal", "kcal")
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            if (weekSessions.isEmpty()) {
                Text(
                    "No outdoor run or other sport sessions this week yet.\nStart one on the watch, or finish a phone run — they appear here after sync.",
                    fontSize = 13.sp,
                    color = mutColor(),
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp),
                )
            } else {
                ListCard {
                    weekSessions.forEach { s -> SessionRow(s) }
                }
            }
            Spacer(Modifier.height(24.dp))
            return@Column
        }

        if (selected == null) {
            Text(
                if (sessions.isEmpty())
                    "No sport sessions yet — finish a run on the watch or phone, then sync."
                else
                    "Pick a record below",
                fontSize = 13.sp,
                color = mutColor(),
                modifier = Modifier.padding(18.dp),
            )
            if (sessions.isNotEmpty()) {
                ListCard {
                    sessions.takeLast(12).reversed().forEach { s -> SessionRow(s) }
                }
            }
            Spacer(Modifier.height(24.dp))
            return@Column
        }

        val s = selected
        val (sName, sEmoji) = sportLabel(s.type)
        val when_ = remember(s.startTs) {
            java.text.SimpleDateFormat("EEEE · MMM d, HH:mm", java.util.Locale.getDefault())
                .format(java.util.Date(s.startTs * 1000))
        }

        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF1A2230)),
        ) {
            Column(Modifier.padding(18.dp)) {
                Text("$sEmoji $sName", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text(when_, fontSize = 12.sp, color = Color(0xFF9AA0B4))
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    HeroStat(fmtDuration(s.durationSec), "time")
                    HeroStat(s.avgHr?.toString() ?: "—", "avg bpm", Color(0xFFF87171))
                    HeroStat(s.maxHr?.toString() ?: "—", "max bpm", Color(0xFFF87171))
                    HeroStat("${s.kcal}", "kcal")
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    HeroStat(
                        s.km?.let { "%.2f".format(it) } ?: "—",
                        "km",
                        Color(0xFF22C55E),
                    )
                    HeroStat(s.paceMinPerKm ?: "—", "min/km", AccentOrange)
                    HeroStat("${s.minutes}", "min")
                    HeroStat(if (s.steps > 0) "%,d".format(s.steps) else "—", "steps")
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = cardColor()),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("❤️ Heart rate", fontWeight = FontWeight.SemiBold, color = txtColor())
                Spacer(Modifier.height(8.dp))
                StatRow(
                    (s.maxHr?.toString() ?: "—") to "Max",
                    (s.avgHr?.toString() ?: "—") to "Avg",
                    s.sampleValues.size.toString() to "Minutes",
                )
                Text(
                    if (s.avgHr != null)
                        "Avg ${s.avgHr} · Max ${s.maxHr} bpm from watch HR samples during this session."
                    else
                        "No HR samples during this session — enable HR on the watch and re-sync.",
                    fontSize = 12.sp,
                    color = mutColor(),
                    lineHeight = 17.sp,
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = cardColor()),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Session", fontWeight = FontWeight.SemiBold, color = txtColor())
                Spacer(Modifier.height(6.dp))
                Text(
                    "${s.minutes} minute${if (s.minutes == 1) "" else "s"} of $sName · " +
                        "${s.kcal} kcal" +
                        (s.km?.let { " · %.2f km".format(it) } ?: "") +
                        (s.paceMinPerKm?.let { " · $it /km" } ?: ""),
                    fontSize = 13.sp,
                    color = mutColor(),
                    lineHeight = 18.sp,
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SessionRow(s: SportSession) {
    val (sName, sEmoji) = sportLabel(s.type)
    val t = remember(s.startTs) {
        java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.US)
            .format(java.util.Date(s.startTs * 1000))
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(36.dp)
                .background(AccentBlue.copy(alpha = 0.15f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) { Text(sEmoji, fontSize = 16.sp) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(sName, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = txtColor())
            Text(
                "$t · ${fmtDuration(s.durationSec)}" +
                    (s.avgHr?.let { " · $it bpm avg" } ?: ""),
                fontSize = 11.5.sp,
                color = mutColor(),
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("${s.kcal} kcal", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AccentBlue)
            if (s.km != null) {
                Text("%.2f km".format(s.km), fontSize = 11.sp, color = mutColor())
            }
        }
    }
}

@Composable
private fun BottomNav(current: String, onGo: (String) -> Unit) {
    val items = listOf(
        Triple("home", "🏠", "Home"),
        Triple("health", "❤️", "Health"),
        Triple("sport", "📊", "Sport"),
        Triple("device", "⌚", "Device"),
        Triple("me", "👤", "Me"),
    )
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (LocalAppDark.current) Color(0xFF0A0A10) else Color(0xFFEFE8DA))
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        items.forEach { (key, icon, label) ->
            val on = current == key
            Column(
                Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onGo(key) }
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(icon, fontSize = 18.sp)
                Text(
                    label,
                    fontSize = 11.sp,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (on) txtColor() else mutColor(),
                )
            }
        }
    }
}

@Composable
private fun AppHeader(title: String, end: String = "", onBack: (() -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable { onBack() },
                contentAlignment = Alignment.Center,
            ) { Text("‹", fontSize = 22.sp, color = txtColor()) }
            Spacer(Modifier.width(8.dp))
        } else {
            Box(
                Modifier
                    .size(30.dp)
                    .background(AccentAmber, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) { Text("S", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF16161A)) }
            Spacer(Modifier.width(8.dp))
        }
        Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = txtColor(), modifier = Modifier.weight(1f))
        if (end.isNotEmpty()) {
            Text(end, fontSize = 14.sp, color = mutColor(), modifier = Modifier.padding(4.dp))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = mutColor(),
        modifier = Modifier.padding(start = 18.dp, top = 14.dp, bottom = 4.dp),
    )
}

@Composable
private fun ListCard(children: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor()),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
    ) {
        Column(Modifier.padding(vertical = 2.dp), content = children)
    }
}

@Composable
private fun RowItem(
    emoji: String,
    tint: Color,
    title: String,
    end: @Composable (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(32.dp)
                .background(tint.copy(alpha = 0.15f), RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center,
        ) { Text(emoji, fontSize = 15.sp) }
        Spacer(Modifier.width(12.dp))
        Text(
            title,
            fontSize = 14.5.sp,
            color = txtColor(),
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (end != null) end() else Text("›", color = mutColor(), fontSize = 16.sp)
    }
}

@Composable
private fun AppSwitch(on: Boolean, onChange: (Boolean) -> Unit) {
    Switch(checked = on, onCheckedChange = onChange)
}

@Composable
private fun StatChip(label: String, value: String) {
    Column {
        Text(label, fontSize = 11.sp, color = mutColor())
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = txtColor())
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.HomeAct(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .weight(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(card2Color())
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = txtColor()) }
}

@Composable
private fun PStat(v: String, l: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(v, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = txtColor())
        Text(l, fontSize = 11.sp, color = mutColor())
    }
}

private fun fmtTime(s: Long): String {
    val m = s / 60
    val sec = s % 60
    return "%02d:%02d".format(m, sec)
}

// ───────────────────────── HOME ─────────────────────────

@Composable
private fun HomeScreen(app: SmartwatchApp, empty: Boolean, onGo: (String) -> Unit) {
    val state by app.keepFit.state.collectAsState()
    val batt by app.keepFit.battery.collectAsState()
    val hr by app.keepFit.hrBpm.collectAsState()
    val mask by app.keepFit.featureMask.collectAsState()
    val addr by app.settings.watchAddr.collectAsState()
    val name by app.settings.watchName.collectAsState()
    val context = LocalContext.current
    val connected = !addr.isNullOrBlank() && state == LinkState.READY

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(30.dp).background(AccentAmber, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) { Text("S", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF16161A)) }
            Spacer(Modifier.width(8.dp))
            Text(
                if (empty || addr.isNullOrBlank()) "No device" else (name ?: "GTR Mini"),
                fontSize = 22.sp, fontWeight = FontWeight.Bold, color = txtColor(),
                modifier = Modifier.weight(1f),
            )
            Box(
                Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(card2Color())
                    .clickable { onGo("add") },
                contentAlignment = Alignment.Center,
            ) { Text("＋", fontSize = 18.sp, color = txtColor()) }
        }
        Text(
            when {
                empty || addr.isNullOrBlank() -> "Tap ＋ to scan for your smartwatch"
                connected -> "Connected · ready"
                else -> "Paired · ${state.name.lowercase()}"
            },
            fontSize = 13.sp, color = mutColor(),
            modifier = Modifier.padding(horizontal = 18.dp),
        )

        SectionTitle("My Device")
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = cardColor()),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        ) {
            if (empty || addr.isNullOrBlank()) {
                Column(
                    Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("⌚", fontSize = 40.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("No smartwatch paired", fontWeight = FontWeight.SemiBold, color = txtColor())
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Make sure the watch is powered on and nearby,\nthen tap Scan to find it.",
                        fontSize = 12.5.sp, color = mutColor(), textAlign = TextAlign.Center, lineHeight = 17.sp,
                    )
                    Spacer(Modifier.height(14.dp))
                    val thumb = runCatching {
                        androidx.compose.ui.res.painterResource(com.smartwatch.app.R.drawable.watch_thumb)
                    }.getOrNull()
                    if (thumb != null) {
                        androidx.compose.foundation.Image(
                            painter = thumb,
                            contentDescription = "watch",
                            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth().height(120.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    ActChip("◉ Scan for watch") { onGo("add") }
                }
            } else {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF111111)),
                            contentAlignment = Alignment.Center,
                        ) {
                            val thumb = runCatching {
                                androidx.compose.ui.res.painterResource(com.smartwatch.app.R.drawable.watch_thumb)
                            }.getOrNull()
                            if (thumb != null) {
                                androidx.compose.foundation.Image(
                                    painter = thumb,
                                    contentDescription = "watch",
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                    modifier = Modifier.size(64.dp),
                                )
                            } else {
                                Text("⌚", fontSize = 28.sp, color = Color.White)
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(name ?: "GTR Mini", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = txtColor())
                            Spacer(Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(8.dp).background(AccentGreen, CircleShape))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (connected) "Connected" else state.name,
                                    fontSize = 12.sp,
                                    color = if (connected) AccentGreen else AccentOrange,
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                StatChip("Battery", batt?.let { "$it%" } ?: "—")
                                StatChip("HR", hr?.toString() ?: "—")
                                StatChip("Feats", mask?.let { "0x${it.toString(16)}" } ?: "—")
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        HomeAct("Find watch") {
                            app.keepFit.sendAsync(Packets.findPhone(3))
                            Toast.makeText(context, "Ringing watch…", Toast.LENGTH_SHORT).show()
                        }
                        HomeAct("Sync time") {
                            val offMs = java.util.TimeZone.getDefault()
                                .getOffset(System.currentTimeMillis())
                            app.keepFit.sendAsync(
                                Packets.timeSync(System.currentTimeMillis() / 1000, offMs),
                            )
                            Toast.makeText(context, "Time synced → watch", Toast.LENGTH_SHORT).show()
                        }
                        HomeAct("Reconnect") {
                            val addr = app.settings.watchAddr.value
                            if (addr.isNullOrBlank()) {
                                Toast.makeText(context, "No watch paired", Toast.LENGTH_SHORT).show()
                            } else if (state == LinkState.DISCONNECTED) {
                                app.keepFit.connect(addr)
                                Toast.makeText(context, "Connecting…", Toast.LENGTH_SHORT).show()
                            } else {
                                // Already linked: connect() no-ops — re-query chips instead.
                                app.keepFit.refreshStatus()
                                Toast.makeText(context, "Refreshing status…", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ───────────────────────── SPORT ─────────────────────────

@Composable
private fun SportScreen(
    app: SmartwatchApp,
    onOpenSport: (SportMode) -> Unit,
    onOpenWeekRec: () -> Unit,
    onOpenSportRec: (Triple<Long, Int, Int>) -> Unit,
) {
    val stepsWeek = app.keepFit.stepsWeek.collectAsState().value
    val stepsToday = app.keepFit.stepsToday.collectAsState().value
    val weekSum = stepsWeek.sum().takeIf { stepsWeek.any { it > 0 } }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        AppHeader("Sport", end = "🎯")

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = cardColor()),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("📈 ", fontSize = 14.sp)
                    Text("This Week", fontWeight = FontWeight.SemiBold, color = txtColor(), modifier = Modifier.weight(1f))
                    Text(
                        when {
                            weekSum != null -> "Steps %,d".format(weekSum.toLong())
                            stepsToday != null -> "Steps %,d".format(stepsToday.toLong())
                            else -> "Steps —"
                        },
                        fontSize = 12.sp, color = mutColor(),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth().height(90.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    // Real week from watch (stepsWeek[0]=today … [6]=6 days ago)
                    if (stepsWeek.isEmpty() || stepsWeek.all { it == 0 }) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(72.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(card2Color()),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "No step data yet — open Health → Data after sync",
                                fontSize = 12.sp, color = mutColor(),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp),
                            )
                        }
                    } else {
                        val labels = listOf("M", "T", "W", "T", "F", "S", "S")
                        // stepsWeek[0]=today … [6]=6 days ago → display oldest left
                        val display = stepsWeek.reversed() // oldest → newest
                        val maxDisp = display.maxOrNull()?.coerceAtLeast(1) ?: 1
                        display.forEachIndexed { idx, s ->
                            val hi = idx == display.lastIndex
                            Column(
                                Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onOpenWeekRec() },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom,
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(((s.toFloat() / maxDisp) * 64f).dp.coerceAtLeast(2.dp))
                                        .background(
                                            if (hi) AccentOrange else AccentBlue.copy(alpha = 0.55f),
                                            RoundedCornerShape(6.dp),
                                        ),
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    // idx 0 = 6 days ago … 6 = today
                                    labels[(idx + 1) % 7],
                                    fontSize = 11.sp, color = mutColor(),
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Real multi-sport day samples from watch (0x25 pull)
        val sportHist = app.keepFit.sportHistory.collectAsState().value
        if (sportHist.isNotEmpty()) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = cardColor()),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("🏃 ", fontSize = 14.sp)
                        Text("Records", fontWeight = FontWeight.SemiBold, color = txtColor(), modifier = Modifier.weight(1f))
                        Text(
                            "${remember(sportHist) { aggregateSportSessions(sportHist, app.keepFit.hrHistory.value, emptyList()).size }} sessions",
                            fontSize = 12.sp,
                            color = mutColor(),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    val sessions = remember(sportHist) {
                        aggregateSportSessions(sportHist, app.keepFit.hrHistory.value, emptyList())
                    }
                    if (sessions.isEmpty()) {
                        Text(
                            "No sessions yet — finish a run on the watch, then sync.",
                            fontSize = 12.5.sp,
                            color = mutColor(),
                        )
                    } else {
                        sessions.takeLast(6).reversed().forEach { s ->
                            val (sName, sEmoji) = sportLabel(s.type)
                            val t = remember(s.startTs) {
                                java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.US)
                                    .format(java.util.Date(s.startTs * 1000))
                            }
                            // Open detail with a representative sample triple for session lookup.
                            val rec = Triple(s.startTs, s.type, s.sampleValues.firstOrNull() ?: 0)
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onOpenSportRec(rec) }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    Modifier
                                        .size(36.dp)
                                        .background(AccentBlue.copy(alpha = 0.15f), RoundedCornerShape(10.dp)),
                                    contentAlignment = Alignment.Center,
                                ) { Text(sEmoji, fontSize = 16.sp) }
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(sName, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = txtColor())
                                    Text(
                                        "$t · ${fmtDuration(s.durationSec)}" +
                                            (s.avgHr?.let { " · $it bpm" } ?: ""),
                                        fontSize = 11.5.sp,
                                        color = mutColor(),
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("${s.kcal} kcal", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AccentBlue)
                                    if (s.km != null) {
                                        Text("%.2f km".format(s.km), fontSize = 11.sp, color = mutColor())
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = cardColor()),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("🏅 ", fontSize = 14.sp)
                    Text("Exercise", fontWeight = FontWeight.SemiBold, color = txtColor(), modifier = Modifier.weight(1f))
                    Text("${SPORT_MODES.size} modes", fontSize = 12.sp, color = mutColor())
                }
                Spacer(Modifier.height(12.dp))
                SPORT_MODES.chunked(4).forEach { rowModes ->
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowModes.forEach { m ->
                            Column(
                                Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(card2Color())
                                    .border(1.dp, lineColor(), RoundedCornerShape(12.dp))
                                    .clickable { onOpenSport(m) }
                                    .padding(vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(m.emoji, fontSize = 20.sp)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    m.name,
                                    fontSize = 10.5.sp,
                                    color = txtColor(),
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        repeat(4 - rowModes.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Spacer(Modifier.height(24.dp))
    }
}

// ───────────────────────── DEVICE ─────────────────────────

@Composable
private fun DeviceScreen(app: SmartwatchApp, onGo: (String) -> Unit) {
    val state by app.keepFit.state.collectAsState()
    val batt by app.keepFit.battery.collectAsState()
    val addr by app.settings.watchAddr.collectAsState()
    val name by app.settings.watchName.collectAsState()
    var format24 by remember { mutableStateOf(true) }
    var antiLost by remember { mutableStateOf(true) }
    var shakePhoto by remember { mutableStateOf(false) }
    val context = LocalContext.current

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        AppHeader("Device", end = "⋮")

        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = cardColor()),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(56.dp).background(card2Color(), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    val thumb = runCatching {
                        androidx.compose.ui.res.painterResource(com.smartwatch.app.R.drawable.watch_thumb)
                    }.getOrNull()
                    if (thumb != null) {
                        androidx.compose.foundation.Image(
                            painter = thumb,
                            contentDescription = "watch",
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier.size(56.dp),
                        )
                    } else {
                        Text("⌚", fontSize = 28.sp)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(name ?: "Aolon GTR Mini", fontWeight = FontWeight.Bold, color = txtColor())
                    Text(addr ?: "Not paired", fontSize = 12.sp, color = mutColor())
                    Text("FW 1.0.9 · ${state.name}", fontSize = 11.5.sp, color = mutColor())
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).border(1.5.dp, AccentGreen, CircleShape))
                        Spacer(Modifier.width(6.dp))
                        Text(batt?.let { "$it%" } ?: "—", fontSize = 12.5.sp, color = AccentGreen, fontWeight = FontWeight.SemiBold)
                    }
                }
                Box(
                    Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(AccentRed.copy(alpha = 0.15f))
                        .clickable {
                            app.keepFit.disconnect()
                            app.settings.setWatchAddr("")
                            app.settings.setWatchName(null)
                            onGo("home-empty")
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) { Text("Unbind", fontSize = 12.sp, color = AccentRed, fontWeight = FontWeight.SemiBold) }
            }
        }

        SectionTitle("Display & Wake")
        ListCard {
            RowItem("✋", Color(0xFF22D3EE), "Raise to wake", onClick = { onGo("raise") })
            RowItem("🔆", AccentBlue, "Screen light time", onClick = { onGo("raise") })
            RowItem("👆", AccentViolet, "Touch sensitivity")
            RowItem("🕐", AccentAmber, "12 / 24-hour format", end = {
                AppSwitch(format24) { format24 = it }
            })
        }

        SectionTitle("Watch Face")
        ListCard {
            RowItem("🏪", AccentViolet, "Dial Market", onClick = {
                // Do NOT leave watch in OTA/transfer state (rocket icon blocks UI).
                // Full dial push not implemented yet — no-op until OTA pipeline exists.
                Toast.makeText(context, "Dial Market — coming soon", Toast.LENGTH_SHORT).show()
            })
            RowItem("🖼", Color(0xFFFF2D55), "Custom Wallpaper", onClick = {
                // Do NOT send wallpaperState(1) without end — sticks transfer icon.
                Toast.makeText(context, "Custom Wallpaper — coming soon", Toast.LENGTH_SHORT).show()
            })
        }

        SectionTitle("Reminders & Alerts")
        ListCard {
            RowItem("⏰", AccentOrange, "Alarms", onClick = { onGo("alarms") })
            RowItem("🪑", AccentBlue, "Sedentary reminder", onClick = { onGo("sedentary") })
            RowItem("💧", Color(0xFF22D3EE), "Drink-water & medicine", onClick = { onGo("reminders") })
            RowItem("🌙", AccentViolet, "Do Not Disturb", onClick = {
                app.keepFit.sendAsync(
                    Packets.raiseWake(
                        lift = true, vibrate = true, dnd = true,
                        dndStartH = 23, dndStartM = 0, dndEndH = 7, dndEndM = 0,
                        callNotMuted = false, shortVib = true, wearMode = 2, lightDegree = 3,
                    ),
                )
                Toast.makeText(context, "DND 23:00–07:00 → watch", Toast.LENGTH_SHORT).show()
            })
            RowItem("🔔", Color(0xFFFF2D55), "App notifications", onClick = { onGo("notify") })
        }

        SectionTitle("Health & Tools")
        ListCard {
            RowItem("❤️", Color(0xFFFF2D55), "Auto heart-rate", onClick = { onGo("health") })
            RowItem("📍", AccentGreen, "Find my watch", onClick = {
                app.keepFit.sendAsync(Packets.findPhone(3))
                Toast.makeText(context, "Ringing watch…", Toast.LENGTH_SHORT).show()
            })
            RowItem("📶", AccentBlue, "Anti-lost", end = { AppSwitch(antiLost) { antiLost = it } })
            RowItem("🔋", AccentOrange, "Power saving")
            RowItem("📳", AccentBlue, "Shake to take photo", end = {
                AppSwitch(shakePhoto) { v ->
                    shakePhoto = v
                    Toast.makeText(
                        context,
                        if (v) "Shake → open Camera · volume inject shoots" else "Shake to take photo off",
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            })
            RowItem("🔄", AccentViolet, "Firmware update")
        }

        SectionTitle("Remote shutter")
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = cardColor()),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val a11yOn = isShutterServiceEnabled(context)
                Text(
                    if (a11yOn) "System camera: ON — watch button injects volume shutter"
                    else "If the service is missing from Accessibility: Apps → Smartwatch → ⋮ → Allow restricted settings (Android 13+ sideload), then enable Smartwatch Camera Shutter.",
                    color = mutColor(), fontSize = 13.sp, lineHeight = 18.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActChip("Open camera") {
                        val i = android.content.Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
                        i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(i)
                        app.keepFit.sendAsync(Packets.camera(true))
                    }
                    ActChip(if (a11yOn) "Accessibility ✓" else "Enable shutter") {
                        openShutterAccessibilitySettings(context)
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ───────────────────────── RAISE ─────────────────────────

@Composable
private fun RaiseScreen(onBack: () -> Unit) {
    val appCtx = LocalContext.current.applicationContext as SmartwatchApp
    var lift by remember { mutableStateOf(true) }
    var sens by remember { mutableIntStateOf(4) }
    val lights = listOf("5s", "10s", "15s", "30s")
    val persisted = appCtx.settings.screenLightTime
    var light by remember {
        mutableIntStateOf(
            lights.indexOfFirst { it.removeSuffix("s").toIntOrNull() == persisted }
                .takeIf { it >= 0 } ?: 1,
        )
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        AppHeader("Raise to wake", onBack = onBack)
        ListCard {
            RowItem("✋", Color(0xFF22D3EE), "Lift wrist to wake screen", end = {
                AppSwitch(lift) { v ->
                    lift = v
                    appCtx.keepFit.sendAsync(Packets.raiseWake(lift = v, vibrate = true))
                }
            })
        }
        SectionTitle("Sensitivity")
        ListCard {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Level $sens · ${sens * 20}% (default)",
                    color = txtColor(), fontSize = 14.sp, modifier = Modifier.weight(1f),
                )
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                (1..5).forEach { n ->
                    val on = sens == n
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (on) AccentAmber else card2Color())
                            .clickable {
                            sens = n
                            appCtx.keepFit.sendAsync(
                                Packets.raiseWake(
                                    lift = true, vibrate = true, dnd = false,
                                    lightDegree = n,
                                ),
                            )
                        }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "$n\n${n * 20}%",
                            fontSize = 11.sp,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (on) Color(0xFF16161A) else txtColor(),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        SectionTitle("Screen light time")
        ListCard {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                lights.forEachIndexed { i, label ->
                    val on = light == i
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (on) AccentAmber else card2Color())
                            .clickable {
                            light = i
                            val secs = lights[i].removeSuffix("s").toIntOrNull() ?: 10
                            appCtx.settings.setScreenLightTime(secs)
                            appCtx.keepFit.sendAsync(Packets.screenLightTime(secs))
                            android.widget.Toast.makeText(
                                appCtx, "Screen light ${lights[i]} → watch",
                                android.widget.Toast.LENGTH_SHORT,
                            ).show()
                        }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            label,
                            fontSize = 13.sp,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (on) Color(0xFF16161A) else txtColor(),
                        )
                    }
                }
            }
        }
        SectionTitle("Touch sensitivity")
        ListCard {
            RowItem("👆", AccentViolet, "Standard")
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ───────────────────────── REMINDERS & ALERTS ─────────────────────────

private data class AlarmCfg(
    val id: Int,
    val enable: Boolean,
    val hour: Int,
    val minute: Int,
    val label: String,
)

/** ± time stepper used by alarms / windows. */
@Composable
private fun TimeStepper(
    hour: Int,
    minute: Int,
    onHour: (Int) -> Unit,
    onMinute: (Int) -> Unit,
) {
    fun pad(n: Int) = if (n < 10) "0$n" else "$n"
    @Composable
    fun androidx.compose.foundation.layout.RowScope.StepBox(
        text: String,
        onDec: () -> Unit,
        onInc: () -> Unit,
    ) {
        Row(
            Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(card2Color()).padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(28.dp).clip(CircleShape).background(cardColor()).clickable { onDec() },
                contentAlignment = Alignment.Center,
            ) { Text("\u2212", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = txtColor()) }
            Text(text, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = txtColor())
            Box(
                Modifier.size(28.dp).clip(CircleShape).background(cardColor()).clickable { onInc() },
                contentAlignment = Alignment.Center,
            ) { Text("+", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = txtColor()) }
        }
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StepBox(pad(hour), { onHour((hour + 23) % 24) }, { onHour((hour + 1) % 24) })
        StepBox(pad(minute), { onMinute((minute + 59) % 60) }, { onMinute((minute + 1) % 60) })
    }
}

@Composable
private fun ChoiceRow(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (i in options.indices) {
            val label = options[i]
            val on = selected == i
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (on) AccentAmber else card2Color())
                    .clickable { onSelect(i) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    fontSize = 12.5.sp,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (on) Color(0xFF16161A) else txtColor(),
                )
            }
        }
    }
}

@Composable
private fun SyncChip(label: String, onClick: () -> Unit) {
    ActChip(label, onClick)
}

private fun loadAlarms(json: String): List<AlarmCfg> {
    if (json.isBlank()) {
        return listOf(
            AlarmCfg(1, true, 7, 30, "Morning"),
            AlarmCfg(2, true, 22, 0, "Sleep"),
        )
    }
    return try {
        val arr = org.json.JSONArray(json)
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    AlarmCfg(
                        id = o.getInt("id"),
                        enable = o.getBoolean("en"),
                        hour = o.getInt("h").coerceIn(0, 23),
                        minute = o.getInt("m").coerceIn(0, 59),
                        label = o.optString("label", ""),
                    ),
                )
            }
        }
    } catch (_: Exception) {
        listOf(AlarmCfg(1, true, 7, 30, "Morning"))
    }
}

private fun saveAlarms(list: List<AlarmCfg>): String {
    val arr = org.json.JSONArray()
    list.forEach { a ->
        arr.put(
            org.json.JSONObject().apply {
                put("id", a.id)
                put("en", a.enable)
                put("h", a.hour)
                put("m", a.minute)
                put("label", a.label)
            },
        )
    }
    return arr.toString()
}

@Composable
private fun AlarmsScreen(app: SmartwatchApp, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var alarms by remember { mutableStateOf(loadAlarms(app.settings.getAlarmsJson())) }
    var synced by remember { mutableStateOf(false) }

    fun persist() {
        app.settings.setAlarmsJson(saveAlarms(alarms))
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        AppHeader("Alarms", onBack = onBack)
        Text(
            "Set times, then Sync — pushes 0x0D + label 0x1C to the watch",
            color = mutColor(), fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
        )
        ListCard {
            for (idx in alarms.indices) {
                val a = alarms[idx]
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(32.dp).background(AccentOrange.copy(alpha = 0.15f), RoundedCornerShape(9.dp)),
                        contentAlignment = Alignment.Center,
                    ) { Text("⏰", fontSize = 15.sp) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        val hh = if (a.hour < 10) "0${a.hour}" else "${a.hour}"
                        val mm = if (a.minute < 10) "0${a.minute}" else "${a.minute}"
                        Text(
                            "$hh:$mm",
                            fontSize = 22.sp, fontWeight = FontWeight.Bold, color = txtColor(),
                        )
                        Text(
                            if (a.label.isNotBlank()) a.label else "Alarm ${a.id}",
                            fontSize = 12.sp, color = mutColor(),
                        )
                    }
                    AppSwitch(a.enable) { v ->
                        alarms = alarms.toMutableList().also { it[idx] = a.copy(enable = v) }
                        persist()
                    }
                    Spacer(Modifier.width(6.dp))
                    Box(
                        Modifier.size(28.dp).clip(CircleShape).background(card2Color()).clickable {
                            if (alarms.size > 1) {
                                alarms = alarms.filterIndexed { i, _ -> i != idx }
                                persist()
                            }
                        },
                        contentAlignment = Alignment.Center,
                    ) { Text("✕", fontSize = 12.sp, color = AccentRed) }
                }
                TimeStepper(
                    hour = a.hour,
                    minute = a.minute,
                    onHour = { h ->
                        alarms = alarms.toMutableList().also { it[idx] = a.copy(hour = h) }
                        persist()
                    },
                    onMinute = { m ->
                        alarms = alarms.toMutableList().also { it[idx] = a.copy(minute = m) }
                        persist()
                    },
                )
                if (idx < alarms.lastIndex) {
                    Box(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp)
                            .height(1.dp).background(card2Color()),
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ActChip("Add alarm") {
                if (alarms.size < 8) {
                    val nextId = (alarms.maxOfOrNull { it.id } ?: 0) + 1
                    alarms = alarms + AlarmCfg(nextId, true, 8, 0, "Alarm $nextId")
                    persist()
                }
            }
            SyncChip(if (synced) "Synced ✓" else "Sync to watch") {
                scope.launch {
                    // Pace multi-packet 0x0D+0x1C so the watch can absorb each write
                    alarms.forEach { a ->
                        Packets.alarm(
                            id = a.id,
                            hour = a.hour,
                            minute = a.minute,
                            single = true,
                            enable = a.enable,
                            label = if (a.enable) a.label else "",
                        ).forEach { pkt ->
                            app.keepFit.send(pkt)
                            kotlinx.coroutines.delay(70)
                        }
                        kotlinx.coroutines.delay(40)
                    }
                    synced = true
                    kotlinx.coroutines.delay(2000)
                    synced = false
                    Toast.makeText(
                        context,
                        "${alarms.count { it.enable }} alarm(s) → watch",
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

private data class SedCfg(
    val en: Boolean,
    val period: Int,
    val sh: Int,
    val sm: Int,
    val eh: Int,
    val em: Int,
)

@Composable
private fun SedentaryScreen(app: SmartwatchApp, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val default = SedCfg(true, 60, 9, 0, 18, 0)
    var cfg by remember {
        mutableStateOf(
            runCatching {
                val o = org.json.JSONObject(app.settings.getSedentaryJson().ifBlank {
                    """{"en":true,"period":60,"sh":9,"sm":0,"eh":18,"em":0}"""
                })
                SedCfg(
                    en = o.getBoolean("en"),
                    period = o.getInt("period"),
                    sh = o.getInt("sh"), sm = o.getInt("sm"),
                    eh = o.getInt("eh"), em = o.getInt("em"),
                )
            }.getOrDefault(default),
        )
    }
    val periods = listOf(30, 45, 60, 90, 120)
    var synced by remember { mutableStateOf(false) }

    fun persist(next: SedCfg) {
        cfg = next
        app.settings.setSedentaryJson(
            org.json.JSONObject().apply {
                put("en", next.en)
                put("period", next.period)
                put("sh", next.sh); put("sm", next.sm)
                put("eh", next.eh); put("em", next.em)
            }.toString(),
        )
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        AppHeader("Sedentary reminder", onBack = onBack)
        ListCard {
            RowItem("🪑", AccentBlue, "Remind me to move", end = {
                AppSwitch(cfg.en) { v -> persist(cfg.copy(en = v)) }
            })
        }
        SectionTitle("Interval")
        ListCard {
            ChoiceRow(
                options = periods.map { "${it}m" },
                selected = periods.indexOf(cfg.period).let { if (it >= 0) it else 2 },
            ) { i -> persist(cfg.copy(period = periods[i])) }
        }
        SectionTitle("Active window")
        ListCard {
            Text(
                "Start",
                color = mutColor(), fontSize = 12.sp,
                modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp),
            )
            TimeStepper(
                hour = cfg.sh, minute = cfg.sm,
                onHour = { h -> persist(cfg.copy(sh = h)) },
                onMinute = { m -> persist(cfg.copy(sm = m)) },
            )
            Text(
                "End",
                color = mutColor(), fontSize = 12.sp,
                modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 6.dp),
            )
            TimeStepper(
                hour = cfg.eh, minute = cfg.em,
                onHour = { h -> persist(cfg.copy(eh = h)) },
                onMinute = { m -> persist(cfg.copy(em = m)) },
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
            SyncChip(if (synced) "Synced ✓" else "Sync to watch") {
                scope.launch {
                    // 0x08: Packets.sedentary converts min→s (vendor snooze*60); 0 = off
                    val mins = if (cfg.en) cfg.period else 0
                    app.keepFit.send(Packets.sedentary(mins, cfg.sh, cfg.sm, cfg.eh, cfg.em))
                    synced = true
                    kotlinx.coroutines.delay(2000)
                    synced = false
                    Toast.makeText(
                        context,
                        if (cfg.en) {
                            "Sedentary every ${cfg.period} min ${cfg.sh}:${cfg.sm}\u2013${cfg.eh}:${cfg.em} \u2192 watch"
                        } else {
                            "Sedentary off \u2192 watch"
                        },
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

private data class ReminderCfg(
    val en: Boolean,
    val period: Int,
    val sh: Int,
    val sm: Int,
    val eh: Int,
    val em: Int,
)

@Composable
private fun ReminderBlock(
    title: String,
    emoji: String,
    tint: Color,
    cfg: ReminderCfg,
    onChange: (ReminderCfg) -> Unit,
    onSync: (ReminderCfg) -> Unit,
    synced: Boolean,
) {
    val periods = listOf(15, 30, 60, 120, 180)
    SectionTitle(title)
    ListCard {
        RowItem(emoji, tint, "Enable", end = {
            AppSwitch(cfg.en) { v -> onChange(cfg.copy(en = v)) }
        })
        Text(
            "Every",
            color = mutColor(), fontSize = 12.sp,
            modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 6.dp),
        )
        ChoiceRow(
            options = periods.map { if (it < 60) "${it}m" else "${it / 60}h" },
            selected = periods.indexOf(cfg.period).let { if (it >= 0) it else 2 },
        ) { i -> onChange(cfg.copy(period = periods[i])) }
        Text(
            "Window",
            color = mutColor(), fontSize = 12.sp,
            modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 4.dp),
        )
        TimeStepper(
            hour = cfg.sh, minute = cfg.sm,
            onHour = { h -> onChange(cfg.copy(sh = h)) },
            onMinute = { m -> onChange(cfg.copy(sm = m)) },
        )
        TimeStepper(
            hour = cfg.eh, minute = cfg.em,
            onHour = { h -> onChange(cfg.copy(eh = h)) },
            onMinute = { m -> onChange(cfg.copy(em = m)) },
        )
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
            SyncChip(if (synced) "Synced ✓" else "Sync to watch") { onSync(cfg) }
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun DrinkMedicineScreen(app: SmartwatchApp, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val defaultDrink = ReminderCfg(true, 60, 9, 0, 21, 0)
    val defaultMed = ReminderCfg(false, 120, 8, 0, 22, 0)

    fun parse(json: String, fallback: ReminderCfg): ReminderCfg {
        if (json.isBlank()) return fallback
        return try {
            val o = org.json.JSONObject(json)
            ReminderCfg(
                en = o.getBoolean("en"),
                period = o.getInt("period"),
                sh = o.getInt("sh"), sm = o.getInt("sm"),
                eh = o.getInt("eh"), em = o.getInt("em"),
            )
        } catch (_: Exception) {
            fallback
        }
    }

    val loaded = remember {
        runCatching {
            val root = org.json.JSONObject(app.settings.getRemindersJson())
            Pair(
                parse(root.optJSONObject("drink")?.toString() ?: "", defaultDrink),
                parse(root.optJSONObject("medicine")?.toString() ?: "", defaultMed),
            )
        }.getOrDefault(Pair(defaultDrink, defaultMed))
    }
    var drink by remember { mutableStateOf(loaded.first) }
    var med by remember { mutableStateOf(loaded.second) }
    var syncDrink by remember { mutableStateOf(false) }
    var syncMed by remember { mutableStateOf(false) }

    fun persistAll() {
        app.settings.setRemindersJson(
            org.json.JSONObject().apply {
                put(
                    "drink",
                    org.json.JSONObject().apply {
                        put("en", drink.en); put("period", drink.period)
                        put("sh", drink.sh); put("sm", drink.sm)
                        put("eh", drink.eh); put("em", drink.em)
                    },
                )
                put(
                    "medicine",
                    org.json.JSONObject().apply {
                        put("en", med.en); put("period", med.period)
                        put("sh", med.sh); put("sm", med.sm)
                        put("eh", med.eh); put("em", med.em)
                    },
                )
            }.toString(),
        )
    }

    fun push(type: Int, c: ReminderCfg, done: (Boolean) -> Unit) {
        scope.launch {
            // 0x31: Packets.reminder converts min→s; last bytes type,type; 0 = off
            val mins = if (c.en) c.period else 0
            app.keepFit.send(Packets.reminder(mins, c.sh, c.sm, c.eh, c.em, type = type))
            done(true)
            kotlinx.coroutines.delay(2000)
            done(false)
            Toast.makeText(
                context,
                if (c.en) {
                    "${if (type == 1) "Drink" else "Medicine"} every ${c.period} min → watch"
                } else {
                    "${if (type == 1) "Drink" else "Medicine"} off → watch"
                },
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        AppHeader("Drink & medicine", onBack = onBack)
        ReminderBlock(
            title = "Drink water",
            emoji = "💧",
            tint = Color(0xFF22D3EE),
            cfg = drink,
            onChange = { drink = it; persistAll() },
            onSync = { c -> push(1, c) { syncDrink = it } },
            synced = syncDrink,
        )
        ReminderBlock(
            title = "Medicine",
            emoji = "💊",
            tint = AccentViolet,
            cfg = med,
            onChange = { med = it; persistAll() },
            onSync = { c -> push(2, c) { syncMed = it } },
            synced = syncMed,
        )
        Spacer(Modifier.height(24.dp))
    }
}

// ───────────────────────── ME ─────────────────────────

@Composable
private fun MeScreen(app: SmartwatchApp, onGo: (String) -> Unit) {
    val themeMode by app.settings.themeMode.collectAsState()
    val context = LocalContext.current

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        AppHeader("Me", end = "⚙️")

        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = cardColor()),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        ) {
            Column {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(52.dp).background(AccentAmber, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Text("Y", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Color(0xFF16161A)) }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("yhcho", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = txtColor())
                        Text("🎯 Daily goal 8,000 steps · 🔥 streak 12 days", fontSize = 12.sp, color = mutColor())
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    PStat("175", "cm"); PStat("68", "kg"); PStat("28", "age"); PStat("72", "stride cm")
                }
                Spacer(Modifier.height(10.dp))
            }
        }

        SectionTitle("Sync & Data")
        ListCard {
            RowItem("📈", AccentGreen, "Google Fit link")
            RowItem("🧪", AccentViolet, "ECG / SpO₂ / Pressure")
        }

        SectionTitle("Extras from the catalog")
        ListCard {
            RowItem("🗣", AccentViolet, "AI assistant")
        }

        SectionTitle("Settings")
        ListCard {
            RowItem("🎨", AccentAmber, "Theme", end = {
                Row(
                    Modifier
                        .background(card2Color(), RoundedCornerShape(8.dp))
                        .padding(2.dp),
                ) {
                    listOf("dark" to "Dark", "light" to "Light").forEach { (mode, label) ->
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (themeMode == mode) AccentAmber else Color.Transparent)
                                .clickable { app.settings.setThemeMode(mode) }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (themeMode == mode) Color(0xFF16161A) else txtColor(),
                            )
                        }
                    }
                }
            })
            RowItem("🔔", Color(0xFFFF2D55), "Notifications", onClick = { onGo("notify") })
            RowItem("📱", AccentBlue, "Health", onClick = { onGo("healthset") })
        }

        Spacer(Modifier.height(14.dp))
        ListCard {
            RowItem("ℹ️", Color(0xFFFF6B81), "About & version", onClick = {
                val pi = context.packageManager.getPackageInfo(context.packageName, 0)
                Toast.makeText(
                    context,
                    "Smartwatch ${pi.versionName} (${pi.versionCode})",
                    Toast.LENGTH_SHORT,
                ).show()
            })
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ───────────────────────── NOTIFY ─────────────────────────

@Composable
private fun NotifyScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        AppHeader("Notifications", onBack = onBack)
        Text(
            "Push watch alerts from this phone",
            fontSize = 13.sp, color = mutColor(),
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
        )
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = cardColor()),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("WhatsApp", fontWeight = FontWeight.SemiBold, color = txtColor())
                Spacer(Modifier.height(6.dp))
                Text(
                    "• Stickers → readable phrase\n• Photos / voice / video → readable phrase\n• Calls → watch accept / decline",
                    fontSize = 13.5.sp, color = mutColor(), lineHeight = 19.sp,
                )
            }
        }
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = cardColor()),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Service", fontWeight = FontWeight.SemiBold, color = txtColor())
                Spacer(Modifier.height(6.dp))
                Text(
                    "Notification access required — enable Smartwatch in system settings.",
                    fontSize = 13.5.sp, color = mutColor(), lineHeight = 19.sp,
                )
                Spacer(Modifier.height(12.dp))
                ActChip("Open settings") {
                    val i = android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                    i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(i)
                    Toast.makeText(context, "Enable Smartwatch access", Toast.LENGTH_SHORT).show()
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ───────────────────────── HEALTH SET ─────────────────────────

@Composable
private fun HealthSetScreen(onBack: () -> Unit) {
    val order = remember { mutableStateListOf(*HEALTH_STAGES.map { it.first }.toTypedArray()) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        AppHeader("Health order", onBack = onBack)
        Text(
            "Swipe order on the Health page. First item is the default view.",
            fontSize = 12.5.sp, color = mutColor(),
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
        )
        ListCard {
            order.forEachIndexed { idx, key ->
                val name = HEALTH_STAGES.first { it.first == key }.second
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${idx + 1}.", color = mutColor(), fontSize = 13.sp, modifier = Modifier.width(28.dp))
                    Text(name, color = txtColor(), fontSize = 14.5.sp, modifier = Modifier.weight(1f))
                    Text("↑", color = AccentBlue, fontSize = 16.sp, modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            if (idx > 0) {
                                val t = order[idx - 1]
                                order[idx - 1] = order[idx]
                                order[idx] = t
                            }
                        }
                        .padding(6.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("↓", color = AccentBlue, fontSize = 16.sp, modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            if (idx < order.lastIndex) {
                                val t = order[idx + 1]
                                order[idx + 1] = order[idx]
                                order[idx] = t
                            }
                        }
                        .padding(6.dp))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(AccentAmber)
                .clickable { }
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) { Text("Save order", fontWeight = FontWeight.SemiBold, color = Color(0xFF16161A)) }
        Spacer(Modifier.height(24.dp))
    }
}

// ───────────────────────── HEALTH (h-scroll stages) ─────────────────────────

@Composable
private fun HealthScreen(app: SmartwatchApp) {
    val hrOn by app.settings.hrEnabled.collectAsState()
    val hr by app.keepFit.hrBpm.collectAsState()
    val goal by app.settings.goal.collectAsState()
    var stage by remember { mutableIntStateOf(0) }
    var range by remember { mutableStateOf("Day") }
    val ranges = listOf("Day", "Week", "Month")
    val scroll = rememberScrollState()

    Column(Modifier.fillMaxSize()) {
        AppHeader("Health")
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HEALTH_STAGES.forEachIndexed { i, (_, title, _) ->
                val on = stage == i
                Box(
                    Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (on) AccentAmber else card2Color())
                        .clickable { stage = i }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    Text(
                        title,
                        fontSize = 13.sp,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (on) Color(0xFF16161A) else txtColor(),
                    )
                }
            }
        }

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ranges.forEach { r ->
                    val on = range == r
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (on) AccentAmber else card2Color())
                            .clickable { range = r }
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        Text(
                            r,
                            fontSize = 12.5.sp,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (on) Color(0xFF16161A) else txtColor(),
                        )
                    }
                }
            }

            when (HEALTH_STAGES[stage].first) {
                "heart" -> HeartStage(app, hrOn, hr, goal)
                "hrtest" -> HrTestStage(app, hr)
                "sleep" -> SleepStage(app)
                "spo2" -> Spo2Stage(app)
                "data" -> DataStage(app, goal)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StageCard(title: String, children: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor()),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, color = txtColor(), fontSize = 15.sp)
            Spacer(Modifier.height(10.dp))
            this.children()
        }
    }
}

@Composable
private fun MiniBars(heights: List<Float>, hiIndex: Int = -1) {
    Row(
        Modifier.fillMaxWidth().height(80.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        heights.forEachIndexed { i, h ->
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight(h.coerceIn(0.08f, 1f))
                    .background(
                        if (i == hiIndex) AccentOrange else AccentRed.copy(alpha = 0.65f),
                        RoundedCornerShape(4.dp),
                    ),
            )
        }
    }
}

@Composable
private fun StatRow(vararg pairs: Pair<String, String>) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        pairs.forEach { (v, l) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Text(v, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = txtColor())
                Text(l, fontSize = 11.sp, color = mutColor())
            }
        }
    }
}

@Composable
private fun HeartStage(app: SmartwatchApp, hrOn: Boolean, hr: Int?, goal: Int) {
    StageCard("Heart rate") {
        Text(if (hrOn) "Continuous · every 1 min" else "Off", color = mutColor(), fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        Text(hr?.toString() ?: "—", fontSize = 40.sp, fontWeight = FontWeight.Bold, color = txtColor())
        Text("bpm live", fontSize = 12.sp, color = mutColor())
        Spacer(Modifier.height(12.dp))
        val hist = app.keepFit.hrHistory.collectAsState().value
        if (hist.isNotEmpty()) {
            val vals = hist.map { it.second }
            MiniBars(vals.takeLast(7).map { it / 100f }, hiIndex = -1)
            Spacer(Modifier.height(12.dp))
            StatRow(
                vals.max().toString() to "Max",
                vals.min().toString() to "Min",
                vals.average().toInt().toString() to "Avg",
                "—" to "Rest",
            )
        } else {
            StatRow("—" to "Max", "—" to "Min", "—" to "Avg", "—" to "Rest")
            Text("No history yet — start HR test", fontSize = 12.sp, color = mutColor())
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActChip(if (hrOn) "HR ON" else "Enable HR") {
                app.settings.setHrEnabled(!hrOn)
                app.keepFit.sendAsync(Packets.autoHr(!hrOn, 1))
            }
            ActChip("Push goal") { app.keepFit.sendAsync(Packets.stepGoal(goal)) }
        }
    }
}

@Composable
private fun HrTestStage(app: SmartwatchApp, hr: Int?) {
    var elapsed by remember { mutableIntStateOf(0) }
    // Shared with watch: 0x14 bpm / 0x15 close / bpm=0 end all clear this
    val measuring = app.keepFit.hrMeasuring.collectAsState().value
    val scope = rememberCoroutineScope()
    val hist = app.keepFit.hrHistory.collectAsState().value
    val (hAvg, hMax, hMin) = remember(hist) {
        if (hist.isEmpty()) Triple("—", "—", "—")
        else Triple(
            hist.map { it.second }.average().toInt().toString(),
            hist.maxOf { it.second }.toString(),
            hist.minOf { it.second }.toString(),
        )
    }
    // Elapsed timer follows watch-side measuring (stops when test completes)
    LaunchedEffect(measuring) {
        if (measuring) {
            elapsed = 0
            while (measuring) {
                delay(1000)
                if (measuring) elapsed++
            }
        }
    }
    StageCard("Heart rate test") {
        Text(if (measuring) "Measuring…" else "Tap to start", color = mutColor(), fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        Text(hr?.let { "$it bpm" } ?: "— bpm", fontSize = 36.sp, fontWeight = FontWeight.Bold, color = txtColor())
        Text("Realtime HR (0x14/0x15)", fontSize = 12.sp, color = mutColor())
        Spacer(Modifier.height(12.dp))
        StatRow(hAvg to "Avg", hMax to "Max", hMin to "Min", "${elapsed}″" to "Elapsed")
        Spacer(Modifier.height(12.dp))
        ActChip(if (measuring) "Stop" else "Start test") {
            if (!measuring) {
                elapsed = 0
                // Flip button immediately — watch takes a fews to emit first 0x14 bpm
                val startedAt = System.currentTimeMillis()
                app.keepFit.hrTestStarted()
                // Close any stuck page first, then open — retries if watch was busy
                scope.launch {
                    app.keepFit.send(Packets.hrLive(false))
                    delay(120)
                    app.keepFit.send(Packets.hrLive(true))
                    delay(400)
                    // If no real 0x14 sample since tap, poke again
                    if (!app.keepFit.hasHrSampleSince(startedAt)) {
                        app.keepFit.send(Packets.hrLive(true))
                    }
                    app.keepFit.send(Packets.autoHr(true, 1))
                }
            } else {
                app.keepFit.hrTestStopped()
                app.keepFit.sendAsync(Packets.hrLive(false))
                app.keepFit.sendAsync(Packets.autoHr(false))
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Auto measure schedule", fontSize = 12.sp, color = mutColor())
    }
}

@Composable
private fun SleepStage(app: SmartwatchApp) {
    val deep = app.keepFit.sleepDeep.collectAsState().value
    val light = app.keepFit.sleepLight.collectAsState().value
    val awake = app.keepFit.sleepAwake.collectAsState().value
    val totalMin = deep + light + awake
    StageCard("Sleep") {
        if (totalMin > 0) {
            Text(
                "%d:%02d".format(totalMin / 60, totalMin % 60),
                fontSize = 40.sp, fontWeight = FontWeight.Bold, color = txtColor(),
            )
            Text("total sleep · from watch", fontSize = 12.sp, color = mutColor())
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth().height(28.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                listOf(
                    (deep.coerceAtLeast(1).toFloat()) to AccentBlue,
                    (light.coerceAtLeast(1).toFloat()) to AccentViolet,
                    (awake.coerceAtLeast(1).toFloat()) to AccentOrange,
                ).forEach { (h, c) ->
                    Box(Modifier.weight(h).fillMaxHeight().background(c.copy(alpha = 0.85f), RoundedCornerShape(4.dp)))
                }
            }
            Spacer(Modifier.height(12.dp))
            StatRow(
                "%d:%02d".format(deep / 60, deep % 60) to "Deep",
                "%d:%02d".format(light / 60, light % 60) to "Light",
                "%d:%02d".format(totalMin / 60, totalMin % 60) to "Total",
                "%d:%02d".format(awake / 60, awake % 60) to "Awake",
            )
        } else {
            Text("—", fontSize = 40.sp, fontWeight = FontWeight.Bold, color = txtColor())
            Text("No sleep data yet", fontSize = 12.sp, color = mutColor())
            Spacer(Modifier.height(8.dp))
            Text(
                "Sync once in JYouPro, then return here. Demo records are removed.",
                fontSize = 12.5.sp, color = mutColor(), lineHeight = 17.sp,
            )
        }
    }
}

@Composable
private fun Spo2Stage(app: SmartwatchApp) {
    val context = LocalContext.current
    val measuring = app.keepFit.spo2Measuring.collectAsState().value
    val avg = app.keepFit.spo2Avg.collectAsState().value
    val hist = app.keepFit.spo2History.collectAsState().value
    val hMax = remember(hist) { if (hist.isEmpty()) "—" else hist.maxOf { it.second }.toString() }
    val hMin = remember(hist) { if (hist.isEmpty()) "—" else hist.minOf { it.second }.toString() }
    val hN = hist.size
    StageCard("Blood oxygen") {
        Text(avg?.let { "$it%" } ?: "—%", fontSize = 40.sp, fontWeight = FontWeight.Bold, color = txtColor())
        Text(
            when {
                measuring -> "Measuring…"
                hN > 0 -> "Avg SpO₂ · $hN samples from watch"
                else -> "Avg SpO₂"
            },
            fontSize = 12.sp, color = mutColor(),
        )
        Spacer(Modifier.height(12.dp))
        if (hN > 0) {
            StatRow(
                (avg?.let { "$it%" } ?: "—") to "Avg",
                hMax to "Max",
                hMin to "Min",
                hN.toString() to "Pts",
            )
        } else {
            StatRow((avg?.let { "$it%" } ?: "—") to "Avg SpO₂", "—" to "Fatigue")
        }
        Spacer(Modifier.height(16.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (measuring) AccentRed else AccentAmber)
                .clickable {
                    val next = !measuring
                    app.keepFit.sendAsync(Packets.spo2(next))
                    Toast.makeText(
                        context,
                        if (next) "SpO₂ measure → watch (0x3E)" else "SpO₂ stopped",
                        Toast.LENGTH_SHORT,
                    ).show()
                }
                .padding(vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (measuring) "Stop SpO₂" else "Start SpO₂",
                color = Color(0xFF16161A),
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
            )
        }
    }
}

@Composable
private fun DataStage(app: SmartwatchApp, goal: Int) {
    val steps = app.keepFit.stepsToday.collectAsState().value
    val dist = app.keepFit.distanceM.collectAsState().value
    val kcal = app.keepFit.kcalToday.collectAsState().value
    val week = app.keepFit.stepsWeek.collectAsState().value
    val hrAvg = app.keepFit.hrHistory.collectAsState().value
        .map { it.second }.takeIf { it.isNotEmpty() }?.average()?.toInt()
    StageCard("Data") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Today", fontWeight = FontWeight.SemiBold, color = txtColor(), modifier = Modifier.weight(1f))
            Text("Share ↗", fontSize = 13.sp, color = AccentBlue)
        }
        Spacer(Modifier.height(12.dp))
        Text(
            steps?.let { "%,d".format(it.toLong()) } ?: "—",
            fontSize = 40.sp, fontWeight = FontWeight.Bold, color = txtColor(),
        )
        Text("Steps · from watch", fontSize = 12.sp, color = mutColor())
        Spacer(Modifier.height(12.dp))
        val weekSum = week.sum().takeIf { week.any { it > 0 } }
        StatRow(
            (dist?.let { "%.1f".format(it / 1000f) } ?: "—") to "km",
            (kcal?.toString() ?: "—") to "calories",
            (hrAvg?.toString() ?: "—") to "Avg bpm",
            (weekSum?.let { "%,d".format(it.toLong()) } ?: "—") to "Week steps",
        )
        Spacer(Modifier.height(8.dp))
        Text("Goal $goal", fontSize = 12.sp, color = mutColor())
    }
}

// ───────────────────────── RUN ─────────────────────────

@Composable
private fun RunScreen(
    sport: SportMode,
    running: Boolean,
    paused: Boolean,
    elapsed: Long,
    avg: String, maxBpm: String, minBpm: String,
    onRunningChange: (Boolean) -> Unit,
    onPausedChange: (Boolean) -> Unit,
    onTick: (Long, String, String, String) -> Unit,
    onStop: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var holdProgress by remember { mutableFloatStateOf(0f) }
    var holding by remember { mutableStateOf(false) }

    val context2 = LocalContext.current
    val app = remember {
        context2.applicationContext as SmartwatchApp
    }
    val watchHr = app.keepFit.hrBpm.collectAsState().value

    LaunchedEffect(running, paused) {
        if (running && !paused) {
            // Sport HR: autoHr only — hrLive(0x14) opens the watch measure-HR page (bug 16)
            app.keepFit.sendAsync(Packets.autoHr(true, 1))
            val t0 = System.currentTimeMillis() - elapsed * 1000
            var baseMax = 0
            var baseMin = 999
            while (running && !paused) {
                delay(250)
                val e = (System.currentTimeMillis() - t0) / 1000
                val bpm = app.keepFit.hrBpm.value
                    ?: (110 + sin(e / 3.0) * 8 + (e % 7)).toInt()
                if (bpm in 30..220) {
                    if (bpm > baseMax) baseMax = bpm
                    if (bpm < baseMin) baseMin = bpm
                }
                onTick(
                    e,
                    bpm.toString(),
                    if (baseMax > 0) baseMax.toString() else "—",
                    if (baseMin < 999) baseMin.toString() else "—",
                )
            }
            app.keepFit.sendAsync(Packets.autoHr(false))
        }
    }

    LaunchedEffect(holding) {
        if (holding) {
            val t0 = System.currentTimeMillis()
            while (holding) {
                delay(30)
                val p = (System.currentTimeMillis() - t0) / 1500f
                holdProgress = p.coerceIn(0f, 1f)
                if (p >= 1f) {
                    holding = false
                    holdProgress = 0f
                    onRunningChange(false)
                    Toast.makeText(context, "${sport.name} saved", Toast.LENGTH_SHORT).show()
                    onStop()
                    break
                }
            }
        } else {
            holdProgress = 0f
        }
    }

    Column(Modifier.fillMaxSize()) {
        AppHeader(sport.name, onBack = onBack)

        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(if (sport.outdoor) Color(0xFF1A2230) else Color(0xFF1E1A2E)),
        ) {
            Column(Modifier.padding(18.dp)) {
                Text("${sport.emoji} ${sport.name}", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    HeroStat("0.00", "km")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HeroStat(avg, "Avg", Color(0xFFF87171))
                        HeroStat(maxBpm, "Max", Color(0xFFF87171))
                        HeroStat(minBpm, "Min", Color(0xFFF87171))
                    }
                    HeroStat("0", "kcal")
                    HeroStat(fmtTime(elapsed), "time")
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (!running) {
                Box(
                    Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(AccentOrange)
                        .clickable { onRunningChange(true) },
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(Modifier.size(28.dp)) {
                        val path = Path().apply {
                            moveTo(size.width * 0.28f, size.height * 0.18f)
                            lineTo(size.width * 0.82f, size.height * 0.5f)
                            lineTo(size.width * 0.28f, size.height * 0.82f)
                            close()
                        }
                        drawPath(path, color = Color.White)
                    }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(36.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(AccentAmber)
                                .clickable { onPausedChange(!paused) },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (paused) {
                                Canvas(Modifier.size(20.dp)) {
                                    val path = Path().apply {
                                        moveTo(size.width * 0.25f, size.height * 0.15f)
                                        lineTo(size.width * 0.85f, size.height * 0.5f)
                                        lineTo(size.width * 0.25f, size.height * 0.85f)
                                        close()
                                    }
                                    drawPath(path, color = Color.White)
                                }
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Box(Modifier.size(5.dp, 18.dp).background(Color.White, RoundedCornerShape(2.dp)))
                                    Box(Modifier.size(5.dp, 18.dp).background(Color.White, RoundedCornerShape(2.dp)))
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(if (paused) "Resume" else "Pause", fontSize = 11.sp, color = mutColor())
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(contentAlignment = Alignment.Center) {
                            Canvas(Modifier.size(68.dp)) {
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.15f),
                                    radius = size.minDimension / 2 - 4.dp.toPx(),
                                    style = Stroke(width = 4.dp.toPx()),
                                )
                                if (holdProgress > 0f) {
                                    drawArc(
                                        color = Color.White,
                                        startAngle = -90f,
                                        sweepAngle = 360f * holdProgress,
                                        useCenter = false,
                                        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                                    )
                                }
                            }
                            Box(
                                Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFEF4444))
                                    .pointerInput(Unit) {
                                        detectTapGestures(
                                            onPress = {
                                                holding = true
                                                try {
                                                    awaitPointerEventScope {
                                                        while (true) awaitPointerEvent()
                                                    }
                                                } finally {
                                                    if (holding && holdProgress < 1f) holding = false
                                                }
                                            },
                                        )
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(Modifier.size(16.dp).background(Color.White, RoundedCornerShape(3.dp)))
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("Hold to stop", fontSize = 11.sp, color = mutColor())
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        if (sport.outdoor) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .padding(horizontal = 14.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF1A2230)),
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    drawLine(Color(0xFF2A3548), Offset(0f, size.height * 0.35f), Offset(size.width, size.height * 0.35f), 14.dp.toPx())
                    drawLine(Color(0xFF2A3548), Offset(0f, size.height * 0.7f), Offset(size.width, size.height * 0.7f), 12.dp.toPx())
                    drawLine(Color(0xFF2A3548), Offset(size.width * 0.3f, 0f), Offset(size.width * 0.3f, size.height), 12.dp.toPx())
                    drawLine(Color(0xFF2A3548), Offset(size.width * 0.7f, 0f), Offset(size.width * 0.7f, size.height), 12.dp.toPx())
                    val path = Path().apply {
                        moveTo(size.width * 0.08f, size.height * 0.8f)
                        lineTo(size.width * 0.3f, size.height * 0.8f)
                        lineTo(size.width * 0.3f, size.height * 0.3f)
                        lineTo(size.width * 0.55f, size.height * 0.3f)
                        lineTo(size.width * 0.7f, size.height * 0.5f)
                        lineTo(size.width * 0.9f, size.height * 0.5f)
                    }
                    drawPath(path, Color(0xFFFF5A1F), style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round))
                    drawCircle(Color(0xFF22C55E), 7.dp.toPx(), Offset(size.width * 0.08f, size.height * 0.8f))
                    drawCircle(Color(0xFFFF5A1F), 7.dp.toPx(), Offset(size.width * 0.9f, size.height * 0.5f))
                }
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                        .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) { Text("GPS route", fontSize = 11.sp, color = Color.White) }
            }
        } else {
            Column(
                Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .padding(horizontal = 14.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF1E1A2E)),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(sport.emoji, fontSize = 40.sp)
                Spacer(Modifier.height(8.dp))
                Text("Indoor activity — GPS map not used", fontSize = 13.sp, color = Color(0xFF9AA0B4))
                Text(sport.name, fontSize = 12.sp, color = Color(0xFF9AA0B4))
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun HeroStat(v: String, l: String, c: Color = Color.White) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(v, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = c)
        Text(l, fontSize = 11.sp, color = Color(0xFF9AA0B4))
    }
}

// ───────────────────────── EXDETAIL ─────────────────────────

@Composable
private fun ExDetailScreen(title: String, outdoor: Boolean, elapsed: Long, avg: String, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        AppHeader("Exercise details", onBack = onBack)

        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF1A2230)),
        ) {
            Column(Modifier.padding(18.dp)) {
                Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text(
                    if (outdoor) "Yesterday · 18:20 · Outdoor · 24°C" else "Yesterday · 18:20 · Indoor",
                    fontSize = 12.sp, color = Color(0xFF9AA0B4),
                )
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    HeroStat("5.24", "km")
                    HeroStat(fmtTime(if (elapsed > 0) elapsed else 1930L), "time")
                    HeroStat(if (avg != "—") avg else "168", "avg bpm", Color(0xFFF87171))
                    HeroStat("298", "kcal")
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (outdoor) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .padding(horizontal = 14.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF1A2230)),
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    drawLine(Color(0xFF2A3548), Offset(0f, size.height * 0.3f), Offset(size.width, size.height * 0.3f), 12.dp.toPx())
                    drawLine(Color(0xFF2A3548), Offset(0f, size.height * 0.65f), Offset(size.width, size.height * 0.65f), 10.dp.toPx())
                    val path = Path().apply {
                        moveTo(size.width * 0.05f, size.height * 0.8f)
                        lineTo(size.width * 0.25f, size.height * 0.8f)
                        lineTo(size.width * 0.25f, size.height * 0.3f)
                        lineTo(size.width * 0.5f, size.height * 0.3f)
                        lineTo(size.width * 0.65f, size.height * 0.5f)
                        lineTo(size.width * 0.92f, size.height * 0.5f)
                    }
                    drawPath(path, Color(0xFFFF5A1F), style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round))
                    drawCircle(Color(0xFF22C55E), 6.dp.toPx(), Offset(size.width * 0.05f, size.height * 0.8f))
                    drawCircle(Color(0xFFFF5A1F), 6.dp.toPx(), Offset(size.width * 0.92f, size.height * 0.5f))
                }
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                ) { Text("5.24 km route", fontSize = 11.sp, color = Color.White) }
            }
            Spacer(Modifier.height(12.dp))
        }

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = cardColor()),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("⏱ Splits", fontWeight = FontWeight.SemiBold, color = txtColor())
                Spacer(Modifier.height(10.dp))
                val splits = listOf(
                    "1 km" to (72 to "6:08"),
                    "2 km" to (68 to "6:14"),
                    "3 km" to (75 to "5:58"),
                    "4 km" to (70 to "6:02"),
                    "5 km" to (66 to "6:18"),
                )
                splits.forEach { (km, pair) ->
                    val (w, tm) = pair
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(km, fontSize = 12.sp, color = mutColor(), modifier = Modifier.width(44.dp))
                        Box(Modifier.weight(1f).height(10.dp).background(card2Color(), RoundedCornerShape(5.dp))) {
                            Box(
                                Modifier
                                    .fillMaxWidth(w / 100f)
                                    .fillMaxHeight()
                                    .background(AccentOrange, RoundedCornerShape(5.dp)),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(tm, fontSize = 12.sp, color = txtColor(), modifier = Modifier.width(44.dp), textAlign = TextAlign.End)
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = cardColor()),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("❤️ Heart rate", fontWeight = FontWeight.SemiBold, color = txtColor())
                Spacer(Modifier.height(10.dp))
                // No fake bars — show session HR or em-dashes
                StatRow("—" to "Max", "—" to "Min", "—" to "Avg")
                Text(
                    "HR polyline needs session samples from watch",
                    fontSize = 12.sp, color = mutColor(),
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ─────────── reusable: AddDevice + helpers ───────────

@Composable
private fun AddDeviceScreen(app: SmartwatchApp, onBack: () -> Unit) {
    val found by app.keepFit.foundWatches.collectAsState()
    val scanning by app.keepFit.scanning.collectAsState()
    val state by app.keepFit.state.collectAsState()
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val pageBg = if (dark) DarkBg0 else Bg0
    val cardBg = if (dark) DarkBg1 else Color.White
    val txt = if (dark) DarkTextPrimary else TextPrimary
    val mut = if (dark) DarkTextMuted else TextMuted
    val well = if (dark) DarkSurface2 else Surface2

    // Kick off scan when the screen opens
    LaunchedEffect(Unit) { app.keepFit.startScan() }
    DisposableEffect(Unit) {
        onDispose { app.keepFit.stopScan() }
    }

    Box(Modifier.fillMaxSize().background(pageBg)) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            // Top bar
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(36.dp)
                        .background(well, CircleShape)
                        .clickable {
                            app.keepFit.stopScan()
                            onBack()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("‹", fontSize = 22.sp, color = txt)
                }
                Spacer(Modifier.width(14.dp))
                Text("Add Device", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = txt)
            }

            Text(
                "Searching for nearby devices.",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = txt,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Keep the watch powered on and within range. Only smartwatches are shown — headphones, buds and other Bluetooth gear are filtered out.",
                fontSize = 13.sp,
                color = mut,
                lineHeight = 18.sp,
                modifier = Modifier.padding(horizontal = 20.dp),
            )

            Spacer(Modifier.height(20.dp))

            // ── Satellite / radar ──
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                val thumb = runCatching {
                    androidx.compose.ui.res.painterResource(com.smartwatch.app.R.drawable.watch_thumb)
                }.getOrNull()
                if (thumb != null) {
                    androidx.compose.foundation.Image(
                        painter = thumb,
                        contentDescription = "watch",
                        contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                        modifier = Modifier.size(200.dp),
                    )
                } else {
                    SatelliteRadar(
                        foundCount = found.size,
                        dark = dark,
                        modifier = Modifier.size(260.dp),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                if (scanning) {
                    "Watch filter ON · scanning…"
                } else {
                    "Watch filter ON · ${found.size} smartwatch(es) found"
                },
                fontSize = 12.sp,
                color = mut,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 20.dp),
            )

            Spacer(Modifier.height(16.dp))

            if (found.isEmpty()) {
                Text(
                    if (scanning) "Scanning…" else "No smartwatches nearby",
                    fontSize = 14.sp,
                    color = mut,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 24.dp),
                )
            } else {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    found.forEach { w ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .background(cardBg, RoundedCornerShape(18.dp))
                                .clickable {
                                    app.keepFit.stopScan()
                                    app.settings.setWatchAddr(w.address)
                                    app.settings.setWatchName(w.name)
                                    // connect() no-ops unless DISCONNECTED — drop old link first
                                    if (app.keepFit.state.value != LinkState.DISCONNECTED) {
                                        app.keepFit.disconnect()
                                    }
                                    app.keepFit.connect(w.address)
                                    toastPair(context, w.name)
                                    onBack()
                                }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // Small circle watch icon
                            Box(
                                Modifier
                                    .size(44.dp)
                                    .background(well, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    Modifier
                                        .size(22.dp)
                                        .border(2.5.dp, txt, CircleShape),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(w.name, fontWeight = FontWeight.SemiBold, color = txt, fontSize = 15.sp)
                                Text(
                                    w.address,
                                    color = mut,
                                    fontSize = 12.sp,
                                )
                            }
                            Text(
                                "${w.rssi} dBm",
                                color = mut,
                                fontSize = 12.sp,
                            )
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}


private fun toastPair(context: android.content.Context, name: String) {
    Toast.makeText(context, "Pairing $name…", Toast.LENGTH_SHORT).show()
}

/** Radar sweep + concentric rings; blips for each found watch. */
@Composable
private fun SatelliteRadar(foundCount: Int, dark: Boolean, modifier: Modifier = Modifier) {
    val ring = if (dark) Color.White.copy(alpha = 0.18f) else Color(0xFF16161A).copy(alpha = 0.14f)
    val sweepColor = AccentAmber.copy(alpha = 0.55f)
    val blip = AccentAmber
    val transition = rememberInfiniteTransition(label = "radar")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
        label = "sweep",
    )

    Canvas(modifier) {
        val c = center
        val maxR = size.minDimension / 2f
        // rings
        for (i in 1..4) {
            drawCircle(
                color = ring,
                radius = maxR * i / 4f,
                style = Stroke(width = 2.dp.toPx()),
            )
        }
        // cross
        drawLine(ring, Offset(c.x - maxR, c.y), Offset(c.x + maxR, c.y), 2.dp.toPx())
        drawLine(ring, Offset(c.x, c.y - maxR), Offset(c.x, c.y + maxR), 2.dp.toPx())
        // sweep wedge (simple rotating line + trailing arc)
        val rad = Math.toRadians(angle.toDouble())
        val ex = c.x + maxR * kotlin.math.cos(rad).toFloat()
        val ey = c.y + maxR * kotlin.math.sin(rad).toFloat()
        drawLine(sweepColor, c, Offset(ex, ey), 3.dp.toPx())
        // blips in fixed orbits
        val n = foundCount.coerceAtMost(6)
        for (i in 0 until n) {
            val a = (i * 57.0 + 25.0)
            val ar = Math.toRadians(a)
            val rr = maxR * (0.35f + 0.15f * (i % 3))
            val bx = c.x + rr * kotlin.math.cos(ar).toFloat()
            val by = c.y + rr * kotlin.math.sin(ar).toFloat()
            drawCircle(blip, radius = 7.dp.toPx(), center = Offset(bx, by))
            drawCircle(
                if (dark) Color.Black else Color.White,
                radius = 3.dp.toPx(),
                center = Offset(bx, by),
            )
        }
    }
}

/** Always-tappable action button with press spring — fires onClick on every tap. */
@Composable
private fun DeviceAction(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val dark = isSystemInDarkTheme()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "actScale",
    )
    val elevation by animateDpAsState(
        targetValue = if (pressed) 1.dp else 4.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "actElev",
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin.Center
            }
            .shadow(elevation = elevation, shape = RoundedCornerShape(14.dp), clip = false)
            .background(
                color = if (pressed) {
                    if (dark) Color(0xFF2A2A36) else Color(0xFF2A2A30)
                } else {
                    if (dark) Color(0xFF1E1E26) else Color(0xFF16161A)
                },
                shape = RoundedCornerShape(14.dp),
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

// ───────────────────────── HEALTH ─────────────────────────

// ───────────────────────── NOTIFY ─────────────────────────


private fun isShutterServiceEnabled(context: android.content.Context): Boolean {
    val flat = android.provider.Settings.Secure.getString(
        context.contentResolver,
        android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
    ) ?: return false
    val pkg = context.packageName
    return flat.split(':').any {
        it.startsWith("$pkg/") && it.contains("CameraShutterService")
    }
}

/**
 * Open Accessibility so the shutter service is visible/enableable.
 * Order: service detail page (API 30+) → general Accessibility → app details → Settings.
 * Some OEMs hide downloaded services deep in the tree; detail page jumps straight to it.
 */
private fun openShutterAccessibilitySettings(context: android.content.Context) {
    val comp = android.content.ComponentName(
        context.packageName,
        "com.smartwatch.app.camera.CameraShutterService",
    )
    val attempts = buildList {
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            // Direct to this service's detail page (skips hard-to-find list on OEMs).
            add(
                android.content.Intent("android.settings.ACCESSIBILITY_DETAILS_SETTINGS").apply {
                    putExtra(":settings:fragment_args_key", comp.flattenToString())
                    putExtra(
                        "android.provider.extra.EXTRA_COMPONENT_NAME",
                        comp.flattenToString(),
                    )
                }
            )
        }
        // Some Honor/MagicOS builds expose the service only via app details → accessibility.
        add(
            android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = android.net.Uri.parse("package:${context.packageName}")
            },
        )
        add(android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
        // Fallback: search Settings for our label (works when list filters third-party services).
        add(
            android.content.Intent("android.settings.APP_SEARCH_SETTINGS").apply {
                putExtra("android.app.extra.APP_SEARCH_NAME", "Smartwatch Camera Shutter")
            },
        )
        add(android.content.Intent(android.provider.Settings.ACTION_SETTINGS))
    }
    for (i in attempts) {
        try {
            i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(i)
            return
        } catch (_: Exception) {
            /* try next */
        }
    }
    // Android 13+ sideload: service stays hidden until "Allow restricted settings".
    android.widget.Toast.makeText(
        context,
        "Still missing? Apps → Smartwatch → ⋮ → Allow restricted settings, then retry.",
        android.widget.Toast.LENGTH_LONG,
    ).show()
}

private fun ScanForWatch(app: SmartwatchApp) {
    app.settings.watchAddr.value?.let { app.keepFit.connect(it) }
}

// Shared chip (Health / Settings / Notify)
@Composable
private fun ActChip(label: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "chipScale",
    )
    val elevation by animateDpAsState(
        targetValue = if (pressed) 1.dp else 3.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "chipElev",
    )

    Box(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin.Center
            }
            .shadow(elevation, RoundedCornerShape(12.dp))
            .background(
                color = if (pressed) AccentAmber.copy(alpha = 0.75f) else AccentAmber,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 9.dp),
    ) {
        Text(
            label,
            color = Color(0xFF16161A),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}
