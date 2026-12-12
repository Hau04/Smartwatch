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
import android.content.Context
import android.content.Intent
import android.location.LocationListener
import android.location.LocationManager
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import org.osmdroid.config.Configuration as OsmdroidConf
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Polyline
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartwatch.app.SmartwatchApp
import com.smartwatch.app.data.Dev2Cfg
import com.smartwatch.app.ble.GpsTrack
import com.smartwatch.app.ble.LinkState
import com.smartwatch.app.ble.Packets
import org.osmdroid.views.overlay.Marker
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
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.key
import androidx.compose.ui.layout.onGloballyPositioned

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
private fun lineColor(): Color = if (LocalAppDark.current) Color(0xFF232331) else Color(0xFFE7E8EC)

@Composable
private fun card2Color(): Color = if (LocalAppDark.current) DarkBg2 else Color(0xFFF0F1F4)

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

/**
 * 0x25 multi-sport type → (name, emoji). GB parseSportBlock: low nibble only —
 * **1=WALKING, 2=RUNNING** (verified: this watch streamed type=1 for a walk on
 * both 0x29 and 0x25; the old table here was off — it labeled walks "Run").
 * 0 = filler/other. Labels for 3–15 kept from the older vendor table —
 * unverified; 0x25 rx hex is now logged to settle them from the next capture.
 */
private fun sportLabel(type: Int): Pair<String, String> = when (type) {
    0 -> "Other" to "🏅"
    1 -> "Walk" to "🚶"
    2 -> "Run" to "🏃"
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
    var mapFrom by remember { mutableStateOf("home") } // map workout back-target
    var healthStage by remember { mutableIntStateOf(0) } // health deep-link: 0=heart, 2=sleep, 4=data
    var navHistory by remember { mutableStateOf(listOf<String>()) }
    fun navTo(r: String) {
        if (r != route) {
            navHistory = navHistory + route
            route = r
        }
    }
    // Home cards deep-link into HealthScreen's internal stages (the bare
    // heart/sleep/data routes are dead ends: no back button, no bottom nav).
    val homeGo: (String) -> Unit = { r ->
        when (r) {
            "heart" -> { healthStage = 0; navTo("health") }
            "sleep" -> { healthStage = 2; navTo("health") }
            "data" -> { healthStage = 4; navTo("health") }
            else -> navTo(r)
        }
    }
    // System back = previous page; only the root pops out of the app.
    BackHandler(enabled = route != "home" && route != "home-empty") {
        var h = navHistory
        while (h.isNotEmpty() && h.last() == route) h = h.dropLast(1)
        if (h.isNotEmpty()) {
            route = h.last()
            navHistory = h.dropLast(1)
        } else {
            route = if (app.settings.watchAddr.value.isNullOrBlank()) "home-empty" else "home"
            navHistory = emptyList()
        }
    }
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
            activity.window.statusBarColor = AndroidColor.parseColor(if (dark) "#05060A" else "#F4F5F7")
            @Suppress("DEPRECATION")
            activity.window.navigationBarColor = AndroidColor.parseColor(if (dark) "#0A0A10" else "#F0F1F4")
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
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (route) {
                        "home", "home-empty" -> HomeScreen(
                            app,
                            empty = route == "home-empty",
                            onGo = homeGo,
                            onOpenMap = { mapFrom = "home"; navTo("mapworkout") },
                        )
                        "add" -> AddDeviceScreen(
                            app,
                            onBack = {
                                route = if (app.settings.watchAddr.value.isNullOrBlank()) "home-empty" else "home"
                            },
                        )
                        "health" -> HealthScreen(app, healthStage)
                        "sport" -> SportScreen(
                            app = app,
                            onOpenSport = { mode ->
                                runSport = mode
                                runRunning = false
                                runPaused = false
                                runElapsed = 0L
                                runAvg = "—"; runMax = "—"; runMin = "—"
                                navTo("run")
                            },
                            onOpenWeekRec = {
                                openWeekRec = true
                                openedSportRec = null
                                navTo("recdetail")
                            },
                            onOpenSportRec = { rec ->
                                openWeekRec = false
                                openedSportRec = rec
                                navTo("recdetail")
                            },
                            onOpenMap = { mapFrom = "sport"; navTo("mapworkout") },
                        )
                        "device" -> DeviceScreen(app, onGo = { r -> navTo(r) })
                        "raise" -> RaiseScreen(onBack = { route = "device" })
                        "alarms" -> AlarmsScreen(app, onBack = { route = "device" })
                        "sedentary" -> SedentaryScreen(app, onBack = { route = "device" })
                        "reminders" -> DrinkMedicineScreen(app, onBack = { route = "device" })
                        "dnd" -> DndScreen(app, onBack = { route = "device" })
                        "me" -> MeScreen(app, onGo = { r -> navTo(r) })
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
                                navTo("recdetail")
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
                        "mapworkout" -> MapWorkoutScreen(
                            app = app,
                            onBack = { route = mapFrom },
                        )
                        "recdetail" -> RecDetailScreen(
                            app = app,
                            rec = openedSportRec,
                            weekMode = openWeekRec,
                            onBack = { route = "sport" },
                        )
                        else -> HomeScreen(
                            app,
                            empty = false,
                            onGo = homeGo,
                            onOpenMap = { mapFrom = "home"; navTo("mapworkout") },
                        )
                    }
                }
                if (route in TAB_ROUTES || route == "notify" || route == "healthset") {
                    BottomNav(
                        current = when (route) {
                            "notify", "healthset" -> "me"
                            "home-empty" -> "home"
                            else -> route
                        },
                        onGo = { r -> navTo(r) },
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

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                "Permissions",
                fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = txtColor(),
                modifier = Modifier.align(Alignment.Center),
            )
            Text(
                "•••",
                fontSize = 14.sp, fontWeight = FontWeight.Bold, color = mutColor(),
                modifier = Modifier.align(Alignment.CenterEnd),
            )
        }
        Text(
            "App Permissions",
            fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = mutColor(),
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
        )

        Column(
            Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PermCard(Color(0xFF3B82F6).copy(alpha = 0.15f), { BtGlyph(Color(0xFF3B82F6), 20.dp) },
                "Nearby devices", "Scan and pair with your watch", btOk,
                onToggle = { runtimeLauncher.launch(arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)) })
            PermCard(Color(0xFFF4514C).copy(alpha = 0.12f), { BellGlyph(Color(0xFFF4514C), 20.dp) },
                "Notifications", "Show alerts on watch", notifOk,
                onToggle = { runtimeLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS)) })
            PermCard(Color(0xFF22C55E).copy(alpha = 0.12f), { PhoneGlyph(Color(0xFF22C55E), 20.dp) },
                "Phone state", "Show incoming calls", phoneOk,
                onToggle = { runtimeLauncher.launch(arrayOf(Manifest.permission.READ_PHONE_STATE)) })
            PermCard(Color(0xFFF5C518).copy(alpha = 0.15f), { ListGlyph(Color(0xFFF5C518), 20.dp) },
                "Notification access", "Sync messages to the watch", listenerOk,
                onToggle = {
                    val i = android.content.Intent(AndroidSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                    i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(i)
                })
        }

        Spacer(Modifier.height(18.dp))
        FullBtn("Allow Permissions") { onDone() }
        Spacer(Modifier.height(28.dp))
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

/** Small white dot with amber ring — map START marker. */
private fun startDotIcon(): android.graphics.drawable.Drawable {
    val bmp = android.graphics.Bitmap.createBitmap(44, 44, android.graphics.Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    val fill = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
    }
    val ring = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF5C518.toInt()
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = 6f
    }
    c.drawCircle(22f, 22f, 15f, fill)
    c.drawCircle(22f, 22f, 15f, ring)
    return android.graphics.drawable.BitmapDrawable(android.content.res.Resources.getSystem(), bmp)
}

/** 📍 on a white disc — map FINISH marker. */
private fun finishPinIcon(): android.graphics.drawable.Drawable {
    val bmp = android.graphics.Bitmap.createBitmap(72, 72, android.graphics.Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    val disc = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
    }
    val emoji = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 40f
        textAlign = android.graphics.Paint.Align.CENTER
    }
    c.drawCircle(36f, 36f, 30f, disc)
    c.drawText("📍", 36f, 36f + 14f, emoji)
    return android.graphics.drawable.BitmapDrawable(android.content.res.Resources.getSystem(), bmp)
}

private fun GpsTrack.geoPoints(): List<GeoPoint> =
    (0 until pts.size / 2).map { i -> GeoPoint(pts[i * 2], pts[i * 2 + 1]) }

/**
 * Route card for a finished session (record detail): amber path line per
 * captured segment, white dot = start, 📍 = finish. Only shown when the
 * workout has GPS tracks saved by the map workout screen.
 */
