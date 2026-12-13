package com.remote.haiertv.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.remote.haiertv.core.ControlMode
import com.remote.haiertv.data.TvDevice
import com.remote.haiertv.ui.HomeViewModel
import com.remote.haiertv.ui.components.ModeSwitch
import com.remote.haiertv.ui.components.SimpleTopBar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenRemote: () -> Unit,
    onAddWifi: (adb: Boolean) -> Unit,
    onAddIr: () -> Unit,
    onSettings: () -> Unit,
    onOpenProjector: () -> Unit,
    onAddProjector: () -> Unit,
    vm: HomeViewModel = hiltViewModel(),
) {
    val tvs by vm.tvs.collectAsStateWithLifecycle()
    val mode by vm.mode.collectAsStateWithLifecycle()
    val active by vm.activeTv.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<TvDevice?>(null) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            SimpleTopBar("Haier TV Remote", null) {
                ModeSwitch(mode, vm::setMode)
                IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "Settings") }
            }
            LazyColumn(
                Modifier.fillMaxSize().widthIn(max = 640.dp).align(Alignment.CenterHorizontally),
                contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!vm.controller.hasIrEmitter) item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Warning, null)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("No IR blaster", fontWeight = FontWeight.Bold)
                                Text("This phone has no infrared emitter. Control your Haier Android/Google TV over Wi-Fi instead.")
                            }
                        }
                        TextButton(onClick = { onAddWifi(false) }, modifier = Modifier.padding(start = 8.dp, bottom = 4.dp)) { Text("Use Wi-Fi mode") }
                    }
                }
                item {
                    BigAction(Icons.Default.Gamepad, "Open remote", "Use the remote with the current mode") { onOpenRemote() }
                }
                item {
                    // Always offer a quick IR remote even with no saved TV (IR needs no pairing).
                    if (vm.controller.hasIrEmitter && tvs.none { it.mode == ControlMode.IR.name }) {
                        BigAction(Icons.Default.SettingsRemote, "Set up IR remote", "Point your phone at the TV and find the working code set") { onAddIr() }
                    }
                }
                item {
                    if (tvs.none { it.isProjector }) {
                        BigAction(Icons.Default.Videocam, "Epson projector remote", "Control your projector by IR or over LAN / Wi-Fi (no pointing)") { onAddProjector() }
                    }
                }
                if (tvs.isEmpty()) item {
                    BigAction(Icons.Default.Wifi, "Connect over Wi-Fi", "For Haier Android TV / Google TV on the same network") { onAddWifi(false) }
                } else {
                    item { Text("My devices", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
                    items(tvs, key = { it.id }) { tv ->
                        TvCard(tv, selected = active?.id == tv.id, onClick = { vm.open(tv, if (tv.isProjector) onOpenProjector else onOpenRemote) }, onDelete = { confirmDelete = tv })
                    }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { showAdd = true },
            icon = { Icon(Icons.Default.Add, null) },
            text = { Text("Add device") },
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
        )
    }

    if (showAdd) {
        ModalBottomSheet(onDismissRequest = { showAdd = false }) {
            Column(Modifier.padding(16.dp, 0.dp, 16.dp, 32.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Add a device", style = MaterialTheme.typography.titleLarge)
                BigAction(Icons.Default.Wifi, "Wi-Fi scan", "Haier Android TV / Google TV — pair with on-screen code") { showAdd = false; onAddWifi(false) }
                BigAction(Icons.Default.SettingsRemote, "IR setup", "Any Haier TV — needs a phone with IR blaster") { showAdd = false; onAddIr() }
                BigAction(Icons.Default.DeveloperMode, "ADB over network", "Older Haier smart TVs with developer mode (port 5555)") { showAdd = false; onAddWifi(true) }
                BigAction(Icons.Default.Videocam, "Epson projector", "IR blaster or LAN/Wi-Fi control (ESC/VP.net)") { showAdd = false; onAddProjector() }
            }
        }
    }
    confirmDelete?.let { tv ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Remove ${tv.name}?") },
            text = { Text("You can add it again later.") },
            confirmButton = { TextButton(onClick = { vm.delete(tv); confirmDelete = null }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun TvCard(tv: TvDevice, selected: Boolean, onClick: () -> Unit, onDelete: () -> Unit) {
    val icon = when {
        tv.isProjector -> Icons.Default.Videocam
        tv.mode == "IR" -> Icons.Default.SettingsRemote
        tv.mode == "ADB" -> Icons.Default.DeveloperMode
        else -> Icons.Default.Tv
    }
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(32.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(tv.name, fontWeight = FontWeight.SemiBold)
                Text(
                    (if (tv.isProjector) "Projector · " else "") +
                        when (tv.mode) { "IR" -> "Infrared"; "ADB" -> "ADB · ${tv.host}"; else -> (if (tv.isProjector) "LAN · " else "Wi-Fi · ") + tv.host },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            IconButton(onClick = onDelete) { Icon(Icons.Default.DeleteOutline, "Remove") }
            Icon(Icons.Default.ChevronRight, null)
        }
    }
}

@Composable
fun BigAction(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(30.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.Default.ChevronRight, null)
        }
    }
}
