package com.smartwatch.app.ui.screens

import android.app.Activity
import android.graphics.Color as AndroidColor
import android.widget.Toast
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Notifications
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartwatch.app.R
import com.smartwatch.app.SmartwatchApp
import com.smartwatch.app.ble.LinkState
import com.smartwatch.app.ble.Packets
import com.smartwatch.app.ui.theme.AccentAmber
import com.smartwatch.app.ui.theme.Bg0
import com.smartwatch.app.ui.theme.Bg1
import com.smartwatch.app.ui.theme.GradientBlue
import com.smartwatch.app.ui.theme.GradientYellow
import com.smartwatch.app.ui.theme.Surface2
import com.smartwatch.app.ui.theme.TextMuted
import com.smartwatch.app.ui.theme.TextPrimary
import com.smartwatch.app.ui.theme.DarkGradientBlue
import com.smartwatch.app.ui.theme.DarkGradientYellow
import com.smartwatch.app.ui.theme.DarkAccentCyan
import com.smartwatch.app.ui.theme.DarkTextMuted
import com.smartwatch.app.ui.theme.DarkTextPrimary
import com.smartwatch.app.ui.theme.DarkSurface2
import com.smartwatch.app.ui.theme.DarkBg1
import com.smartwatch.app.ui.theme.DarkBg0

private data class Tab(val label: String, val icon: ImageVector)

@Composable
private fun cardColor(): Color = if (isSystemInDarkTheme()) DarkBg1 else Color.White

@Composable
private fun pageBg(): Color = if (isSystemInDarkTheme()) DarkBg0 else Bg0

@Composable
private fun txtColor(): Color = if (isSystemInDarkTheme()) DarkTextPrimary else TextPrimary

@Composable
private fun mutColor(): Color = if (isSystemInDarkTheme()) DarkTextMuted else TextMuted


@Composable
fun RootNav(app: SmartwatchApp) {
    var tab by remember { mutableIntStateOf(0) }
    var showAddDevice by remember { mutableStateOf(false) }
    val tabs = listOf(
        Tab("Home", Icons.Filled.Home),
        Tab("Health", Icons.Filled.Favorite),
        Tab("Notify", Icons.Filled.Notifications),
        Tab("Settings", Icons.Filled.Settings),
    )

    // Status / nav bar follow system theme
    val dark = isSystemInDarkTheme()
    val view = LocalView.current
    SideEffect {
        try {
            val activity = view.context as? Activity ?: return@SideEffect
            @Suppress("DEPRECATION")
            activity.window.statusBarColor = AndroidColor.parseColor(if (dark) "#05060A" else "#F4F2ED")
            @Suppress("DEPRECATION")
            activity.window.navigationBarColor = AndroidColor.parseColor(if (dark) "#0A0A10" else "#FFFFFF")
            if (!dark) {
                @Suppress("DEPRECATION")
                activity.window.decorView.systemUiVisibility =
                    android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or
                        android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            }
        } catch (_: Throwable) {
            // never crash the UI over status-bar cosmetics
        }
    }

    Box(Modifier.fillMaxSize().background(if (dark) DarkBg0 else Bg0)) {
        Column(Modifier.fillMaxSize()) {
            // weight(1f): screens use fillMaxSize — without this they eat the
            // Column and squeeze NavigationBar to 0 px (stuck on Home, no tabs).
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    0 -> HomeScreen(
                        app,
                        onOpenTab = { tab = it },
                        onOpenAdd = { showAddDevice = true },
                    )
                    1 -> HealthScreen(app)
                    2 -> NotifyScreen(app)
                    3 -> SettingsScreen(app, onOpenAdd = { showAddDevice = true })
                }
            }
            NavigationBar(containerColor = if (dark) Color(0xFF0A0A10) else Color.White) {
                tabs.forEachIndexed { i, t ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Icon(t.icon, t.label, modifier = Modifier.size(22.dp)) },
                        label = { Text(t.label, fontSize = 12.sp, fontWeight = if (tab == i) FontWeight.SemiBold else FontWeight.Normal) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = if (dark) DarkTextPrimary else TextPrimary,
                            selectedTextColor = if (dark) DarkTextPrimary else TextPrimary,
                            unselectedIconColor = if (dark) DarkTextMuted else TextMuted,
                            unselectedTextColor = if (dark) DarkTextMuted else TextMuted,
                            indicatorColor = AccentAmber.copy(alpha = 0.35f),
                        ),
                    )
                }
            }
        }

        // Full-screen Add Device (satellite scan) — covers nav bar
        if (showAddDevice) {
            androidx.activity.compose.BackHandler { showAddDevice = false }
            AddDeviceScreen(
                app = app,
                onBack = { showAddDevice = false },
            )
        }
    }
}

