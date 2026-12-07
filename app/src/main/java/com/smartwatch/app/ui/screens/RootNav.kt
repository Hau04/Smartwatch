package com.smartwatch.app.ui.screens

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartwatch.app.SmartwatchApp
import com.smartwatch.app.ble.LinkState
import com.smartwatch.app.ble.Packets

private data class Tab(val label: String, val icon: ImageVector)

@Composable
fun RootNav(app: SmartwatchApp) {
    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        Tab("Home", Icons.Filled.Home),
        Tab("Health", Icons.Filled.Favorite),
        Tab("Notify", Icons.Filled.Notifications),
        Tab("Settings", Icons.Filled.Settings),
    )

    Column(Modifier.fillMaxSize()) {
        when (tab) {
            0 -> HomeScreen(app)
            1 -> HealthScreen(app)
            2 -> NotifyScreen(app)
            3 -> SettingsScreen(app)
        }
        NavigationBar(containerColor = com.smartwatch.app.ui.theme.Bg1) {
            tabs.forEachIndexed { i, t ->
                NavigationBarItem(
                    selected = tab == i,
                    onClick = { tab = i },
                    icon = { Icon(t.icon, t.label) },
                    label = { Text(t.label) },
                )
            }
        }
    }
}

@Composable
private fun HomeScreen(app: SmartwatchApp) {
    val state by app.keepFit.state.collectAsState()
    val batt by app.keepFit.battery.collectAsState()
    val hr by app.keepFit.hrBpm.collectAsState()
    val mask by app.keepFit.featureMask.collectAsState()

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Smartwatch", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Card(colors = CardDefaults.cardColors(containerColor = com.smartwatch.app.ui.theme.Bg1)) {
            Column(Modifier.padding(16.dp)) {
                Text("Link", color = com.smartwatch.app.ui.theme.TextMuted, fontSize = 13.sp)
                Text(
                    state.name + if (state == LinkState.READY) " · GTR Mini" else "",
                    fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Stat("Battery", batt?.let { "$it%" } ?: "—")
                    Stat("HR", hr?.let { "$it bpm" } ?: "—")
                    Stat("Features", mask?.let { "0x${it.toString(16)}" } ?: "—")
                }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = com.smartwatch.app.ui.theme.Bg1)) {
            Column(Modifier.padding(16.dp)) {
                Text("Quick actions", color = com.smartwatch.app.ui.theme.TextMuted, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActChip("Find watch") { app.keepFit.sendAsync(Packets.findPhone(3)) }
                    ActChip("Sync time") {
                        val tz = java.util.TimeZone.getDefault()
                        val h = tz.getOffset(System.currentTimeMillis()) / 3_600_000
                        app.keepFit.sendAsync(Packets.timeSync(System.currentTimeMillis() / 1000, h))
                    }
                    ActChip("Reconnect") {
                        app.settings.watchAddr.value?.let { app.keepFit.connect(it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column {
        Text(label, color = com.smartwatch.app.ui.theme.TextMuted, fontSize = 12.sp)
        Text(value, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
    }
}

@Composable
private fun ActChip(label: String, onClick: () -> Unit) {
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
            stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow,
        ),
        label = "chipScale",
    )
    val elevation by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (pressed) 1.dp else 5.dp,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
            stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow,
        ),
        label = "chipElev",
    )
    val bg = if (pressed) {
        com.smartwatch.app.ui.theme.AccentCyan.copy(alpha = 0.35f)
    } else {
        com.smartwatch.app.ui.theme.AccentCyan.copy(alpha = 0.16f)
    }
    Box(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                // subtle 3D “lift” while idle, flatten on press
                shadowElevation = if (pressed) 2f else 10f
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin.Center
            }
            .shadow(
                elevation = elevation,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                ambientColor = androidx.compose.ui.graphics.Color.Black,
                spotColor = androidx.compose.ui.graphics.Color.Black,
            )
            .background(
                color = bg,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
            )
            .border(
                width = 1.dp,
                color = if (pressed) {
                    com.smartwatch.app.ui.theme.AccentCyan.copy(alpha = 0.7f)
                } else {
                    com.smartwatch.app.ui.theme.AccentCyan.copy(alpha = 0.35f)
                },
                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
            )
            .clickable(
                interactionSource = interaction,
                indication = androidx.compose.foundation.LocalIndication.current,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        Text(
            label,
            color = com.smartwatch.app.ui.theme.AccentCyan,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun HealthScreen(app: SmartwatchApp) {
    val hrOn by app.settings.hrEnabled.collectAsState()
    val hr by app.keepFit.hrBpm.collectAsState()
    val goal by app.settings.goal.collectAsState()

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Health", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Card(colors = CardDefaults.cardColors(containerColor = com.smartwatch.app.ui.theme.Bg1)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Heart rate", fontWeight = FontWeight.SemiBold)
                    Text(
                        // interval ignored by firmware — on/off only
                        if (hrOn) "Auto monitoring on (hourly)" else "Off",
                        color = com.smartwatch.app.ui.theme.TextMuted, fontSize = 13.sp,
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
        Card(colors = CardDefaults.cardColors(containerColor = com.smartwatch.app.ui.theme.Bg1)) {
            Column(Modifier.padding(16.dp)) {
                Text("Live", color = com.smartwatch.app.ui.theme.TextMuted, fontSize = 13.sp)
                Text(hr?.let { "$it bpm" } ?: "—", fontSize = 32.sp, fontWeight = FontWeight.Bold)
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = com.smartwatch.app.ui.theme.Bg1)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Step goal: $goal")
                ActChip("Push goal") { app.keepFit.sendAsync(Packets.stepGoal(goal)) }
            }
        }
    }
}

@Composable
private fun NotifyScreen(app: SmartwatchApp) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Notifications", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Card(colors = CardDefaults.cardColors(containerColor = com.smartwatch.app.ui.theme.Bg1)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("WhatsApp", fontWeight = FontWeight.SemiBold)
                Text(
                    "• Stickers → “sent a sticker” (not “send a sticker”)\n" +
                        "• Photos / voice / video → readable phrase\n" +
                        "• WhatsApp calls → watch accept/decline UI (0x43), same as phone calls",
                    color = com.smartwatch.app.ui.theme.TextMuted, fontSize = 14.sp, lineHeight = 20.sp,
                )
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = com.smartwatch.app.ui.theme.Bg1)) {
            Column(Modifier.padding(16.dp)) {
                Text("Service", fontWeight = FontWeight.SemiBold)
                Text(
                    "Notification access required — enable Smartwatch in system settings.",
                    color = com.smartwatch.app.ui.theme.TextMuted, fontSize = 14.sp,
                )
                Spacer(Modifier.height(8.dp))
                ActChip("Open settings") {
                    app.let {
                        val i = android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                        i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        it.startActivity(i)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(app: SmartwatchApp) {
    val state by app.keepFit.state.collectAsState()
    val addr by app.settings.watchAddr.collectAsState()

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Settings", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Card(colors = CardDefaults.cardColors(containerColor = com.smartwatch.app.ui.theme.Bg1)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Device", fontWeight = FontWeight.SemiBold)
                Text(addr ?: "Not paired", color = com.smartwatch.app.ui.theme.TextMuted)
                Text("State: ${state.name}", color = com.smartwatch.app.ui.theme.TextMuted, fontSize = 13.sp)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActChip("Scan") { ScanForWatch(app) }
                    ActChip("Disconnect") { app.keepFit.disconnect() }
                }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = com.smartwatch.app.ui.theme.Bg1)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Remote shutter", fontWeight = FontWeight.SemiBold)
                val a11yOn = isShutterServiceEnabled(app)
                Text(
                    if (a11yOn) "System camera: ON — watch button injects volume shutter"
                    else "Enable accessibility so the watch can shoot the system camera",
                    color = com.smartwatch.app.ui.theme.TextMuted,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActChip("Open camera") {
                        val i = android.content.Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
                        i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        app.startActivity(i)
                        app.keepFit.sendAsync(Packets.camera(true))
                    }
                    ActChip(if (a11yOn) "Accessibility ✓" else "Enable shutter") {
                        val i = android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
                        i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        app.startActivity(i)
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
    val cls = "$pkg/com.smartwatch.app.camera.CameraShutterService"
    return flat.split(':').any { it.equals(cls, ignoreCase = true) || it.startsWith("$pkg/") && it.contains("CameraShutterService") }
}

// Scan placeholder — real BLE scan wired in ScanViewModel next PR
private fun ScanForWatch(app: SmartwatchApp) {
    // MVP: reconnect to saved address; full scanner UI follows in PR #2
    app.settings.watchAddr.value?.let { app.keepFit.connect(it) }
}