@Composable
private fun RecMapCard(tracks: List<GpsTrack>) {
    val allPts = tracks.flatMap { it.geoPoints() }
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor()),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🗺 ", fontSize = 14.sp)
                Text("Route", fontWeight = FontWeight.SemiBold, color = txtColor(), modifier = Modifier.weight(1f))
                Text("${allPts.size} GPS points", fontSize = 12.sp, color = mutColor())
            }
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(240.dp)
                    .clip(RoundedCornerShape(12.dp)),
            ) {
                AndroidView(
                    factory = { ctx ->
                        org.osmdroid.views.MapView(ctx).apply {
                            OsmdroidConf.getInstance().load(ctx, ctx.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
                            OsmdroidConf.getInstance().userAgentValue = "SmartwatchApp"
                            setTileSource(TileSourceFactory.MAPNIK)
                            setMultiTouchControls(true)
                            overlays.add(
                                Polyline().apply {
                                    outlinePaint.strokeWidth = 12f
                                    outlinePaint.color = AndroidColor.parseColor("#F5C518")
                                    setPoints(tracks.flatMap { it.geoPoints() })
                                },
                            )
                            allPts.firstOrNull()?.let { p ->
                                overlays.add(
                                    Marker(this).apply {
                                        position = p
                                        setIcon(startDotIcon())
                                        setAnchor(0.5f, 0.5f)
                                        title = "Start"
                                    },
                                )
                            }
                            allPts.lastOrNull()?.let { p ->
                                overlays.add(
                                    Marker(this).apply {
                                        position = p
                                        setIcon(finishPinIcon())
                                        setAnchor(0.5f, 0.85f)
                                        title = "Finish"
                                    },
                                )
                            }
                            if (allPts.isNotEmpty()) {
                                zoomToBoundingBox(org.osmdroid.util.BoundingBox.fromGeoPoints(allPts), false)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "● start · 📍 finish — recorded live from the phone's GPS while the workout map was open.",
                fontSize = 11.5.sp,
                color = mutColor(),
            )
        }
    }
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

        val mapTracks = remember(s.startTs, s.endTs) {
            app.keepFit.tracksFor(s.startTs, s.endTs)
        }
        if (mapTracks.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            RecMapCard(mapTracks)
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
            .background(if (LocalAppDark.current) Color(0xFF0A0A10) else Color(0xFFF0F1F4))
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


// ═══════════════ mockup-fidelity shared visuals (nano-banana light) ═══════════════

private fun amberGrad(): Brush = Brush.linearGradient(listOf(Color(0xFFF7DC74), AccentAmber, Color(0xFFE5A100)))

@Composable
private fun FullBtn(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .padding(horizontal = 14.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(amberGrad())
            .clickable(onClick = onClick)
            .fillMaxWidth()
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = Color(0xFF16161A), fontSize = 15.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun PermSwitch(on: Boolean, onToggle: () -> Unit) {
    Box(
        Modifier
            .width(44.dp).height(26.dp)
            .clip(CircleShape)
            .background(if (on) AccentAmber else Color(0xFFD7D8DE))
            .clickable(onClick = onToggle),
    ) {
        Box(
            Modifier
                .align(if (on) Alignment.CenterEnd else Alignment.CenterStart)
                .padding(3.dp).size(20.dp)
                .clip(CircleShape).background(Color.White),
        )
    }
}

@Composable
private fun PermCard(
    tint: Color,
    icon: @Composable () -> Unit,
    title: String,
    desc: String,
    on: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .shadow(7.dp, RoundedCornerShape(16.dp), clip = false)
            .clip(RoundedCornerShape(16.dp))
            .background(cardColor())
            .border(1.dp, lineColor(), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(tint), contentAlignment = Alignment.Center) { icon() }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = txtColor())
            Spacer(Modifier.height(2.dp))
            Text(desc, fontSize = 11.sp, lineHeight = 15.sp, color = mutColor())
        }
        Spacer(Modifier.width(10.dp))
        PermSwitch(on, onToggle)
    }
}

@Composable
private fun Stage3D(modifier: Modifier = Modifier, children: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .shadow(10.dp, RoundedCornerShape(16.dp), clip = false)
            .clip(RoundedCornerShape(16.dp))
            .background(cardColor())
            .border(1.dp, txtColor().copy(alpha = 0.06f), RoundedCornerShape(16.dp))
            .padding(16.dp),
    ) { children() }
}

@Composable
private fun BtGlyph(c: Color, sz: Dp) = Canvas(Modifier.size(sz)) {
    val u = size.minDimension / 24f
    val p = Path().apply {
        moveTo(7f * u, 7f * u); lineTo(17f * u, 17f * u)
        moveTo(12f * u, 21f * u); lineTo(12f * u, 3f * u); lineTo(17f * u, 7f * u); lineTo(7f * u, 17f * u)
    }
    drawPath(p, c, style = Stroke(2.1f * u, cap = StrokeCap.Round))
}

@Composable
private fun BellGlyph(c: Color, sz: Dp) = Canvas(Modifier.size(sz)) {
    val u = size.minDimension / 24f
    val p = Path().apply {
        moveTo(18f * u, 8f * u)
        cubicTo(18f * u, 4.69f * u, 6f * u, 4.69f * u, 6f * u, 8f * u)
        cubicTo(6f * u, 15f * u, 3f * u, 16f * u, 3f * u, 16f * u)
        lineTo(21f * u, 16f * u)
        cubicTo(39f * u, 16f * u, 18f * u, 15f * u, 18f * u, 8f * u)
        moveTo(10.3f * u, 20f * u)
        cubicTo(11.43f * u, 21.33f * u, 12.57f * u, 21.33f * u, 13.7f * u, 20f * u)
    }
    drawPath(p, c, style = Stroke(2f * u, cap = StrokeCap.Round))
}

@Composable
private fun PhoneGlyph(c: Color, sz: Dp) = Canvas(Modifier.size(sz)) {
    val u = size.minDimension / 24f
    drawArc(
        c, 140f, 260f, false,
        Offset(3f * u, 3f * u), Size(18f * u, 18f * u),
        style = Stroke(4.4f * u, cap = StrokeCap.Round),
    )
}

@Composable
private fun ListGlyph(c: Color, sz: Dp) = Canvas(Modifier.size(sz)) {
    val u = size.minDimension / 24f
    drawRoundRect(c, Offset(4f * u, 5f * u), Size(16f * u, 2.6f * u), CornerRadius(1.3f * u))
    drawRoundRect(c.copy(alpha = 0.72f), Offset(4f * u, 10.7f * u), Size(16f * u, 2.6f * u), CornerRadius(1.3f * u))
    drawRoundRect(c.copy(alpha = 0.5f), Offset(4f * u, 16.4f * u), Size(10f * u, 2.6f * u), CornerRadius(1.3f * u))
}

@Composable
private fun PinGlyph(c: Color, sz: Dp) = Canvas(Modifier.size(sz)) {
    val u = size.minDimension / 24f
    drawCircle(c, radius = 6.5f * u, center = Offset(12f * u, 9.5f * u))
    val p = Path().apply { moveTo(12f * u, 22.5f * u); lineTo(6.4f * u, 13.6f * u); lineTo(17.6f * u, 13.6f * u); close() }
    drawPath(p, c)
}

@Composable
private fun FlameGlyph(c: Color, sz: Dp) = Canvas(Modifier.size(sz)) {
    val u = size.minDimension / 24f
    val p = Path().apply {
        moveTo(12f * u, 2.5f * u)
        cubicTo(13.8f * u, 6f * u, 17.6f * u, 7.4f * u, 17.6f * u, 12f * u)
        cubicTo(17.6f * u, 16.6f * u, 15.1f * u, 20.2f * u, 12f * u, 20.6f * u)
        cubicTo(8.9f * u, 20.2f * u, 6.4f * u, 17f * u, 6.4f * u, 13.5f * u)
        cubicTo(6.4f * u, 10.4f * u, 8.4f * u, 8.4f * u, 9.5f * u, 6.4f * u)
        cubicTo(10.2f * u, 8.2f * u, 11f * u, 8.7f * u, 11.5f * u, 8f * u)
        close()
    }
    drawPath(p, c)
}

@Composable
private fun MoonGlyph(c: Color, bg: Color, sz: Dp) = Canvas(Modifier.size(sz)) {
    val r = size.minDimension / 2f
    drawCircle(c, r)
    drawCircle(bg, r * 0.8f, center = Offset(size.width * 0.64f, size.height * 0.36f))
}

@Composable
private fun PulseGlyph(c: Color, sz: Dp) = Canvas(Modifier.size(sz)) {
    val u = size.minDimension / 24f
    val p = Path().apply {
        moveTo(1f * u, 12f * u); lineTo(5.5f * u, 12f * u); lineTo(8.5f * u, 5.5f * u)
        lineTo(11.5f * u, 17.5f * u); lineTo(14.5f * u, 10.5f * u); lineTo(17f * u, 12f * u); lineTo(23f * u, 12f * u)
    }
    drawPath(p, c, style = Stroke(2f * u, cap = StrokeCap.Round))
}

@Composable
private fun TimerGlyph(c: Color, sz: Dp) = Canvas(Modifier.size(sz)) {
    val u = size.minDimension / 24f
    drawLine(c, Offset(9.5f * u, 2.5f * u), Offset(14.5f * u, 2.5f * u), strokeWidth = 1.8f * u, cap = StrokeCap.Round)
    drawLine(c, Offset(12f * u, 2.5f * u), Offset(12f * u, 5f * u), strokeWidth = 1.8f * u, cap = StrokeCap.Round)
    drawCircle(c, radius = 8.5f * u, center = Offset(12f * u, 13.5f * u))
    drawLine(Color.White, Offset(12f * u, 13.5f * u), Offset(12f * u, 8.5f * u), strokeWidth = 1.7f * u, cap = StrokeCap.Round)
    drawLine(Color.White, Offset(12f * u, 13.5f * u), Offset(15.5f * u, 15f * u), strokeWidth = 1.7f * u, cap = StrokeCap.Round)
}

@Composable
private fun BatteryGlyph(pct: Int, c: Color, w: Dp) = Canvas(Modifier.width(w).height(w * 14f / 30f)) {
    val u = size.width / 30f
    drawRoundRect(c, Offset(1f * u, 1f * u), Size(22f * u, 12f * u), CornerRadius(3.5f * u), style = Stroke(2f * u))
    drawRoundRect(c, Offset(24.5f * u, 4.5f * u), Size(3.5f * u, 5f * u), CornerRadius(1.5f * u))
    val fw = (19f * pct.coerceIn(0, 100) / 100f).coerceAtLeast(1.2f) * u
    drawRoundRect(c, Offset(3.5f * u, 3f * u), Size(fw, 8f * u), CornerRadius(2f * u))
}

@Composable
private fun WatchGlyph(c: Color, h: Dp) = Canvas(Modifier.width(h * 64f / 88f).height(h)) {
    val u = size.width / 64f
    val sw = 2.5f * u
    // top strap
    val top = Path().apply {
        moveTo(18f * u, 20f * u)
        lineTo(18f * u, 9f * u)
        cubicTo(18f * u, 5.67f * u, 19.67f * u, 4f * u, 23f * u, 4f * u)
        lineTo(41f * u, 4f * u)
        cubicTo(44.33f * u, 4f * u, 46f * u, 7.33f * u, 46f * u, 9f * u)
        lineTo(46f * u, 20f * u)
    }
    drawPath(top, c, style = Stroke(sw, cap = StrokeCap.Round))
    // bottom strap
    val bot = Path().apply {
        moveTo(18f * u, 66f * u)
        lineTo(18f * u, 79f * u)
        cubicTo(18f * u, 82.33f * u, 19.67f * u, 84f * u, 23f * u, 84f * u)
        lineTo(41f * u, 84f * u)
        cubicTo(44.33f * u, 84f * u, 46f * u, 80.67f * u, 46f * u, 79f * u)
        lineTo(46f * u, 66f * u)
    }
    drawPath(bot, c, style = Stroke(sw, cap = StrokeCap.Round))
    // body + inner screen
    drawRoundRect(c, Offset(7f * u, 20f * u), Size(50f * u, 46f * u), CornerRadius(13f * u), style = Stroke(sw))
    drawRoundRect(c, Offset(14.5f * u, 27.5f * u), Size(35f * u, 31f * u), CornerRadius(8f * u), style = Stroke(sw))
}

private val ECG0_PTS = listOf(
    0f to 42f, 44f to 42f, 50f to 17f, 57f to 67f, 63f to 36f, 68f to 42f, 112f to 42f, 118f to 15f,
    125f to 69f, 131f to 36f, 136f to 42f, 186f to 42f, 192f to 19f, 199f to 65f, 205f to 36f, 210f to 42f,
    262f to 42f, 268f to 15f, 275f to 67f, 281f to 36f, 286f to 42f, 340f to 42f,
)
private val ECG1_PTS = listOf(
    0f to 52f, 36f to 52f, 43f to 18f, 51f to 86f, 58f to 44f, 64f to 52f, 104f to 52f, 111f to 16f,
    119f to 88f, 126f to 44f, 132f to 52f, 176f to 52f, 183f to 22f, 191f to 82f, 198f to 44f, 204f to 52f,
    248f to 52f, 255f to 16f, 263f to 86f, 270f to 44f, 276f to 52f, 340f to 52f,
)
private val HRSPARK_PTS = listOf(
    0f to 25f, 16f to 25f, 19f to 11f, 23f to 39f, 26f to 22f, 28f to 26f, 50f to 26f, 53f to 14f,
    57f to 38f, 60f to 23f, 62f to 27f, 88f to 27f, 91f to 13f, 95f to 40f, 98f to 24f, 100f to 28f,
    124f to 28f, 127f to 17f, 131f to 39f, 134f to 25f, 136f to 29f, 160f to 29f,
)

@Composable
private fun EcgLine(
    pts: List<Pair<Float, Float>>,
    vbW: Float,
    vbH: Float,
    color: Color,
    strokeW: Dp,
    baselineAt: Float?,
    modifier: Modifier = Modifier,
    gradient: Brush? = null,
) = Canvas(modifier) {
    val sx = size.width / vbW
    val sy = size.height / vbH
    if (baselineAt != null) {
        drawLine(color.copy(alpha = 0.12f), Offset(0f, baselineAt * sy), Offset(size.width, baselineAt * sy), strokeWidth = 1.dp.toPx())
    }
    val p = Path().apply { pts.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x * sx, y * sy) else lineTo(x * sx, y * sy) } }
    val style = Stroke(strokeW.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    if (gradient != null) drawPath(p, gradient, style = style) else drawPath(p, color, style = style)
}

@Composable
private fun DonutRing(
    p: Float?,
    segs: List<Pair<Float, Float>>? = null,
    sz: Dp = 118.dp,
    stroke: Dp = 13.dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit = {},
) {
    val trackC = mutColor().copy(alpha = 0.22f)
    Box(modifier.size(sz), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(sz)) {
            val sw = stroke.toPx()
            val inset = sw / 2f
            val arcSize = Size(size.width - sw, size.height - sw)
            val tl = Offset(inset, inset)
            drawArc(trackC, 0f, 360f, false, tl, arcSize, style = Stroke(sw))
            val prog = p ?: return@Canvas
            if (prog <= 0f) return@Canvas
            val k = prog / 100f
            if (segs != null) {
                val cols = listOf(Color(0xFFF5C518), Color(0xFF22C55E), Color(0xFF3B82F6), Color(0xFF8B5CF6))
                segs.forEachIndexed { i, (a, b) ->
                    drawArc(cols[i % cols.size], -90f + 360f * k * a, 360f * k * (b - a), false, tl, arcSize, style = Stroke(sw))
                }
            } else {
                drawArc(
                    Brush.sweepGradient(listOf(AccentAmber, AccentOrange)),
                    -90f, 360f * k, false, tl, arcSize,
                    style = Stroke(sw, cap = StrokeCap.Butt),
                )
            }
        }
        content()
    }
}