// ───────────────────────── HOME (Baseus layout) ─────────────────────────

@Composable
private fun HomeScreen(
    app: SmartwatchApp,
    onOpenTab: (Int) -> Unit,
    onOpenAdd: () -> Unit = {},
) {
    val state by app.keepFit.state.collectAsState()
    val batt by app.keepFit.battery.collectAsState()
    val hr by app.keepFit.hrBpm.collectAsState()
    val mask by app.keepFit.featureMask.collectAsState()
    val addr by app.settings.watchAddr.collectAsState()
    val watchName by app.settings.watchName.collectAsState()
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()

    // Entry follows system: dark → dark palette, light → Baseus khaki
    val pageBg = if (dark) DarkBg0 else Bg0
    val cardBg = if (dark) DarkBg1 else Color.White
    val txt = if (dark) DarkTextPrimary else TextPrimary
    val mut = if (dark) DarkTextMuted else TextMuted
    val well = if (dark) DarkSurface2 else Surface2
    val gradA = if (dark) DarkGradientYellow else GradientYellow
    val gradB = if (dark) DarkGradientBlue else GradientBlue
    val actBg = if (dark) Color(0xFF1E1E26) else Color(0xFF16161A)

    fun toast(msg: String) =
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    fun ready(): Boolean = state == LinkState.READY

    Box(Modifier.fillMaxSize().background(pageBg)) {
        // Soft yellow → blue header wash (Baseus) / muted dark wash
        Box(
            Modifier
                .fillMaxWidth()
                .height(300.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(gradA, gradB, pageBg),
                    ),
                ),
        )

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            // Top bar: logo · bell · plus
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(44.dp)
                        .shadow(4.dp, CircleShape)
                        .background(AccentAmber, CircleShape)
                        .border(2.dp, if (dark) Color(0xFF0A0A0C) else Color(0xFF16161A), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("S", fontWeight = FontWeight.Black, fontSize = 20.sp, color = Color(0xFF16161A))
                }
                Spacer(Modifier.weight(1f))
                Icon(
                    Icons.Filled.Notifications,
                    contentDescription = "Notifications",
                    tint = txt,
                    modifier = Modifier
                        .size(26.dp)
                        .clickable { onOpenTab(2) },
                )
                Spacer(Modifier.width(20.dp))
                Box(
                    Modifier
                        .size(36.dp)
                        .background(if (dark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.7f), CircleShape)
                        .clickable { onOpenAdd() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("+", fontSize = 24.sp, fontWeight = FontWeight.Medium, color = txt)
                }
            }

            // Device title — real name only when paired; never a fake name
            val paired = addr != null
            val displayName = watchName ?: if (paired) "Smartwatch" else null
            Text(
                text = when {
                    state == LinkState.CONNECTING -> "Connecting…"
                    state == LinkState.READY -> displayName ?: "Smartwatch"
                    paired -> displayName ?: "Smartwatch"
                    else -> "No device"
                },
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                color = txt,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            Text(
                text = when {
                    state == LinkState.READY -> "Connected · ready"
                    state == LinkState.CONNECTING -> "Pairing, hold watch nearby"
                    paired -> "Saved · tap Reconnect"
                    else -> "Tap ＋ to scan for your smartwatch"
                },
                fontSize = 14.sp,
                color = mut,
                modifier = Modifier.padding(horizontal = 20.dp),
            )

            Spacer(Modifier.height(20.dp))

            // ── My Device ──
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("My Device", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = txt)
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier
                        .size(36.dp)
                        .background(well, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("▦", fontSize = 16.sp, color = mut)
                }
            }
            Spacer(Modifier.height(12.dp))

            if (!paired) {
                // ── EMPTY: no fake device until pair ──
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                ) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // Dashed watch outline
                        Box(
                            Modifier
                                .size(72.dp)
                                .border(2.dp, mut.copy(alpha = 0.55f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier
                                    .size(36.dp)
                                    .border(2.dp, mut.copy(alpha = 0.55f), RoundedCornerShape(8.dp)),
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            "No smartwatch paired",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = txt,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Make sure the watch is powered on and nearby,\nthen tap Scan to find it.",
                            fontSize = 13.sp,
                            color = mut,
                            textAlign = TextAlign.Center,
                            lineHeight = 18.sp,
                        )
                        Spacer(Modifier.height(16.dp))
                        ActChip("◉ Scan for watch") {
                            onOpenAdd()
                        }
                    }
                }
            } else {
                // ── PAIRED: real name · stats only here (no duplicate row) ──
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                ) {
                    Column(Modifier.padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // Watch product image (app icon)
                            Box(
                                Modifier
                                    .size(96.dp)
                                    .background(well, RoundedCornerShape(20.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.watch_thumb),
                                    contentDescription = "Watch",
                                    modifier = Modifier.size(84.dp),
                                    tint = Color.Unspecified,
                                )
                            }
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    displayName ?: "Smartwatch",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = txt,
                                )
                                Spacer(Modifier.height(4.dp))
                                // Link pill
                                val linked = state == LinkState.READY
                                Box(
                                    Modifier
                                        .background(
                                            if (linked) Color(0xFF22C55E).copy(alpha = 0.15f)
                                            else well,
                                            RoundedCornerShape(999.dp),
                                        )
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        when (state) {
                                            LinkState.READY -> "● Connected"
                                            LinkState.CONNECTING -> "● Connecting…"
                                            else -> "○ Disconnected"
                                        },
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (linked) Color(0xFF4ADE80) else mut,
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                // Stats ONLY beside the watch — never a second strip below
                                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    MiniStat("Battery", batt?.let { "$it%" } ?: "—")
                                    MiniStat("HR", hr?.let { "$it" } ?: "—")
                                    MiniStat("Feats", mask?.let { "0x${it.toString(16)}" } ?: "—")
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        // Device actions row
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            DeviceAction("Find watch", Modifier.weight(1f)) {
                                if (!ready()) { toast("Watch not connected yet"); return@DeviceAction }
                                app.keepFit.sendAsync(Packets.findPhone(3))
                                toast("Ringing watch…")
                            }
                            DeviceAction("Sync time", Modifier.weight(1f)) {
                                if (!ready()) { toast("Watch not connected yet"); return@DeviceAction }
                                val tz = java.util.TimeZone.getDefault()
                                val h = tz.getOffset(System.currentTimeMillis()) / 3_600_000
                                app.keepFit.sendAsync(Packets.timeSync(System.currentTimeMillis() / 1000, h))
                                toast("Time synced")
                            }
                            DeviceAction("Reconnect", Modifier.weight(1f)) {
                                when {
                                    state == LinkState.CONNECTING -> toast("Already connecting…")
                                    state == LinkState.READY -> toast("Already connected")
                                    state == LinkState.CONNECTED -> toast("Handshaking…")
                                    addr != null -> {
                                        app.keepFit.connect(addr!!)
                                        toast("Connecting to watch…")
                                    }
                                    else -> {
                                        onOpenAdd()
                                        toast("Scan for your watch")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String) {
    val dark = isSystemInDarkTheme()
    val mut = if (dark) DarkTextMuted else TextMuted
    val txt = if (dark) DarkTextPrimary else TextPrimary
    Column {
        Text(label, color = mut, fontSize = 11.sp)
        Text(value, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = txt)
    }
}

// ───────────────────────── ADD DEVICE · satellite scan ─────────────────────────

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
                SatelliteRadar(
                    foundCount = found.size,
                    dark = dark,
                    modifier = Modifier.size(260.dp),
                )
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

@Composable
private fun HealthScreen(app: SmartwatchApp) {
    val hrOn by app.settings.hrEnabled.collectAsState()
    val hr by app.keepFit.hrBpm.collectAsState()
    val goal by app.settings.goal.collectAsState()

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Health", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = txtColor())
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = cardColor())) {
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Heart rate", fontWeight = FontWeight.SemiBold, color = txtColor())
                    Text(
                        if (hrOn) "Continuous · every 1 min" else "Off",
                        color = mutColor(), fontSize = 13.sp,
                    )
                }
                Switch(
                    checked = hrOn,
                    onCheckedChange = { v ->
                        app.settings.setHrEnabled(v)
                        // JYouPro continuous: window 00:00–23:59, interval 1 min, duration byte fixed 1
                        app.keepFit.sendAsync(Packets.autoHr(v, 1))
                    },
                )
            }
        }
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = cardColor())) {
            Column(Modifier.padding(16.dp)) {
                Text("Live", color = mutColor(), fontSize = 13.sp)
                Text(hr?.let { "$it bpm" } ?: "—", fontSize = 36.sp, fontWeight = FontWeight.Bold, color = txtColor())
            }
        }
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = cardColor())) {
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Step goal: $goal", color = txtColor())
                ActChip("Push goal") { app.keepFit.sendAsync(Packets.stepGoal(goal)) }
            }
        }
    }
}

