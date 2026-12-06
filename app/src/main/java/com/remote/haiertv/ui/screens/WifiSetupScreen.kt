package com.remote.haiertv.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.remote.haiertv.ui.PairUi
import com.remote.haiertv.ui.WifiSetupViewModel
import com.remote.haiertv.ui.components.SimpleTopBar

@Composable
fun WifiSetupScreen(
    initialHost: String,
    adbMode: Boolean,
    onBack: () -> Unit,
    onDone: () -> Unit,
    vm: WifiSetupViewModel = hiltViewModel(),
) {
    val found by vm.found.collectAsStateWithLifecycle()
    val scanning by vm.scanning.collectAsStateWithLifecycle()
    val ui by vm.ui.collectAsStateWithLifecycle()
    var manualIp by remember { mutableStateOf(initialHost) }
    val validIp = manualIp.trim().matches(Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")) || manualIp.trim().endsWith(".local")

    LaunchedEffect(Unit) {
        if (!adbMode) vm.scan()
        if (initialHost.isNotBlank() && !adbMode) vm.pair(initialHost, "Haier TV")
    }
    LaunchedEffect(ui) { if (ui is PairUi.Done) onDone() }

    Column(Modifier.fillMaxSize()) {
        SimpleTopBar(if (adbMode) "Add TV · ADB" else "Add TV · Wi-Fi", onBack) {
            if (!adbMode) IconButton(onClick = vm::scan) { Icon(Icons.Default.Refresh, "Scan again") }
        }
        LazyColumn(
            Modifier.fillMaxSize().widthIn(max = 640.dp).align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (adbMode) {
                item {
                    Text(
                        "For older Haier smart TVs: on the TV open Settings → About → press Build 7 times, then enable " +
                            "Developer options → USB/ADB debugging (network). Find the TV's IP in Settings → Network.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            } else {
                item {
                    Text("Make sure your phone and Haier TV are on the same Wi-Fi network.", style = MaterialTheme.typography.bodyMedium)
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("TVs found", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        if (scanning) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    }
                }
                if (found.isEmpty() && !scanning) item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                        Column(Modifier.padding(16.dp)) {
                            Text("TV not found", fontWeight = FontWeight.Bold)
                            Text("Turn the TV on, check it's on the same Wi-Fi, then scan again — or type its IP address below.")
                        }
                    }
                }
                items(found, key = { it.host }) { tv ->
                    Card(Modifier.fillMaxWidth().clickable { vm.pair(tv.host, tv.name) }) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Tv, null, Modifier.size(30.dp))
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(tv.name, fontWeight = FontWeight.SemiBold)
                                Text(tv.host, style = MaterialTheme.typography.bodySmall)
                            }
                            Text("Pair", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
            item {
                Text("Enter IP manually", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = manualIp, onValueChange = { manualIp = it.trim() }, singleLine = true,
                    label = { Text("TV IP address") }, placeholder = { Text("192.168.1.25") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { if (adbMode) vm.addAdb(manualIp.trim()) else vm.pair(manualIp.trim(), "Haier TV") },
                    enabled = validIp, modifier = Modifier.fillMaxWidth(),
                ) { Text(if (adbMode) "Connect via ADB" else "Connect & pair") }
            }
        }
    }

    when (val s = ui) {
        is PairUi.Working -> AlertDialog(
            onDismissRequest = {}, confirmButton = {}, dismissButton = { TextButton(onClick = vm::dismiss) { Text("Cancel") } },
            text = { Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(24.dp)); Spacer(Modifier.width(16.dp)); Text(s.text) } },
        )
        is PairUi.EnterCode -> CodeDialog(s, onSubmit = vm::submitCode, onCancel = vm::dismiss)
        is PairUi.Failed -> AlertDialog(
            onDismissRequest = vm::dismiss,
            icon = { Icon(Icons.Default.ErrorOutline, null) },
            title = { Text(if (s.message.startsWith("TV not found")) "TV not found" else "Pairing failed") },
            text = { Text(s.message) },
            confirmButton = { TextButton(onClick = vm::dismiss) { Text("OK") } },
        )
        else -> {}
    }
}

@Composable
private fun CodeDialog(s: PairUi.EnterCode, onSubmit: (String) -> Unit, onCancel: () -> Unit) {
    var code by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onCancel,
        icon = { Icon(Icons.Default.Pin, null) },
        title = { Text("Enter the code on your TV") },
        text = {
            Column {
                Text("${s.name} is showing a 6-character code.")
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = code,
                    onValueChange = { v -> code = v.uppercase().filter { it in "0123456789ABCDEF" }.take(6) },
                    singleLine = true, isError = s.error != null,
                    supportingText = { s.error?.let { Text(it) } },
                    textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 26.sp, letterSpacing = 6.sp, textAlign = TextAlign.Center),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, keyboardType = KeyboardType.Ascii),
                )
            }
        },
        confirmButton = { Button(onClick = { onSubmit(code) }, enabled = code.length == 6) { Text("Pair") } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}
