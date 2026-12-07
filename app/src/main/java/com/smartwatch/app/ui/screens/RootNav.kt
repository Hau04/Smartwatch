package com.smartwatch.app.ui.screens

import android.app.Activity
import android.graphics.Color as AndroidColor
import android.widget.Toast
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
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

    Column(Modifier.fillMaxSize().background(if (dark) DarkBg0 else Bg0)) {
        when (tab) {
            0 -> HomeScreen(app, onOpenTab = { tab = it })
            1 -> HealthScreen(app)
            2 -> NotifyScreen(app)
            3 -> SettingsScreen(app)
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
}

// ───────────────────────── HOME (Baseus layout) ─────────────────────────

@Composable
private fun HomeScreen(app: SmartwatchApp, onOpenTab: (Int) -> Unit) {
    val state by app.keepFit.state.collectAsState()
    val batt by app.keepFit.battery.collectAsState()
    val hr by app.keepFit.hrBpm.collectAsState()
    val mask by app.keepFit.featureMask.collectAsState()
    val addr by app.settings.watchAddr.collectAsState()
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
                        .clickable { onOpenTab(3) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("+", fontSize = 24.sp, fontWeight = FontWeight.Medium, color = txt)
                }
            }

            // Device title
            Text(
                text = when (state) {
                    LinkState.READY -> "GTR Mini"
                    LinkState.CONNECTING -> "Connecting…"
                    else -> addr?.let { "GTR Mini" } ?: "No device"
                },
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                color = txt,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            Text(
                text = when (state) {
                    LinkState.READY -> "Connected · ready"
                    LinkState.CONNECTING -> "Pairing, hold watch nearby"
                    else -> "Tap Reconnect to link your watch"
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
                                "Bass GTR Mini",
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
                                addr != null -> {
                                    app.keepFit.connect(addr!!)
                                    toast("Connecting to watch…")
                                }
                                else -> {
                                    onOpenTab(3) // Settings → Scan
                                    toast("No saved address — Scan in Settings")
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            // ── Quick stats strip ──
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StatCard("Battery", batt?.let { "$it%" } ?: "—", Modifier.weight(1f))
                StatCard("Heart rate", hr?.let { "$it bpm" } ?: "—", Modifier.weight(1f))
                StatCard("Features", mask?.let { "0x${it.toString(16)}" } ?: "—", Modifier.weight(1f))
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

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    val dark = isSystemInDarkTheme()
    val mut = if (dark) DarkTextMuted else TextMuted
    val txt = if (dark) DarkTextPrimary else TextPrimary
    val card = if (dark) DarkBg1 else Color.White
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = card),
        elevation = CardDefaults.cardElevation(defaultElevation = if (dark) 0.dp else 1.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(label, color = mut, fontSize = 12.sp)
            Spacer(Modifier.height(4.dp))
            Text(value, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = txt, maxLines = 1)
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
                        if (hrOn) "Auto monitoring on (hourly)" else "Off",
                        color = mutColor(), fontSize = 13.sp,
                    )
                }
                Switch(
                    checked = hrOn,
                    onCheckedChange = { v ->
                        app.settings.setHrEnabled(v)
                        app.keepFit.sendAsync(Packets.autoHr(v, 60))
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
private fun SettingsScreen(app: SmartwatchApp) {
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
                        ScanForWatch(app)
                        Toast.makeText(context, "Scanning / connecting…", Toast.LENGTH_SHORT).show()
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
                        val i = android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
                        i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(i)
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