@Composable
private fun SegBar(segs: List<Pair<Float, Color>>, h: Dp, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(h), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        segs.forEach { (w, c) ->
            if (w > 0f) Box(Modifier.weight(w).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(c))
        }
    }
}

@Composable
private fun Spo2Gauge(value: Float?, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val k = size.width / 200f
        val cx = 100f * k; val cy = 100f * k; val r = 82f * k; val sw = 13f * k
        fun ang(pct: Float) = 180f + 1.8f * pct
        fun zone(c: Color, a: Float, b: Float) =
            drawArc(c, ang(a), 1.8f * (b - a), false, Offset(cx - r, cy - r), Size(2f * r, 2f * r), style = Stroke(sw, cap = StrokeCap.Round))
        zone(Color(0xFFE93F3F), 0f, 31.2f)
        zone(Color(0xFFEDB731), 38.9f, 64.4f)
        zone(Color(0xFF31A95F), 71.1f, 100f)
        val v = value
        if (v != null) {
            val a = ang(v.coerceIn(0f, 100f)) * PI.toFloat() / 180f
            val tip = Offset(cx + r * cos(a), cy + r * sin(a))
            drawLine(Color(0xFF1E8A5A), Offset(cx, cy), tip, strokeWidth = 3.5f * k, cap = StrokeCap.Round)
            drawCircle(Color(0xFF34A35F), radius = 8f * k, center = tip)
            drawCircle(Color.White, radius = 8f * k, center = tip, style = Stroke(3f * k))
        }
    }
}

@Composable
private fun WatchStatBox(icon: @Composable () -> Unit, v: String, l: String, tint: Color, bg: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(bg), contentAlignment = Alignment.Center) { icon() }
        Spacer(Modifier.width(8.dp))
        Column {
            Text(v, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 16.sp, color = txtColor())
            Text(l, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = mutColor())
        }
    }
}

// ───────────────────────── HOME ─────────────────────────

/**
 * Live watch-workout banner — reads KeepFitClient.sportLive (0x29 stream,
 * ~1 frame/s while a sport is open on the watch). Visible while frames are
 * fresh; the client's housekeeping flips ended=true ~8 s after the stream
 * stops, which hides it. Label via sportLabel() — GB low-nibble enum
 * (1=WALKING verified: this watch streamed type=1 for a walk).
 */
@Composable
private fun WorkoutLiveBanner(app: SmartwatchApp, onOpenMap: () -> Unit) {
    val sl = app.keepFit.sportLive.collectAsState().value
    if (sl == null || sl.ended || System.currentTimeMillis() - sl.lastAt > 12_000L) return
    val (wName, wEmoji) = sportLabel(sl.type)
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = AccentAmber.copy(alpha = 0.12f)),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).clickable { onOpenMap() },
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(wEmoji, fontSize = 22.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "$wName in progress",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = txtColor(),
                )
                Text(
                    "%,d steps · %,d kcal".format(sl.steps.toLong(), sl.kcal.toLong()),
                    fontSize = 13.sp,
                    color = mutColor(),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(AccentAmber, CircleShape))
                Spacer(Modifier.width(6.dp))
                Text("›", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = AccentAmber)
            }
        }
    }
    Spacer(Modifier.height(10.dp))
}

/**
 * Live workout map — opened by tapping the workout banner. Gates on location
 * (runtime permission + phone location services): if either is off, a popup
 * offers a jump straight to the phone's Location settings page. Records a GPS
 * track (≥2 m apart, ≥2 s apart) and draws it as an amber OSM polyline; stats
 * come from the watch's live 0x29 stream. Track is screen-scoped for now —
 * stitching it onto the pulled sport record is the next stage.
 */
@Composable
private fun MapWorkoutScreen(app: SmartwatchApp, onBack: () -> Unit) {
    val context = LocalContext.current
    val lm = remember {
        context.getSystemService(android.content.Context.LOCATION_SERVICE) as LocationManager
    }
    fun locReady(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED &&
            (lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER))

    var locationOk by remember { mutableStateOf(locReady()) }
    var showGate by remember { mutableStateOf(false) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        locationOk = locReady()
        showGate = !locationOk
    }
    // Re-check on return from the system permission dialog / phone Settings.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                locationOk = locReady()
                if (locationOk) showGate = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            permLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        } else if (!locationOk) {
            showGate = true // permission fine, but phone location services off
        }
    }

    var track by remember { mutableStateOf<List<Pair<GeoPoint, Long>>>(emptyList()) }
    var distM by remember { mutableStateOf(0f) }
    DisposableEffect(locationOk) {
        val listener = LocationListener { loc ->
            val gp = GeoPoint(loc.latitude, loc.longitude)
            val last = track.lastOrNull()
            if (last == null) {
                track = listOf(gp to System.currentTimeMillis())
            } else {
                val gap = FloatArray(1)
                android.location.Location.distanceBetween(
                    last.first.latitude, last.first.longitude, gp.latitude, gp.longitude, gap,
                )
                if (gap[0] >= 2f) {
                    track = track + (gp to System.currentTimeMillis())
                    distM += gap[0]
                }
            }
        }
        if (locationOk) {
            try {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2000L, 2f, listener)
            } catch (_: SecurityException) {
            }
        }
        onDispose {
            try {
                lm.removeUpdates(listener)
            } catch (_: SecurityException) {
            }
        }
    }

    val poly = remember {
        Polyline().apply {
            outlinePaint.strokeWidth = 14f
            outlinePaint.color = AndroidColor.parseColor("#F5C518")
        }
    }
    val mapView = remember {
        OsmdroidConf.getInstance().load(context, context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
        OsmdroidConf.getInstance().userAgentValue = "SmartwatchApp"
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(17.5)
            overlays.add(poly)
        }
    }
    LaunchedEffect(track) {
        poly.setPoints(track.map { it.first })
        if (track.isNotEmpty()) mapView.controller.setCenter(track.last().first)
        mapView.invalidate()
    }
    // Persist the segment when the screen is left (record detail reads it later).
    DisposableEffect(Unit) {
        onDispose {
            if (track.size >= 2) {
                app.keepFit.saveTrack(
                    track.first().second,
                    track.last().second,
                    track.flatMap { listOf(it.first.latitude, it.first.longitude) },
                )
            }
        }
    }

    val sl = app.keepFit.sportLive.collectAsState().value
    val live = sl != null && !sl.ended
    val (wName, wEmoji) = sportLabel(sl?.type ?: 1)

    Box(Modifier.fillMaxSize()) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())

        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(card2Color())
                        .clickable { onBack() },
                    contentAlignment = Alignment.Center,
                ) { Text("‹", fontSize = 22.sp, color = txtColor()) }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (live) "$wEmoji $wName workout" else "Workout map",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = txtColor(),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (live) {
                            Box(Modifier.size(8.dp).background(AccentAmber, CircleShape))
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            if (live) "Live from watch" else "Watch stream idle",
                            fontSize = 12.sp,
                            color = mutColor(),
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MapStat("👣", "${sl?.steps ?: 0} steps")
                MapStat("🔥", "${sl?.kcal ?: 0} kcal")
                MapStat("📍", "%.2f km".format(distM / 1000f))
            }
        }

        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = cardColor()),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(14.dp),
        ) {
            Column(Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("🗺 ", fontSize = 14.sp)
                    Text(
                        "GPS track",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = txtColor(),
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        if (track.isEmpty()) "waiting for signal…" else "${track.size} points",
                        fontSize = 12.sp,
                        color = mutColor(),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "%.2f km".format(distM / 1000f),
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = txtColor(),
                )
                Text(
                    "Route draws live while location is on.",
                    fontSize = 11.5.sp,
                    color = mutColor(),
                )
            }
        }
    }

    if (showGate) {
        AlertDialog(
            onDismissRequest = { showGate = false },
            containerColor = cardColor(),
            title = {
                Text(
                    "Location is off",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = txtColor(),
                )
            },
            text = {
                Text(
                    "The workout map needs location to draw your route. Turn it on in the phone's Location settings.",
                    fontSize = 13.5.sp,
                    color = mutColor(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showGate = false
                    try {
                        context.startActivity(Intent(AndroidSettings.ACTION_LOCATION_SOURCE_SETTINGS))
                    } catch (_: Throwable) {
                    }
                }) {
                    Text("Open settings", color = AccentAmber, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showGate = false }) {
                    Text("Cancel", color = mutColor())
                }
            },
        )
    }
}

