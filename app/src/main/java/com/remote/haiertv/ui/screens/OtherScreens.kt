package com.remote.haiertv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.remote.haiertv.BuildConfig
import com.remote.haiertv.core.ControlMode
import com.remote.haiertv.core.RemoteKey
import com.remote.haiertv.core.TV_APPS
import com.remote.haiertv.data.ThemeMode
import com.remote.haiertv.ui.RemoteViewModel
import com.remote.haiertv.ui.SettingsViewModel
import com.remote.haiertv.ui.components.RoundKey
import com.remote.haiertv.ui.components.SimpleTopBar
import kotlin.math.abs

/** Swipe = direction, tap = OK. Works best in Wi-Fi mode (also sends IR arrows in IR mode). */
@Composable
fun TouchpadScreen(onBack: () -> Unit, vm: RemoteViewModel = hiltViewModel()) {
    val mode by vm.mode.collectAsStateWithLifecycle()
    var lastDir by remember { mutableStateOf<RemoteKey?>(null) }
    Column(Modifier.fillMaxSize()) {
        SimpleTopBar("Touchpad", onBack)
        if (mode == ControlMode.IR) {
            Text("Tip: the touchpad is designed for Wi-Fi mode.", color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp), fontSize = 13.sp)
        }
        Box(
            Modifier
                .padding(16.dp)
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(28.dp))
                .pointerInput(Unit) { detectTapGestures(onTap = { lastDir = RemoteKey.OK; vm.press(RemoteKey.OK) }) }
                .pointerInput(Unit) {
                    var acc = Offset.Zero
                    val step = 70.dp.toPx()
                    detectDragGestures(onDragStart = { acc = Offset.Zero }) { change, drag ->
                        change.consume()
                        acc += drag
                        val key = when {
                            abs(acc.x) > step && abs(acc.x) > abs(acc.y) -> if (acc.x > 0) RemoteKey.RIGHT else RemoteKey.LEFT
                            abs(acc.y) > step -> if (acc.y > 0) RemoteKey.DOWN else RemoteKey.UP
                            else -> null
                        }
                        if (key != null) { lastDir = key; vm.press(key); acc = Offset.Zero }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.TouchApp, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Swipe to move · Tap for OK", color = MaterialTheme.colorScheme.onSurfaceVariant)
                lastDir?.let { Text(it.label, fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.padding(top = 8.dp)) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(16.dp, 0.dp, 16.dp, 20.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            RoundKey(Icons.AutoMirrored.Filled.ArrowBack, description = "Back") { vm.press(RemoteKey.BACK) }
            RoundKey(Icons.Default.Home, description = "Home") { vm.press(RemoteKey.HOME) }
            RoundKey(Icons.Default.PlayArrow, description = "Play / Pause") { vm.press(RemoteKey.PLAY_PAUSE) }
            RoundKey(Icons.AutoMirrored.Filled.VolumeDown, description = "Volume down", onRepeat = { vm.repeat(RemoteKey.VOL_DOWN) }) { vm.press(RemoteKey.VOL_DOWN) }
            RoundKey(Icons.AutoMirrored.Filled.VolumeUp, description = "Volume up", onRepeat = { vm.repeat(RemoteKey.VOL_UP) }) { vm.press(RemoteKey.VOL_UP) }
        }
    }
}

@Composable
fun AppsScreen(onBack: () -> Unit, vm: RemoteViewModel = hiltViewModel()) {
    val mode by vm.mode.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        SimpleTopBar("Apps", onBack)
        if (mode == ControlMode.IR) {
            Card(Modifier.padding(16.dp, 0.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Text("One-tap app launch needs Wi-Fi mode. Switch the mode on the remote screen.", Modifier.padding(14.dp))
            }
        }
        LazyVerticalGrid(
            GridCells.Adaptive(150.dp),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(TV_APPS, key = { it.name }) { app ->
                Card(
                    Modifier.fillMaxWidth().height(96.dp).clickable { vm.launch(app) },
                    colors = CardDefaults.cardColors(containerColor = Color(app.color)),
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(app.name, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(onBack: () -> Unit, onIrSetup: () -> Unit, onCustomCodes: () -> Unit, vm: SettingsViewModel = hiltViewModel()) {
    val vibrate by vm.vibrate.collectAsStateWithLifecycle()
    val autoRepeat by vm.autoRepeat.collectAsStateWithLifecycle()
    val theme by vm.theme.collectAsStateWithLifecycle()
    val irSet by vm.irSetName.collectAsStateWithLifecycle()
    var confirmRemove by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        SimpleTopBar("Settings", onBack)
        Column(Modifier.fillMaxSize().widthIn(max = 640.dp).align(Alignment.CenterHorizontally).verticalScroll(rememberScrollState())) {
            Section("Feedback")
            ListItem(
                headlineContent = { Text("Vibrate on key press") },
                leadingContent = { Icon(Icons.Default.Vibration, null) },
                trailingContent = { Switch(vibrate, vm::setVibrate) },
            )
            ListItem(
                headlineContent = { Text("Auto-repeat on long press") },
                supportingContent = { Text("Volume, channel and arrows repeat while held") },
                leadingContent = { Icon(Icons.Default.Repeat, null) },
                trailingContent = { Switch(autoRepeat, vm::setAutoRepeat) },
            )
            Section("Appearance")
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { t ->
                    FilterChip(selected = theme == t, onClick = { vm.setTheme(t) },
                        label = { Text(t.name.lowercase().replaceFirstChar { it.uppercase() }) })
                }
            }
            Section("Infrared")
            ListItem(
                headlineContent = { Text("IR code set") },
                supportingContent = { Text(if (vm.hasIr) irSet else "No IR blaster on this phone") },
                leadingContent = { Icon(Icons.Default.SettingsRemote, null) },
                modifier = Modifier.clickable(onClick = onIrSetup),
            )
            ListItem(
                headlineContent = { Text("Custom codes") },
                supportingContent = { Text("Edit or paste raw codes per button") },
                leadingContent = { Icon(Icons.Default.Code, null) },
                modifier = Modifier.clickable(onClick = onCustomCodes),
            )
            ListItem(
                headlineContent = { Text("Reset IR code set") },
                leadingContent = { Icon(Icons.Default.RestartAlt, null) },
                modifier = Modifier.clickable { vm.resetIr() },
            )
            Section("TVs")
            ListItem(
                headlineContent = { Text("Remove all saved TVs") },
                supportingContent = { Text("Also deletes this phone's pairing certificate") },
                leadingContent = { Icon(Icons.Default.DeleteForever, null, tint = MaterialTheme.colorScheme.error) },
                modifier = Modifier.clickable { confirmRemove = true },
            )
            Section("About")
            ListItem(headlineContent = { Text("About") }, leadingContent = { Icon(Icons.Default.Info, null) }, modifier = Modifier.clickable { showAbout = true })
            ListItem(headlineContent = { Text("Privacy policy") }, leadingContent = { Icon(Icons.Default.PrivacyTip, null) }, modifier = Modifier.clickable { showPrivacy = true })
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmRemove) AlertDialog(
        onDismissRequest = { confirmRemove = false },
        title = { Text("Remove all saved TVs?") },
        text = { Text("Wi-Fi TVs will need to be paired again.") },
        confirmButton = { TextButton(onClick = { vm.removeTvs(); confirmRemove = false }) { Text("Remove") } },
        dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Cancel") } },
    )
    if (showAbout) AlertDialog(
        onDismissRequest = { showAbout = false },
        title = { Text("Haier TV Remote ${BuildConfig.VERSION_NAME}") },
        text = {
            Text(
                "Phone remote for Haier TVs.\n\n• IR: NEC protocol through the phone's IR blaster. " +
                    "Codes from Flipper-IRDB (community IR database).\n• Wi-Fi: Android TV Remote protocol v2 " +
                    "(Haier Android TV / Google TV).\n• ADB over network for older Haier smart TVs.\n\n" +
                    "Not affiliated with or endorsed by Haier."
            )
        },
        confirmButton = { TextButton(onClick = { showAbout = false }) { Text("OK") } },
    )
    if (showPrivacy) AlertDialog(
        onDismissRequest = { showPrivacy = false },
        title = { Text("Privacy policy") },
        text = {
            Text(
                "This app does not collect, store on servers, or share any personal data. " +
                    "It talks only to TVs on your local network. Saved TVs, settings and the pairing " +
                    "certificate stay on this phone. The microphone is used only while you use voice search; " +
                    "speech is processed by your phone's speech recognition service and the resulting text is sent to your TV."
            )
        },
        confirmButton = { TextButton(onClick = { showPrivacy = false }) { Text("OK") } },
    )
}

@Composable
private fun Section(title: String) {
    Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 4.dp))
}