// ───────────────────────── NOTIFY ─────────────────────────

@Composable
private fun NotifyScreen(app: SmartwatchApp) {
    val context = LocalContext.current
    Column(
        Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Notifications", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = txtColor())
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = cardColor())) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("WhatsApp", fontWeight = FontWeight.SemiBold, color = txtColor())
                Text(
                    "• Stickers → readable phrase\n" +
                        "• Photos / voice / video → readable phrase\n" +
                        "• Calls → watch accept / decline",
                    color = mutColor(), fontSize = 14.sp, lineHeight = 20.sp,
                )
            }
        }
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = cardColor())) {
            Column(Modifier.padding(16.dp)) {
                Text("Service", fontWeight = FontWeight.SemiBold, color = txtColor())
                Text(
                    "Notification access required — enable Smartwatch in system settings.",
                    color = mutColor(), fontSize = 14.sp,
                )
                Spacer(Modifier.height(8.dp))
                ActChip("Open settings") {
                    val i = android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                    i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(i)
                    Toast.makeText(context, "Enable Smartwatch access", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}

// ───────────────────────── SETTINGS ─────────────────────────

@Composable
private fun SettingsScreen(app: SmartwatchApp, onOpenAdd: () -> Unit = {}) {
    val state by app.keepFit.state.collectAsState()
    val addr by app.settings.watchAddr.collectAsState()
    val context = LocalContext.current

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Settings", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = txtColor())
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = cardColor())) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Device", fontWeight = FontWeight.SemiBold, color = txtColor())
                Text(addr ?: "Not paired", color = mutColor())
                Text("State: ${state.name}", color = mutColor(), fontSize = 13.sp)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActChip("Scan") {
                        when {
                            addr != null -> {
                                ScanForWatch(app)
                                Toast.makeText(context, "Connecting to saved watch…", Toast.LENGTH_SHORT).show()
                            }
                            else -> onOpenAdd() // no device yet → satellite Add Device
                        }
                    }
                    ActChip("Disconnect") {
                        app.keepFit.disconnect()
                        Toast.makeText(context, "Disconnected", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = cardColor())) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Remote shutter", fontWeight = FontWeight.SemiBold, color = txtColor())
                val a11yOn = isShutterServiceEnabled(context)
                Text(
                    if (a11yOn) "System camera: ON — watch button injects volume shutter"
                    else "Enable accessibility so the watch can shoot the system camera",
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
    }
}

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
        add(android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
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
    android.widget.Toast.makeText(
        context,
        "Open Settings → Accessibility → Downloaded apps → Smartwatch",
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