@Composable
private fun MapStat(glyph: String, value: String) {
    Row(
        Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(card2Color())
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(glyph, fontSize = 12.sp)
        Spacer(Modifier.width(5.dp))
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = txtColor())
    }
}

@Composable
private fun HomeScreen(app: SmartwatchApp, empty: Boolean, onGo: (String) -> Unit, onOpenMap: () -> Unit) {
    val state by app.keepFit.state.collectAsState()
    val batt by app.keepFit.battery.collectAsState()
    val addr by app.settings.watchAddr.collectAsState()
    val name by app.settings.watchName.collectAsState()
    val context = LocalContext.current
    val connected = !addr.isNullOrBlank() && state == LinkState.READY
    val stepsToday by app.keepFit.stepsToday.collectAsState()
    val dist by app.keepFit.distanceM.collectAsState()
    val kcal by app.keepFit.kcalToday.collectAsState()
    val week by app.keepFit.stepsWeek.collectAsState()
    val hrHist by app.keepFit.hrHistory.collectAsState()
    val deep by app.keepFit.sleepDeep.collectAsState()
    val light by app.keepFit.sleepLight.collectAsState()
    val awake by app.keepFit.sleepAwake.collectAsState()
    val goal by app.settings.goal.collectAsState()

    var recon by remember { mutableStateOf(false) }
    LaunchedEffect(recon) {
        if (recon) { delay(6000); recon = false }
    }
    fun doReconnect() {
        val a = app.settings.watchAddr.value
        if (a.isNullOrBlank()) {
            Toast.makeText(context, "No watch paired", Toast.LENGTH_SHORT).show()
        } else if (state == LinkState.DISCONNECTED) {
            app.keepFit.connect(a)
            Toast.makeText(context, "Connecting…", Toast.LENGTH_SHORT).show()
        } else {
            app.keepFit.refreshStatus()
            Toast.makeText(context, "Refreshing status…", Toast.LENGTH_SHORT).show()
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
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
                if (empty || addr.isNullOrBlank()) "No device" else (name ?: "Aolon GTR Mini"),
                fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = txtColor(),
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

        WorkoutLiveBanner(app, onOpenMap)

        SectionTitle("My Device")
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = cardColor()),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .clickable { onGo(if (empty || addr.isNullOrBlank()) "add" else "device") },
        ) {
            if (empty || addr.isNullOrBlank()) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    WatchGlyph(Color(0xFFD7D9DE), 88.dp)
                    Spacer(Modifier.height(8.dp))
                    Text("No smartwatch paired", fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = txtColor())
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Make sure the watch is powered on and nearby,\nthen tap Scan to find it.",
                        fontSize = 12.sp, color = mutColor(), textAlign = TextAlign.Center, lineHeight = 17.sp,
                    )
                    Spacer(Modifier.height(18.dp))
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(amberGrad())
                            .clickable { onGo("add") }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                    ) { Text("◉ Scan for watch", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF16161A)) }
                }
            } else {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .pointerInput(connected) {
                            detectTapGestures(
                                onTap = { if (recon) recon = false },
                                onLongPress = { recon = true },
                            )
                        },
                ) {
                    if (recon) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(13.dp))
                                .background(Brush.linearGradient(listOf(Color(0xFFFFDD66), AccentAmber, Color(0xFFE5A100))))
                                .clickable { recon = false; doReconnect() }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("⟳  Reconnect", fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF141414))
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val thumb = runCatching {
                            androidx.compose.ui.res.painterResource(com.smartwatch.app.R.drawable.watch_thumb)
                        }.getOrNull()
                        if (thumb != null) {
                            androidx.compose.foundation.Image(
                                painter = thumb,
                                contentDescription = "watch",
                                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                                modifier = Modifier
                                    .size(104.dp)
                                    .shadow(16.dp, RoundedCornerShape(26.dp), clip = false),
                            )
                        } else {
                            Text("⌚", fontSize = 44.sp)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(name ?: "Aolon GTR Mini", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = txtColor())
                            Spacer(Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(8.dp).background(if (connected) AccentGreen else AccentOrange, CircleShape))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (connected) "Connected" else state.name,
                                    fontSize = 12.sp,
                                    color = if (connected) AccentGreen else AccentOrange,
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            val pct = batt
                            val battColor = when {
                                pct == null -> mutColor()
                                pct >= 60 -> Color(0xFF22C55E)
                                pct >= 30 -> Color(0xFFF5C518)
                                else -> Color(0xFFFF3B30)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                BatteryGlyph(pct ?: 0, battColor, 27.dp)
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    pct?.let { "$it%" } ?: "—",
                                    fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = battColor,
                                )
                                Spacer(Modifier.width(7.dp))
                                Text("Battery", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = mutColor())
                            }
                            Spacer(Modifier.height(10.dp))
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .border(1.5.dp, lineColor(), RoundedCornerShape(999.dp))
                                    .background(card2Color())
                                    .clickable {
                                        if (connected) {
                                            val offMs = java.util.TimeZone.getDefault().getOffset(System.currentTimeMillis())
                                            app.keepFit.sendAsync(Packets.timeSync(System.currentTimeMillis() / 1000, offMs))
                                            Toast.makeText(context, "Time synced → watch", Toast.LENGTH_SHORT).show()
                                        } else {
                                            Toast.makeText(context, "Not connected — pair your watch first", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                            ) {
                                Text("⟳ Sync now", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = txtColor())
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // ── column 1: Today + Weekly ──
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = cardColor()),
                    modifier = Modifier.fillMaxWidth().clickable { onGo("data") },
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Today's Activity", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = txtColor())
                        Spacer(Modifier.height(12.dp))
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            DonutRing(
                                p = if (goal > 0 && stepsToday != null) stepsToday!! * 100f / goal else null,
                                segs = listOf(0f to 0.31f, 0.325f to 0.52f, 0.535f to 0.79f, 0.805f to 0.99f),
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("👟", fontSize = 17.sp)
                                    Text(stepsToday?.let { "%,d".format(it.toLong()) } ?: "—", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = txtColor())
                                    Text(if (goal > 0) "/%,d".format(goal.toLong()) else "", fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = mutColor())
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(
                            Modifier.fillMaxWidth().padding(top = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                PinGlyph(Color(0xFF2BA7E8), 16.dp)
                                Spacer(Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        dist?.let { "%.1f".format(it / 1000f) } ?: "—",
                                        fontSize = 14.5.sp, fontWeight = FontWeight.ExtraBold, color = txtColor(),
                                    )
                                    Spacer(Modifier.width(2.dp))
                                    Text("km", fontSize = 9.5.sp, color = mutColor(), modifier = Modifier.padding(bottom = 1.dp))
                                }
                            }
                            Box(
                                Modifier
                                    .width(1.dp)
                                    .height(38.dp)
                                    .background(lineColor()),
                            )
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                FlameGlyph(Color(0xFFF4514C), 16.dp)
                                Spacer(Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        kcal?.toString() ?: "—",
                                        fontSize = 14.5.sp, fontWeight = FontWeight.ExtraBold, color = txtColor(),
                                    )
                                    Spacer(Modifier.width(2.dp))
                                    Text("kcal", fontSize = 9.5.sp, color = mutColor(), modifier = Modifier.padding(bottom = 1.dp))
                                }
                            }
                        }
                    }
                }

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = cardColor()),
                    modifier = Modifier.fillMaxWidth().clickable { onGo("data") },
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Weekly Activity", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = txtColor())
                        Spacer(Modifier.height(10.dp))
                        val disp = week.reversed()
                        val maxV = (disp.maxOrNull() ?: 0).coerceAtLeast(1)
                        Row(Modifier.fillMaxWidth().height(104.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            disp.forEachIndexed { i, v ->
                                Column(Modifier.weight(1f).fillMaxHeight()) {
                                    Box(
                                        Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(999.dp)).background(card2Color()),
                                    ) {
                                        Box(
                                            Modifier
                                                .align(Alignment.BottomCenter)
                                                .fillMaxWidth()
                                                .fillMaxHeight(v.toFloat() / maxV)
                                                .background(txtColor().copy(alpha = 0.9f), RoundedCornerShape(999.dp)),
                                        )
                                    }
                                    Text(
                                        WEEK_DAYS.getOrElse(i) { "" },
                                        fontSize = 10.sp, fontWeight = FontWeight.Bold, color = mutColor(),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth().padding(top = 5.dp),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(9.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                "%,d".format(week.sum().toLong()),
                                fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = txtColor(),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text("steps", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = mutColor(), modifier = Modifier.padding(bottom = 2.dp))
                        }
                    }
                }
            }

            // ── column 2: Heart Rate + Sleep Quality ──
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = cardColor()),
                    modifier = Modifier.fillMaxWidth().clickable { onGo("heart") },
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Heart Rate", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = txtColor())
                        Spacer(Modifier.height(9.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                hrHist.lastOrNull()?.second?.toString() ?: "—",
                                fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = txtColor(),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text("bpm", fontSize = 13.sp, color = mutColor(), modifier = Modifier.padding(bottom = 3.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                        EcgLine(
                            HRSPARK_PTS, 160f, 42f,
                            color = txtColor(), strokeW = 2.3.dp, baselineAt = null,
                            modifier = Modifier.fillMaxWidth().height(42.dp),
                            gradient = Brush.horizontalGradient(listOf(Color(0xFFFF3B30), Color(0xFFFF9F0A), Color(0xFF22C55E))),
                        )
                        Spacer(Modifier.height(7.dp))
                        val hv = hrHist.map { it.second }
                        Text(
                            if (hv.isEmpty()) "— · — · —"
                            else "Avg ${hv.average().toInt()} · Max ${hv.max()} · Min ${hv.min()}",
                            fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = mutColor(),
                        )
                    }
                }

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = cardColor()),
                    modifier = Modifier.fillMaxWidth().clickable { onGo("sleep") },
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Sleep Quality", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = txtColor())
                        Spacer(Modifier.height(9.dp))
                        val totalMin = deep + light + awake
                        if (totalMin > 0) {
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text("%d".format(totalMin / 60), fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = txtColor())
                                Text("h", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = mutColor(), modifier = Modifier.padding(bottom = 3.dp))
                                Spacer(Modifier.width(1.dp))
                                Text("%d".format(totalMin % 60), fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = txtColor())
                                Text("m", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = mutColor(), modifier = Modifier.padding(bottom = 3.dp))
                            }
                            Spacer(Modifier.height(11.dp))
                            SegBar(
                                listOf(
                                    deep.toFloat().coerceAtLeast(1f) to Color(0xFF7C3AED),
                                    light.toFloat().coerceAtLeast(1f) to Color(0xFFA78BFA),
                                    awake.toFloat() to mutColor().copy(alpha = 0.25f),
                                ),
                                16.dp,
                            )
                            Spacer(Modifier.height(9.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(8.dp).background(Color(0xFF7C3AED), CircleShape))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Deep sleep", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = mutColor())
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(8.dp).background(Color(0xFFA78BFA), CircleShape))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Light sleep", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = mutColor())
                                }
                            }
                        } else {
                            Text("—", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = txtColor())
                            Spacer(Modifier.height(6.dp))
                            Text("No sleep data yet", fontSize = 11.sp, color = mutColor())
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
    onOpenMap: () -> Unit,
) {
    var pendingDelete by remember { mutableStateOf<SportSession?>(null) }
    val stepsWeek = app.keepFit.stepsWeek.collectAsState().value
    val stepsToday = app.keepFit.stepsToday.collectAsState().value
    val weekSum = stepsWeek.sum().takeIf { stepsWeek.any { it > 0 } }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        AppHeader("Sport", end = "🎯")

        WorkoutLiveBanner(app, onOpenMap)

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
        var recPeriod by remember { mutableStateOf(0) } // 0=week, 1=month, 2=year
        val rangePulling = app.keepFit.sportRangePulling.collectAsState().value
        LaunchedEffect(recPeriod) {
            val target = when (recPeriod) { 1 -> 30; 2 -> 366; else -> 7 }
            app.keepFit.ensureSportRange(target)
        }
        if (sportHist.isNotEmpty()) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = cardColor()),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            ) {
                Column(Modifier.padding(16.dp)) {
                    val sessions = remember(sportHist, recPeriod) {
                        val nowS = System.currentTimeMillis() / 1000L
                        val cutoff = nowS - when (recPeriod) {
                            1 -> 30L * 86400L
                            2 -> 366L * 86400L
                            else -> 7L * 86400L
                        }
                        val cap = when (recPeriod) { 1 -> 40; 2 -> 100; else -> 6 }
                        aggregateSportSessions(sportHist, app.keepFit.hrHistory.value, emptyList())
                            .filter { it.startTs >= cutoff }
                            .takeLast(cap)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("🏃 ", fontSize = 14.sp)
                        Text("Records", fontWeight = FontWeight.SemiBold, color = txtColor(), modifier = Modifier.weight(1f))
                        Text("${sessions.size} sessions", fontSize = 12.sp, color = mutColor())
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf("Week", "Month", "Year").forEachIndexed { i, label ->
                            val active = recPeriod == i
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(if (active) AccentAmber else card2Color())
                                    .clickable { recPeriod = i }
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    label,
                                    fontSize = 12.sp,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (active) Color(0xFF16161A) else mutColor(),
                                )
                            }
                        }
                        if (rangePulling) {
                            Spacer(Modifier.weight(1f))
                            CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = AccentAmber)
                        }
                    }
                    if (rangePulling) {
                        Spacer(Modifier.height(6.dp))
                        Text("Loading older records…", fontSize = 11.5.sp, color = mutColor())
                    }
                    Spacer(Modifier.height(10.dp))
                    if (sessions.isEmpty()) {
                        Text(
                            if (recPeriod == 0) "No sessions yet — start a workout on the watch, then sync."
                            else "No records in this period.",
                            fontSize = 12.5.sp,
                            color = mutColor(),
                        )
                    } else {
                        sessions.reversed().forEach { s ->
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
                                    Text(
                                        sName + (if (app.keepFit.tracksFor(s.startTs, s.endTs).isNotEmpty()) " 🗺" else ""),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = txtColor(),
                                    )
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
                                Spacer(Modifier.width(4.dp))
                                Box(
                                    Modifier
                                        .clip(CircleShape)
                                        .clickable { pendingDelete = s }
                                        .padding(6.dp),
                                    contentAlignment = Alignment.Center,
                                ) { Text("🗑", fontSize = 14.sp) }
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

    pendingDelete?.let { s ->
        val (dName, _) = sportLabel(s.type)
        val dTime = java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.US)
            .format(java.util.Date(s.startTs * 1000))
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = cardColor(),
            title = {
                Text(
                    "Delete this record?",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = txtColor(),
                )
            },
            text = {
                Text(
                    "$dName · $dTime\nThis can't be undone.",
                    fontSize = 13.5.sp,
                    color = mutColor(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    app.keepFit.deleteSportSession(s.startTs, s.endTs, s.type)
                    pendingDelete = null
                }) {
                    Text("Delete", color = Color(0xFFEF4444), fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel", color = mutColor())
                }
            },
        )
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
    val shakePhoto by app.settings.shakePhoto.collectAsState()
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
            RowItem("✋", Color(0xFF22D3EE), "Lift to wake screen", onClick = { onGo("raise") })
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
            RowItem("🌙", AccentViolet, "Do Not Disturb", onClick = { onGo("dnd") })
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
                    app.settings.setShakePhoto(v)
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

/**
 * Read-modify-write the shared device-info2 (0x1B) state and push it.
 * JYouPro setDeviceInfo2 carries EVERY field in one packet — sending a
 * partial set (as each screen used to) silently resets the others, e.g.
 * changing the light degree used to switch DND back off.
 */
private fun pushDev2(app: SmartwatchApp, mutate: (Dev2Cfg) -> Dev2Cfg) {
    val cfg = mutate(app.settings.getDev2())
    app.settings.setDev2(cfg)
    app.keepFit.sendAsync(
        Packets.raiseWake(
            lift = cfg.b1,
            vibrate = cfg.b2,
            dnd = cfg.dnd,
            dndStartH = cfg.dsh,
            dndStartM = cfg.dsm,
            dndEndH = cfg.deh,
            dndEndM = cfg.dem,
            callNotMuted = cfg.b10,
            shortVib = cfg.b11,
            wearMode = cfg.wearMode,
            lightDegree = cfg.lightLevel,
        ),
    )
}

// ───────────────────────── DO NOT DISTURB ─────────────────────────

@Composable
private fun DndScreen(app: SmartwatchApp, onBack: () -> Unit) {
    var cfg by remember { mutableStateOf(app.settings.getDev2()) }

    fun push(mutate: (Dev2Cfg) -> Dev2Cfg) {
        pushDev2(app, mutate)
        cfg = app.settings.getDev2()
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        AppHeader("Do Not Disturb", onBack = onBack)
        ListCard {
            RowItem("🌙", AccentViolet, "Do Not Disturb", end = {
                AppSwitch(cfg.dnd) { v -> push { it.copy(dnd = v) } }
            })
        }
        if (cfg.dnd) {
            SectionTitle("Quiet hours")
            ListCard {
                Text(
                    "Start",
                    color = mutColor(), fontSize = 13.sp,
                    modifier = Modifier.padding(start = 14.dp, top = 10.dp),
                )
                TimeStepper(
                    hour = cfg.dsh,
                    minute = cfg.dsm,
                    onHour = { h -> push { it.copy(dsh = h) } },
                    onMinute = { m -> push { it.copy(dsm = m) } },
                )
                Box(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp)
                        .height(1.dp).background(card2Color()),
                )
                Text(
                    "End",
                    color = mutColor(), fontSize = 13.sp,
                    modifier = Modifier.padding(start = 14.dp, top = 10.dp),
                )
                TimeStepper(
                    hour = cfg.deh,
                    minute = cfg.dem,
                    onHour = { h -> push { it.copy(deh = h) } },
                    onMinute = { m -> push { it.copy(dem = m) } },
                )
            }
            SectionTitle("During quiet hours")
            ListCard {
                RowItem("📳", AccentBlue, "Vibrate anyway", end = {
                    AppSwitch(cfg.b2) { v -> push { it.copy(b2 = v) } }
                })
                RowItem("💡", AccentOrange, "Light up screen anyway", end = {
                    AppSwitch(cfg.b1) { v -> push { it.copy(b1 = v) } }
                })
            }
            Text(
                "While quiet hours are on the watch stays silent: message pushes " +
                    "from the phone are held back (no vibrate, no screen light), and " +
                    "the watch holds its own alerts — drink-water, medicine and " +
                    "sedentary reminders, alarms — until the window ends.",
                color = mutColor(),
                fontSize = 12.sp,
                lineHeight = 17.sp,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ───────────────────────── RAISE ─────────────────────────

@Composable
private fun RaiseScreen(onBack: () -> Unit) {
    val appCtx = LocalContext.current.applicationContext as SmartwatchApp
    val startCfg = appCtx.settings.getDev2()
    var lift by remember { mutableStateOf(startCfg.b1) }
    var sens by remember { mutableIntStateOf(startCfg.lightLevel) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        AppHeader("Lift to wake screen", onBack = onBack)
        ListCard {
            RowItem("✋", Color(0xFF22D3EE), "Lift wrist to wake screen", end = {
                AppSwitch(lift) { v ->
                    lift = v
                    pushDev2(appCtx) { it.copy(b1 = v) }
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
                            pushDev2(appCtx) { it.copy(lightLevel = n) }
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
    /** Sun..Sat repeat mask — index0 = Sunday, mirrors wire bytes 5..11. */
    val days: List<Boolean> = List(7) { true },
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
                        days = o.optJSONArray("days")?.let { arr ->
                            (0 until 7).map { i -> arr.optBoolean(i, true) }
                        } ?: List(7) { true },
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
                put(
                    "days",
                    org.json.JSONArray().apply {
                        val d = if (a.days.size == 7) a.days else List(7) { true }
                        d.forEach { put(it) }
                    },
                )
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
    // Vertical time wheel — hidden until "+" (new, target = -1) or a tapped time (edit).
    var wheelTarget by remember { mutableStateOf<Int?>(null) }
    var wheelHour by remember { mutableStateOf(8) }
    var wheelMinute by remember { mutableStateOf(0) }
    var pendingDelete by remember { mutableStateOf<Int?>(null) }

    fun persist() {
        app.settings.setAlarmsJson(saveAlarms(alarms))
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(36.dp).clip(CircleShape).clickable { onBack() },
                contentAlignment = Alignment.Center,
            ) { Text("‹", fontSize = 22.sp, color = txtColor()) }
            Spacer(Modifier.width(8.dp))
            Text(
                "Alarms", fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                color = txtColor(), modifier = Modifier.weight(1f),
            )
            Box(
                Modifier.size(34.dp).shadow(3.dp, CircleShape, clip = true)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(Color(0xFFFFD466), AccentAmber)))
                    .clickable {
                        if (alarms.size >= 5) {
                            Toast.makeText(context, "Watch stores 5 alarms max", Toast.LENGTH_SHORT).show()
                        } else {
                            val now = java.util.Calendar.getInstance()
                            wheelHour = now.get(java.util.Calendar.HOUR_OF_DAY)
                            wheelMinute = now.get(java.util.Calendar.MINUTE)
                            wheelTarget = -1
                        }
                    },
                contentAlignment = Alignment.Center,
            ) { Text("+", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFF16161A)) }
        }
        // iOS-style vertical wheel — only visible while adding or editing
        if (wheelTarget != null) {
            key(wheelTarget) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = cardColor()),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                ) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.weight(1f)) {
                                TimeWheel(count = 24, selected = wheelHour, onSelect = { wheelHour = it })
                            }
                            Text(":", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = txtColor())
                            Box(Modifier.weight(1f)) {
                                TimeWheel(count = 60, selected = wheelMinute, onSelect = { wheelMinute = it })
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                                    .background(card2Color()).clickable { wheelTarget = null }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) { Text("Cancel", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = txtColor()) }
                            Box(
                                Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                                    .background(AccentAmber).clickable {
                                        if (wheelTarget == -1) {
                                            if (alarms.size < 5) {
                                                val nextId = (alarms.maxOfOrNull { it.id } ?: 0) + 1
                                                alarms = alarms +
                                                    AlarmCfg(nextId, true, wheelHour, wheelMinute, "Alarm $nextId")
                                                persist()
                                            }
                                        } else {
                                            val i = wheelTarget!!
                                            alarms = alarms.toMutableList().also {
                                                it[i] = it[i].copy(hour = wheelHour, minute = wheelMinute)
                                            }
                                            persist()
                                        }
                                        wheelTarget = null
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    if (wheelTarget == -1) "Add" else "Save",
                                    fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF16161A),
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }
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
                    Column(
                        Modifier.weight(1f).clickable {
                            wheelHour = a.hour
                            wheelMinute = a.minute
                            wheelTarget = idx
                        },
                    ) {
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
                            if (alarms.size > 1) pendingDelete = idx
                        },
                        contentAlignment = Alignment.Center,
                    ) { Text("🗑", fontSize = 12.sp) }
                }
                // Day chooser — same idea as the watch's own alarm editor
                // (time → days). Wire bytes 5..11 = Sun..Sat.
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    val dayLabels = listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa")
                    val curDays = if (a.days.size == 7) a.days else List(7) { true }
                    for (d in 0..6) {
                        val on = curDays[d]
                        Box(
                            Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .shadow(if (on) 4.dp else 1.dp, CircleShape, clip = true)
                                .clip(CircleShape)
                                .background(
                                    if (on) {
                                        Brush.verticalGradient(listOf(Color(0xFFFFE08A), AccentAmber))
                                    } else {
                                        Brush.verticalGradient(
                                            listOf(card2Color(), card2Color().copy(alpha = 0.75f)),
                                        )
                                    },
                                )
                                .border(1.dp, if (on) Color(0xFFFFF3C4) else lineColor(), CircleShape)
                                .clickable {
                                    alarms = alarms.toMutableList().also { list ->
                                        val cd = if (list[idx].days.size == 7) list[idx].days else List(7) { true }
                                        list[idx] = list[idx].copy(
                                            days = cd.toMutableList().also { it[d] = !it[d] },
                                        )
                                    }
                                    persist()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                dayLabels[d],
                                fontSize = 10.5.sp,
                                fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                                color = if (on) Color(0xFF16161A) else txtColor(),
                            )
                        }
                    }
                }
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
            horizontalArrangement = Arrangement.Center,
        ) {
            SyncChip(if (synced) "Synced ✓" else "Sync to watch") {
                scope.launch {
                    // Wait for the link first — syncing right after opening the
                    // app races the reconnect and send() silently no-ops.
                    var waited = 0
                    while (app.keepFit.state.value != LinkState.READY && waited < 12_000) {
                        kotlinx.coroutines.delay(250)
                        waited += 250
                    }
                    if (app.keepFit.state.value != LinkState.READY) {
                        Toast.makeText(
                            context,
                            "Watch not connected — reconnect first",
                            Toast.LENGTH_SHORT,
                        ).show()
                        return@launch
                    }
                    // Vendor JYouPro wire, live-captured byte-for-byte
                    // (18:17 session): 0x0D slot packet
                    // [id, en, hh, mm, Sun..Sat, single, 0…] + 0x1C label
                    // chunks; echo = receipt. The watch fires phone-set
                    // alarms from a hidden bank — its list UI never shows
                    // them (JYouPro behaves the same). single=1 when exactly
                    // one day is selected, matching both vendor saves.
                    alarms.take(5).forEachIndexed { idx, a ->
                        val src = if (a.days.size == 7) a.days else List(7) { true }
                        val days = if (src.any { it }) src else List(7) { true }
                        Packets.alarm(
                            id = idx,
                            hour = a.hour,
                            minute = a.minute,
                            single = days.count { it } == 1,
                            enable = a.enable,
                            days = BooleanArray(7) { days[it] },
                            label = a.label,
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
                        "${alarms.count { it.enable }} alarm(s) sent ✓ — they fire on " +
                            "schedule but the watch list won't show them",
                        Toast.LENGTH_LONG,
                    ).show()
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    pendingDelete?.let { i ->
        val da = alarms.getOrNull(i)
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = cardColor(),
            title = {
                Text(
                    "Delete this alarm?",
                    fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = txtColor(),
                )
            },
            text = {
                Text(
                    (da?.let {
                        val hh = if (it.hour < 10) "0${it.hour}" else "${it.hour}"
                        val mm = if (it.minute < 10) "0${it.minute}" else "${it.minute}"
                        "$hh:$mm · " + (if (it.label.isNotBlank()) it.label else "Alarm ${it.id}")
                    } ?: "Alarm") + "\nThis can't be undone.",
                    fontSize = 13.5.sp, color = mutColor(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (alarms.size > 1) {
                        alarms = alarms.filterIndexed { idx2, _ -> idx2 != i }
                        persist()
                    }
                    pendingDelete = null
                }) {
                    Text("Delete", color = Color(0xFFEF4444), fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel", color = mutColor())
                }
            },
        )
    }
}

/**
 * iOS-style vertical time wheel: items center-snap onto a highlighted band.
 * `selected` seeds the start position; scrolling reports the settled value
 * back through `onSelect` (live while dragging, committed on snap).
 */
@Composable
private fun TimeWheel(
    count: Int,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    val itemH = 46.dp
    val panelH = itemH * 3
    // Item height in px, learned from layout — avoids Density/LocalDensity.
    var itemPx by remember { mutableStateOf(0f) }
    val state = rememberLazyListState(initialFirstVisibleItemIndex = selected.coerceIn(0, count - 1))
    val raw = if (itemPx > 0f) {
        state.firstVisibleItemIndex +
            (state.firstVisibleItemScrollOffset.toFloat() / itemPx)
    } else {
        state.firstVisibleItemIndex.toFloat()
    }
    val current = raw.roundToInt().coerceIn(0, count - 1)

    // Finger/fling settles → animate the nearest item into the band.
    LaunchedEffect(state) {
        var scrolling = false
        snapshotFlow { state.isScrollInProgress }.collect { inProg ->
            if (scrolling && !inProg && state.firstVisibleItemScrollOffset != 0 && itemPx > 0f) {
                val target = (state.firstVisibleItemIndex +
                    state.firstVisibleItemScrollOffset / itemPx)
                    .roundToInt().coerceIn(0, count - 1)
                state.animateScrollToItem(target)
            }
            scrolling = inProg
        }
    }
    LaunchedEffect(current) {
        if (current != selected) onSelect(current)
    }

    Box(
        Modifier.fillMaxWidth().height(panelH),
        contentAlignment = Alignment.Center,
    ) {
        // Center selection band
        Box(
            Modifier.fillMaxWidth().height(itemH)
                .background(card2Color(), RoundedCornerShape(10.dp)),
        )
        LazyColumn(
            state = state,
            contentPadding = PaddingValues(vertical = itemH),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth().height(panelH),
        ) {
            items(count) { i ->
                val dist = abs(i - raw)
                val alpha = (1f - dist * 0.30f).coerceIn(0.25f, 1f)
                Box(
                    Modifier.fillMaxWidth().height(itemH)
                        .onGloballyPositioned { c ->
                            if (itemPx <= 0f) itemPx = c.size.height.toFloat()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "%02d".format(i),
                        fontSize = if (i == current) 24.sp else 18.sp,
                        fontWeight = if (i == current) FontWeight.Bold else FontWeight.Normal,
                        color = txtColor().copy(alpha = alpha),
                    )
                }
            }
        }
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
private fun HealthScreen(app: SmartwatchApp, initialStage: Int = 0) {
    val hrOn by app.settings.hrEnabled.collectAsState()
    val hr by app.keepFit.hrBpm.collectAsState()
    val goal by app.settings.goal.collectAsState()
    var stage by remember { mutableIntStateOf(initialStage) }
    var range by remember { mutableStateOf("Day") }
    val ranges = listOf("Day", "Week", "Month")
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()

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
                "heart" -> HeartStage(app, hr) {
                    stage = 1
                    startHrTest(app, scope)
                }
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

private fun startHrTest(app: SmartwatchApp, scope: kotlinx.coroutines.CoroutineScope) {
    val startedAt = System.currentTimeMillis()
    app.keepFit.hrTestStarted()
    // Close any stuck page first, then open — retries if watch was busy.
    // NO autoHr(true,1): that0x19 schedule kept the watch measuring after the
    // test ended (user report: watch won't stop when phone stops) and the test
    // screen shows only live bpm + elapsed — the schedule is not needed here.
    scope.launch {
        app.keepFit.send(Packets.hrLive(false))
        delay(120)
        app.keepFit.send(Packets.hrLive(true))
        delay(400)
        // If no real 0x14 sample since tap, poke again
        if (!app.keepFit.hasHrSampleSince(startedAt)) {
            app.keepFit.send(Packets.hrLive(true))
        }
    }
}

private fun stopHrTest(app: SmartwatchApp) {
    app.keepFit.hrTestStopped()
    app.keepFit.hrTestStopCmds()
}

@Composable
private fun HeartStage(app: SmartwatchApp, hr: Int?, onMeasure: () -> Unit) {
    val hist = app.keepFit.hrHistory.collectAsState().value
    val hv = remember(hist) { hist.map { it.second } }
    val resting = hv.minOrNull()
    val hMax = hv.maxOrNull()

    Stage3D {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Live Reading", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = txtColor())
            PulseGlyph(txtColor().copy(alpha = 0.65f), 22.dp)
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(hr?.toString() ?: "—", fontSize = 40.sp, fontWeight = FontWeight.Bold, color = txtColor())
            Spacer(Modifier.width(6.dp))
            Text("bpm", fontSize = 14.sp, color = mutColor(), modifier = Modifier.padding(bottom = 5.dp))
        }
        Spacer(Modifier.height(4.dp))
        EcgLine(
            ECG0_PTS, 340f, 84f,
            color = Color(0xFFEE8578), strokeW = 2.4.dp, baselineAt = 42f,
            modifier = Modifier.fillMaxWidth().height(84.dp),
        )
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text("Resting HR", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = mutColor())
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(resting?.toString() ?: "—", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = txtColor())
                    Spacer(Modifier.width(4.dp))
                    Text("bpm", fontSize = 12.sp, color = mutColor(), modifier = Modifier.padding(bottom = 3.dp))
                }
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                Text("Max", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = mutColor())
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(hMax?.toString() ?: "—", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = txtColor())
                    Spacer(Modifier.width(4.dp))
                    Text("bpm", fontSize = 12.sp, color = mutColor(), modifier = Modifier.padding(bottom = 3.dp))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("Weekly Average", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = txtColor())
        Spacer(Modifier.height(12.dp))
        if (hv.isNotEmpty()) {
            val nowS = System.currentTimeMillis() / 1000
            val offS = java.util.TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 1000
            val dayS = 86400L
            val todayIdx = (nowS + offS) / dayS
            val daily = (6 downTo 0).map { d ->
                val s = (todayIdx - d) * dayS - offS
                val vals = hist.filter { it.first in s until s + dayS }.map { it.second }
                if (vals.isEmpty()) null else vals.average().toFloat()
            }
            val peak = daily.filterNotNull().maxOrNull() ?: 0f
            val top = (((peak + 49f) / 50f).toInt() * 50).coerceAtLeast(50)
            Row(Modifier.fillMaxWidth()) {
                Column(
                    Modifier.height(130.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    listOf(top, top * 3 / 4, top / 2, top / 4, 0).forEach { v ->
                        Text("$v", fontSize = 10.sp, color = mutColor(), fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f).height(130.dp)) {
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                        repeat(5) { Box(Modifier.fillMaxWidth().height(1.dp).background(lineColor())) }
                    }
                    Row(
                        Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        daily.forEach { v ->
                            Box(
                                Modifier
                                    .weight(1f)
                                    .fillMaxHeight(
                                        if (v == null) 0f else (v / top).coerceIn(0.06f, 1f)
                                    )
                                    .background(
                                        Brush.verticalGradient(listOf(Color(0xFFF0C24A), Color(0xFFF6E6AE), Color(0xFFFDFAF0))),
                                        RoundedCornerShape(4.dp),
                                    ),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach { d ->
                    Text(
                        d, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = mutColor(),
                        textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                    )
                }
            }
        } else {
            Text("No history yet — start HR test", fontSize = 12.sp, color = mutColor())
        }
    }
    FullBtn("Measure Now", onClick = onMeasure)
}

@Composable
private fun HrTestStage(app: SmartwatchApp, hr: Int?) {
    var elapsed by remember { mutableIntStateOf(0) }
    // Shared with watch: 0x14 bpm / 0x15 close / bpm=0 end all clear this
    val measuring = app.keepFit.hrMeasuring.collectAsState().value
    val scope = rememberCoroutineScope()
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
    Stage3D(Modifier.height(540.dp)) {
        EcgLine(
            ECG1_PTS, 340f, 104f,
            color = txtColor(), strokeW = 2.6.dp, baselineAt = null,
            modifier = Modifier.fillMaxWidth().height(104.dp),
        )
        Spacer(Modifier.height(20.dp))
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            if (measuring) {
                Text("Measuring…", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = txtColor())
                Spacer(Modifier.height(10.dp))
            } else {
                Spacer(Modifier.height(28.dp))
            }
            Text(hr?.toString() ?: "—", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = txtColor())
        }
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            if (!measuring) {
                Box(
                    Modifier
                        .shadow(6.dp, RoundedCornerShape(14.dp), clip = false)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White)
                        .border(1.5.dp, Color.White, RoundedCornerShape(14.dp))
                        .clickable { startHrTest(app, scope) }
                        .padding(horizontal = 34.dp, vertical = 11.dp),
                ) { Text("Start", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF16161A)) }
            } else {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(card2Color())
                        .clickable { stopHrTest(app) }
                        .padding(horizontal = 16.dp, vertical = 7.dp),
                ) {
                    Text(
                        "⏱ %02d:%02d:%02d".format(elapsed / 3600, (elapsed % 3600) / 60, elapsed % 60),
                        fontSize = 14.sp, fontWeight = FontWeight.Bold, color = txtColor(), letterSpacing = 0.4.sp,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Keep still while measuring",
            fontSize = 12.sp, color = mutColor(), textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SleepStage(app: SmartwatchApp) {
    val deep = app.keepFit.sleepDeep.collectAsState().value
    val light = app.keepFit.sleepLight.collectAsState().value
    val awake = app.keepFit.sleepAwake.collectAsState().value
    val totalMin = deep + light + awake

    Stage3D {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            // Sleep Score has no watch source — allreal shows "—"
            DonutRing(p = null, sz = 150.dp, stroke = 18.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("—", fontSize = 40.sp, fontWeight = FontWeight.Bold, color = txtColor())
                    Text("Sleep Score", fontSize = 13.sp, color = mutColor())
                }
            }
            Spacer(Modifier.height(10.dp))
            if (totalMin > 0) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("%d".format(totalMin / 60), fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, color = txtColor())
                    Text("h", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = mutColor(), modifier = Modifier.padding(bottom = 4.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("%d".format(totalMin % 60), fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, color = txtColor())
                    Text("m", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = mutColor(), modifier = Modifier.padding(bottom = 4.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("total sleep", fontSize = 13.sp, color = mutColor(), modifier = Modifier.padding(bottom = 4.dp))
                }
            } else {
                Text("— total sleep", fontSize = 15.sp, color = mutColor())
            }
        }
    }
    Stage3D {
        Text("Sleep Stages", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = txtColor())
        Spacer(Modifier.height(10.dp))
        if (totalMin > 0) {
            SegBar(
                listOf(
                    deep.toFloat().coerceAtLeast(1f) to Color(0xFF7747E8),
                    light.toFloat().coerceAtLeast(1f) to Color(0xFF5AA6FC),
                    awake.toFloat().coerceAtLeast(1f) to Color(0xFFD671EB),
                ),
                28.dp,
            )
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                listOf(
                    Color(0xFF7747E8) to "Deep sleep",
                    Color(0xFF5AA6FC) to "Light sleep",
                    Color(0xFFD671EB) to "Awake sleep",
                ).forEach { (c, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).background(c, CircleShape))
                        Spacer(Modifier.width(4.dp))
                        Text(label, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = mutColor())
                    }
                }
            }
        } else {
            Text("No sleep data yet", fontSize = 12.sp, color = mutColor())
        }
    }
    Stage3D {
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MoonGlyph(Color(0xFF1E2A5E), cardColor(), 20.dp)
                    Spacer(Modifier.width(7.dp))
                    Column {
                        Text("Deep", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = mutColor())
                        Text(
                            if (totalMin > 0) "%dh %dm".format(deep / 60, deep % 60) else "—",
                            fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = txtColor(),
                        )
                    }
                }
            }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MoonGlyph(Color(0xFF7C3AED), cardColor(), 20.dp)
                    Spacer(Modifier.width(7.dp))
                    Column {
                        Text("Light", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = mutColor())
                        Text(
                            if (totalMin > 0) "%dh %dm".format(light / 60, light % 60) else "—",
                            fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = txtColor(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Spo2Stage(app: SmartwatchApp) {
    val measuring = app.keepFit.spo2Measuring.collectAsState().value
    val avg = app.keepFit.spo2Avg.collectAsState().value
    val hist = app.keepFit.spo2History.collectAsState().value

    val nightAvg = remember(hist) {
        hist.filter {
            val hh = java.util.Calendar.getInstance(java.util.Locale.getDefault()).let { c ->
                c.timeInMillis = it.first * 1000; c.get(java.util.Calendar.HOUR_OF_DAY)
            }
            hh >= 22 || hh < 8
        }.map { it.second }.takeIf { it.isNotEmpty() }?.average()?.toInt()
    }
    val allAvg = remember(hist) { hist.map { it.second }.takeIf { it.isNotEmpty() }?.average()?.toInt() }

    Stage3D {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Blood Oxygen", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = txtColor())
            Box(
                Modifier.size(18.dp).border(1.4.dp, mutColor(), CircleShape),
                contentAlignment = Alignment.Center,
            ) { Text("i", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = mutColor()) }
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                Spo2Gauge(
                    avg?.toFloat(),
                    Modifier.fillMaxWidth().aspectRatio(200f / 118f),
                )
                Column(Modifier.padding(bottom = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(avg?.let { "$it%" } ?: "—", fontSize = 40.sp, fontWeight = FontWeight.ExtraBold, color = txtColor())
                    Text("SpO₂", fontSize = 13.sp, color = mutColor())
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "Normal (90%–100%)",
            fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2FA46A),
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
    }
    Stage3D {
        Text("Sleep Trend", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = txtColor())
        Spacer(Modifier.height(8.dp))
        if (hist.size >= 2) {
            val pts = hist.takeLast(12)
            val t0 = pts.first().first; val t1 = pts.last().first
            Canvas(Modifier.fillMaxWidth().height(92.dp)) {
                val n = pts.size
                val w = size.width; val hgt = size.height
                fun px(i: Int) = if (n == 1) w / 2 else 4f + i * (w - 8f) / (n - 1)
                fun py(v: Int) = (hgt - 4f - ((v.coerceIn(90, 100) - 90) / 10f) * (hgt - 12f))
                val line = Path().apply {
                    pts.forEachIndexed { i, p -> if (i == 0) moveTo(px(i), py(p.second)) else lineTo(px(i), py(p.second)) }
                }
                val area = Path().apply {
                    addPath(line)
                    lineTo(px(n - 1), hgt)
                    lineTo(px(0), hgt)
                    close()
                }
                drawPath(
                    area,
                    Brush.verticalGradient(listOf(Color(0x66F5C518), Color(0x00F5C518))),
                )
                drawPath(line, Color(0xFFD9B04C), style = Stroke(3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                pts.forEachIndexed { i, p ->
                    val x = px(i); val y = py(p.second)
                    drawRect(Color(0xFFD9B04C), Offset(x - 2.5f, y - 2.5f), Size(5f, 5f))
                    drawRect(Color.White, Offset(x - 2.5f, y - 2.5f), Size(5f, 5f), style = Stroke(1.5f))
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                val fmt = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                (0 until 5).forEach { i ->
                    val t = if (t1 == t0) t0 else t0 + (t1 - t0) * i / 4
                    Text(fmt.format(java.util.Date(t * 1000)), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = mutColor())
                }
            }
        } else {
            Text(
                "Not enough readings yet",
                fontSize = 12.sp, color = mutColor(), textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 30.dp),
            )
        }
    }
    Stage3D {
        Text("Test History", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = txtColor())
        Spacer(Modifier.height(4.dp))
        Row(
            Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Sleep SpO₂", fontSize = 13.sp, color = mutColor())
            Text(nightAvg?.let { "$it%" } ?: "—", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = txtColor())
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(lineColor()))
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Blood Avg", fontSize = 13.sp, color = mutColor())
            Text(allAvg?.let { "$it%" } ?: "—", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = txtColor())
        }
    }
    FullBtn(if (measuring) "Stop SpO₂" else "Measure SpO₂") {
        app.keepFit.sendAsync(Packets.spo2(!measuring))
    }
}

@Composable
private fun DataStage(app: SmartwatchApp, goal: Int) {
    val steps = app.keepFit.stepsToday.collectAsState().value
    val kcal = app.keepFit.kcalToday.collectAsState().value
    val sportHist = app.keepFit.sportHistory.collectAsState().value
    val hrHist = app.keepFit.hrHistory.collectAsState().value
    val spo2Now = app.keepFit.spo2Avg.collectAsState().value
    val spo2Last = app.keepFit.spo2History.collectAsState().value.lastOrNull()?.second
    val activeMin = remember(sportHist, hrHist) {
        val nowS = System.currentTimeMillis() / 1000
        val offS = java.util.TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 1000
        val dayS = 86400L
        val startS = ((nowS + offS) / dayS) * dayS - offS
        aggregateSportSessions(sportHist, hrHist, emptyList())
            .filter { it.startTs >= startS }
            .sumOf { it.minutes }
    }

    Stage3D {
        Text("Health Summary", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = txtColor())
        Spacer(Modifier.height(12.dp))
        val cards = listOf<@Composable () -> Unit>(
            {
                SumCard(
                    tint = Color(0xFFF5C518).copy(alpha = 0.15f),
                    icon = { Text("⚡", fontSize = 15.sp) },
                    value = steps?.let { "%,d".format(it.toLong()) } ?: "—",
                    label = "Steps",
                    bar = if (goal > 0 && steps != null) (steps.toFloat() / goal).coerceIn(0f, 1f) else null,
                )
            },
            {
                SumCard(
                    tint = Color(0xFFFF3B30).copy(alpha = 0.12f),
                    icon = { Text("🔥", fontSize = 15.sp) },
                    value = kcal?.let { "%,d".format(it.toLong()) } ?: "—",
                    label = "Calories",
                    bar = null,
                )
            },
            {
                SumCard(
                    tint = Color(0xFF3B82F6).copy(alpha = 0.14f),
                    icon = { TimerGlyph(Color(0xFF3B82F6), 17.dp) },
                    value = activeMin.toString(),
                    label = "Time",
                    bar = null,
                )
            },
            {
                SumCard(
                    tint = Color(0xFF3B82F6).copy(alpha = 0.14f),
                    icon = { LungGlyph(Color(0xFF3B82F6), 17.dp) },
                    value = (spo2Now ?: spo2Last)?.let { "$it%" } ?: "—",
                    label = "O2",
                    bar = null,
                )
            },
            {
                SumCard(
                    tint = Color(0xFF8B5CF6).copy(alpha = 0.14f),
                    icon = { Text("💓", fontSize = 15.sp) },
                    value = "—",
                    label = "Heart rhythm",
                    bar = null,
                )
            },
            {
                SumCard(
                    tint = Color(0xFFFF9F0A).copy(alpha = 0.14f),
                    icon = { Text("🧘", fontSize = 15.sp) },
                    value = "—",
                    label = "Stress score",
                    bar = null,
                )
            },
        )
        cards.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { c -> Box(Modifier.weight(1f)) { c() } }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun SumCard(
    tint: Color,
    icon: @Composable () -> Unit,
    value: String,
    label: String,
    bar: Float?,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(14.dp), clip = false)
            .clip(RoundedCornerShape(14.dp))
            .background(cardColor())
            .border(1.dp, lineColor(), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Box(Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(tint), contentAlignment = Alignment.Center) { icon() }
        Spacer(Modifier.height(9.dp))
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = txtColor())
        Spacer(Modifier.height(3.dp))
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = mutColor())
        if (bar != null) {
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(card2Color()),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(bar)
                        .fillMaxHeight()
                        .background(Color(0xFFE6BC43), RoundedCornerShape(4.dp)),
                )
            }
        }
    }
}

@Composable
private fun LungGlyph(c: Color, sz: Dp) = Canvas(Modifier.size(sz)) {
    val u = size.minDimension / 24f
    val p = Path().apply {
        moveTo(12f * u, 3f * u)
        lineTo(12f * u, 9.5f * u)
        moveTo(12f * u, 9.5f * u)
        cubicTo(10.6f * u, 9.3f * u, 8.2f * u, 11.2f * u, 7.6f * u, 14.4f * u)
        cubicTo(7f * u, 17.4f * u, 7.6f * u, 20.6f * u, 9.6f * u, 20.6f * u)
        cubicTo(11.3f * u, 20.6f * u, 12f * u, 19.4f * u, 12f * u, 17.9f * u)
        moveTo(12f * u, 9.5f * u)
        cubicTo(13.4f * u, 9.3f * u, 15.8f * u, 11.2f * u, 16.4f * u, 14.4f * u)
        cubicTo(17f * u, 17.4f * u, 16.4f * u, 20.6f * u, 14.4f * u, 20.6f * u)
        cubicTo(12.7f * u, 20.6f * u, 12f * u, 19.4f * u, 12f * u, 17.9f * u)
    }
    drawPath(p, c, style = Stroke(1.7f * u, cap = StrokeCap.Round))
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
    val context = LocalContext.current
    var selAddr by remember { mutableStateOf<String?>(null) }

    // Kick off scan when the screen opens
    LaunchedEffect(Unit) { app.keepFit.startScan() }
    DisposableEffect(Unit) {
        onDispose { app.keepFit.stopScan() }
    }

    val sel = found.firstOrNull { it.address == selAddr } ?: found.firstOrNull()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(36.dp)
                    .background(card2Color(), CircleShape)
                    .clickable {
                        app.keepFit.stopScan()
                        onBack()
                    },
                contentAlignment = Alignment.Center,
            ) { Text("‹", fontSize = 22.sp, color = txtColor()) }
            Spacer(Modifier.width(14.dp))
            Text("Add Device", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = txtColor())
        }

        Text(
            "Keep the watch powered on and within range. Only smartwatches are shown — headphones, buds and other Bluetooth gear are filtered out.",
            fontSize = 13.sp,
            color = mutColor(),
            lineHeight = 18.sp,
            modifier = Modifier.padding(horizontal = 20.dp),
        )

        Spacer(Modifier.height(16.dp))
        SatelliteRadar(
            foundCount = found.size,
            dark = LocalAppDark.current,
            modifier = Modifier.size(260.dp).align(Alignment.CenterHorizontally),
        )

        Text(
            if (scanning) "Watch filter ON · scanning…" else "Watch filter ON · ${found.size} smartwatch(es) found",
            fontSize = 12.sp,
            color = mutColor(),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
        )

        Spacer(Modifier.height(6.dp))

        if (found.isEmpty()) {
            Text(
                if (scanning) "Scanning…" else "No smartwatches nearby",
                fontSize = 14.sp,
                color = mutColor(),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
            )
        } else {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                found.forEach { w ->
                    val isSel = w.address == sel?.address
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                if (isSel) AccentAmber.copy(alpha = 0.08f) else cardColor(),
                                RoundedCornerShape(18.dp),
                            )
                            .then(
                                if (isSel) Modifier.border(1.5.dp, AccentAmber, RoundedCornerShape(18.dp))
                                else Modifier,
                            )
                            .clickable { selAddr = w.address }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(42.dp)
                                .background(if (LocalAppDark.current) DarkSurface2 else Color(0xFFEDEEF1), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(Modifier.size(22.dp).border(2.5.dp, txtColor(), CircleShape))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(w.name, fontWeight = FontWeight.SemiBold, color = txtColor(), fontSize = 15.sp)
                            Text(w.address, color = mutColor(), fontSize = 12.sp)
                        }
                        val bars = when {
                            w.rssi >= -50 -> 4
                            w.rssi >= -60 -> 3
                            w.rssi >= -70 -> 2
                            else -> 1
                        }
                        Row(
                            Modifier.height(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            listOf(5f, 8f, 11f, 14f).forEachIndexed { i, hh ->
                                Box(
                                    Modifier
                                        .width(3.dp)
                                        .height(hh.dp)
                                        .background(
                                            if (i < bars) txtColor() else lineColor(),
                                            RoundedCornerShape(2.dp),
                                        ),
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }

        if (found.isNotEmpty()) {
            FullBtn("Connect") {
                val w = sel ?: return@FullBtn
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
            Spacer(Modifier.height(24.dp))
        }
    }
}


private fun toastPair(context: android.content.Context, name: String) {
    Toast.makeText(context, "Pairing $name…", Toast.LENGTH_SHORT).show()
}

/** Amber radar (nano-banana): rings + rotating wedge + teal blips + center dot. */
@Composable
private fun SatelliteRadar(foundCount: Int, dark: Boolean, modifier: Modifier = Modifier) {
    val ring = AccentAmber.copy(alpha = 0.5f)
    val blip = Color(0xFF2BC8C9)
    val transition = rememberInfiniteTransition(label = "radar")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(3600, easing = LinearEasing)),
        label = "sweep",
    )

    Canvas(modifier) {
        val c = center
        val maxR = size.minDimension / 2f
        // concentric rings
        for (i in 1..6) {
            drawCircle(
                color = ring,
                radius = maxR * i / 6f,
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }
        // rotating sweep wedge
        drawArc(
            AccentAmber.copy(alpha = 0.45f),
            angle, 46f, true,
            Offset(c.x - maxR, c.y - maxR),
            Size(2f * maxR, 2f * maxR),
        )
        // center dot with glow
        drawCircle(AccentAmber.copy(alpha = 0.35f), radius = 13.dp.toPx(), center = c)
        drawCircle(AccentAmber, radius = 5.dp.toPx(), center = c)
        // teal blips in fixed orbits
        val n = foundCount.coerceAtMost(6)
        for (i in 0 until n) {
            val a = (i * 57.0 + 25.0)
            val ar = Math.toRadians(a)
            val rr = maxR * (0.35f + 0.15f * (i % 3))
            val bx = c.x + rr * kotlin.math.cos(ar).toFloat()
            val by = c.y + rr * kotlin.math.sin(ar).toFloat()
            drawCircle(blip.copy(alpha = 0.28f), radius = 11.dp.toPx(), center = Offset(bx, by))
            drawCircle(blip, radius = 7.dp.toPx(), center = Offset(bx, by))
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
