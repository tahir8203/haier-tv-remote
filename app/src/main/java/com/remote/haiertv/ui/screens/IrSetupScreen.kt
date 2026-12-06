package com.remote.haiertv.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.remote.haiertv.ui.IrSetupViewModel
import com.remote.haiertv.ui.IrSetupViewModel.Step
import com.remote.haiertv.ui.components.RoundKey
import com.remote.haiertv.ui.components.SimpleTopBar

@Composable
fun IrSetupScreen(
    onBack: () -> Unit,
    onDone: () -> Unit,
    onUseWifi: () -> Unit,
    onCustomCodes: () -> Unit,
    vm: IrSetupViewModel = hiltViewModel(),
) {
    val index by vm.index.collectAsStateWithLifecycle()
    val step by vm.step.collectAsStateWithLifecycle()
    LaunchedEffect(step) { if (step == Step.DONE) onDone() }

    Column(Modifier.fillMaxSize()) {
        SimpleTopBar("IR setup wizard", onBack)
        Column(
            Modifier.fillMaxSize().widthIn(max = 520.dp).align(Alignment.CenterHorizontally)
                .verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (!vm.hasEmitter) {
                Icon(Icons.Default.PortableWifiOff, null, Modifier.size(72.dp), tint = MaterialTheme.colorScheme.error)
                Text("No IR blaster", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    "This phone has no infrared emitter, so it can't send IR signals. " +
                        "If your Haier TV is an Android TV / Google TV, control it over Wi-Fi instead.",
                    textAlign = TextAlign.Center,
                )
                Button(onClick = onUseWifi, Modifier.fillMaxWidth()) { Icon(Icons.Default.Wifi, null); Spacer(Modifier.width(8.dp)); Text("Use Wi-Fi mode") }
                return@Column
            }
            val set = vm.sets.getOrNull(index)
            LinearProgressIndicator(progress = { (index + 1f) / vm.sets.size }, modifier = Modifier.fillMaxWidth())
            Text("Code set ${index + 1} of ${vm.sets.size}", style = MaterialTheme.typography.labelLarge)
            Text(set?.name ?: "", style = MaterialTheme.typography.titleMedium)

            when (step) {
                Step.POWER -> {
                    Text("1. Point the top of your phone at the TV.\n2. Tap Power below.\n3. Did the TV turn off or on?", textAlign = TextAlign.Center)
                    RoundKey(Icons.Default.PowerSettingsNew, description = "Send power", size = 96.dp, color = Color(0xFFE5484D), contentColor = Color.White) { vm.sendPower() }
                    Text("Tap Power", style = MaterialTheme.typography.labelMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = vm::notResponded, modifier = Modifier.weight(1f)) { Text("Didn't respond") }
                        Button(onClick = vm::responded, modifier = Modifier.weight(1f)) { Text("TV responded") }
                    }
                }
                Step.CONFIRM_VOLUME -> {
                    Text("Great! Let's confirm. If the TV is off, turn it back on with Power first, then tap Volume +.", textAlign = TextAlign.Center)
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        RoundKey(Icons.Default.PowerSettingsNew, description = "Send power", size = 72.dp, color = Color(0xFFE5484D), contentColor = Color.White) { vm.sendPower() }
                        RoundKey(Icons.AutoMirrored.Filled.VolumeUp, description = "Send volume up", size = 72.dp) { vm.sendVolume() }
                    }
                    Text("Did the volume go up?")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = vm::notResponded, modifier = Modifier.weight(1f)) { Text("No, try next") }
                        Button(onClick = { vm.confirmed() }, modifier = Modifier.weight(1f)) { Text("Yes, save") }
                    }
                }
                Step.ALL_FAILED -> {
                    Icon(Icons.Default.SearchOff, null, Modifier.size(64.dp))
                    Text("None of the built-in Haier code sets worked.", fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Text(
                        "Newer Haier Android/Google TVs are best controlled over Wi-Fi. " +
                            "You can also paste codes for your model (NEC, raw or Pronto) in Custom codes.",
                        textAlign = TextAlign.Center,
                    )
                    Button(onClick = onUseWifi, Modifier.fillMaxWidth()) { Text("Use Wi-Fi mode") }
                    OutlinedButton(onClick = onCustomCodes, Modifier.fillMaxWidth()) { Text("Custom codes") }
                    TextButton(onClick = vm::restart) { Text("Start over") }
                }
                Step.DONE -> CircularProgressIndicator()
            }
        }
    }
}

