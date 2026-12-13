package com.remote.haiertv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.automirrored.filled.ArrowLeft
import androidx.compose.material.icons.automirrored.filled.ArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.remote.haiertv.core.ControlMode
import com.remote.haiertv.projector.EpsonKey
import com.remote.haiertv.projector.ProjectorNetState
import com.remote.haiertv.ui.ProjectorSetupViewModel
import com.remote.haiertv.ui.ProjectorViewModel
import com.remote.haiertv.ui.components.Pressable
import com.remote.haiertv.ui.components.SimpleTopBar

// Colours taken from the Epson projector remote.
private val Body = Color(0xFFE9EAEC)
private val TopPanel = Color(0xFF1E2329)
private val KeyCap = Color(0xFFFAFAFB)
private val KeyText = Color(0xFF2B2F36)
private val Digit = Color(0xFF1F8FD6)
private val PowerBlue = Color(0xFF1C9BE6)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectorRemoteScreen(onBack: () -> Unit, onSettings: () -> Unit, vm: ProjectorViewModel = hiltViewModel()) {
    val mode by vm.mode.collectAsStateWithLifecycle()
    val net by vm.netState.collectAsStateWithLifecycle()
    val device by vm.device.collectAsStateWithLifecycle()
    val num by vm.numMode.collectAsStateWithLifecycle()
    val autoRepeat by vm.autoRepeat.collectAsStateWithLifecycle()
    val rep: (EpsonKey) -> (() -> Unit)? = { k -> if (autoRepeat && k.repeatable) ({ vm.repeat(k) }) else null }

    Column(Modifier.fillMaxSize()) {
        SimpleTopBar(device?.name ?: "Epson projector", onBack) {
            IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "Settings") }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            ProjectorStatus(mode, net, vm::reconnect)
            Spacer(Modifier.weight(1f))
            SingleChoiceSegmentedButtonRow {
                SegmentedButton(mode == ControlMode.IR, { vm.setMode(ControlMode.IR) }, SegmentedButtonDefaults.itemShape(0, 2),
                    icon = { Icon(Icons.Default.SettingsRemote, null) }) { Text("IR") }
                SegmentedButton(mode != ControlMode.IR, { vm.setMode(ControlMode.WIFI) }, SegmentedButtonDefaults.itemShape(1, 2),
                    icon = { Icon(Icons.Default.Lan, null) }) { Text("LAN") }
            }
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 400.dp).fillMaxWidth().padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(topStart = 40.dp, topEnd = 40.dp, bottomStart = 56.dp, bottomEnd = 56.dp))
                    .background(Body)
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // ---- Dark top panel: Power, Source Search, HDMI, Computer, USB, LAN
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 14.dp, bottomEnd = 14.dp))
                    .background(TopPanel).padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                        EpKey(EpsonKey.POWER, vm::press, color = PowerBlue, icon = Icons.Default.PowerSettingsNew, iconTint = Color.White)
                        Labeled("Source Search", Color.White) { EpKey(EpsonKey.SOURCE_SEARCH, vm::press) }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Labeled("HDMI", Color.White) { EpKey(EpsonKey.HDMI, vm::press) }
                        Labeled("Computer", Color.White) { EpKey(EpsonKey.COMPUTER, vm::press) }
                        Labeled("USB", Color.White) { EpKey(EpsonKey.USB, vm::press) }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Labeled("LAN", Color.White) { EpKey(EpsonKey.LAN, vm::press) }
                    }
                }
                Spacer(Modifier.height(14.dp))
                // ---- Number pad
                listOf(listOf(1, 2, 3), listOf(4, 5, 6), listOf(7, 8, 9)).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        row.forEach { n -> EpKey(EpsonKey.digit(n), vm::press, text = "$n", textColor = Digit) }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
                    Pressable(Modifier.size(72.dp, 32.dp), RoundedCornerShape(8.dp), if (num) Digit else KeyCap, "Num", vm::toggleNum) {
                        Text("Num", color = if (num) Color.White else Digit, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    Labeled("Auto", KeyText) {
                        Pressable(Modifier.size(72.dp, 32.dp), RoundedCornerShape(8.dp), KeyCap, if (num) "0" else "Auto", vm::zeroOrAuto) {
                            Text("0/All", color = Digit, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                    Box(Modifier.border(1.5.dp, KeyText, RoundedCornerShape(10.dp)).padding(2.dp)) {
                        EpKey(EpsonKey.ID, vm::press, text = "ID", textColor = Digit)
                    }
                }
                if (num) Text("Num is on: 0/All sends 0", color = Digit, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                Spacer(Modifier.height(12.dp))

                // ---- Menu / Esc, D-pad with Enter, User / Default
                Box(Modifier.fillMaxWidth().height(230.dp)) {
                    Labeled("Menu", KeyText, Modifier.align(Alignment.TopStart)) { RoundEp(EpsonKey.MENU, vm::press) }
                    Labeled("Esc", KeyText, Modifier.align(Alignment.TopEnd)) { RoundEp(EpsonKey.ESC, vm::press) }
                    Labeled("User", KeyText, Modifier.align(Alignment.BottomStart)) { RoundEp(EpsonKey.USER, vm::press) }
                    Labeled("Default", KeyText, Modifier.align(Alignment.BottomEnd)) { RoundEp(EpsonKey.DEFAULT, vm::press) }
                    EpsonDPad(Modifier.align(Alignment.Center), vm::press, rep)
                }
                Spacer(Modifier.height(12.dp))

                // ---- Color Mode / Aspect · E-Zoom · Volume
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Color Mode", color = KeyText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        EpKey(EpsonKey.COLOR_MODE, vm::press)
                        Spacer(Modifier.height(10.dp))
                        EpKey(EpsonKey.ASPECT, vm::press)
                        Text("Aspect", color = KeyText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    PairBox("E-Zoom") {
                        EpKey(EpsonKey.ZOOM_IN, vm::press, icon = Icons.Default.ZoomIn, onRepeat = rep(EpsonKey.ZOOM_IN), width = 64.dp)
                        Spacer(Modifier.height(8.dp))
                        EpKey(EpsonKey.ZOOM_OUT, vm::press, icon = Icons.Default.ZoomOut, onRepeat = rep(EpsonKey.ZOOM_OUT), width = 64.dp)
                    }
                    PairBox("Volume") {
                        EpKey(EpsonKey.VOL_UP, vm::press, icon = Icons.AutoMirrored.Filled.VolumeUp, onRepeat = rep(EpsonKey.VOL_UP), width = 64.dp)
                        Spacer(Modifier.height(8.dp))
                        EpKey(EpsonKey.VOL_DOWN, vm::press, icon = Icons.AutoMirrored.Filled.VolumeDown, onRepeat = rep(EpsonKey.VOL_DOWN), width = 64.dp)
                    }
                }
                Spacer(Modifier.height(14.dp))
                // ---- A/V Mute · Split · Freeze, Home
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) { EpKey(EpsonKey.AV_MUTE, vm::press); Text("A/V Mute", color = KeyText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) { EpKey(EpsonKey.SPLIT, vm::press); Text("Split", color = KeyText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        EpKey(EpsonKey.FREEZE, vm::press)
                        Text("Freeze", color = KeyText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        EpKey(EpsonKey.HOME, vm::press, icon = Icons.Default.Home)
                        Text("Home", color = KeyText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text("EPSON", color = KeyText, fontWeight = FontWeight.Black, fontSize = 24.sp, letterSpacing = 2.sp)
                Box(Modifier.clip(RoundedCornerShape(4.dp)).background(TopPanel).padding(horizontal = 18.dp, vertical = 2.dp)) {
                    Text("Projector", color = Color.White, fontSize = 12.sp)
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun ProjectorStatus(mode: ControlMode, net: ProjectorNetState, onRetry: () -> Unit) {
    val (text, color) = when {
        mode == ControlMode.IR -> "IR blaster" to Color(0xFF30A46C)
        net is ProjectorNetState.Connected -> "LAN connected" to Color(0xFF30A46C)
        net is ProjectorNetState.Connecting -> "Connecting…" to Color(0xFFF5A524)
        net is ProjectorNetState.Error -> net.message to Color(0xFFE5484D)
        else -> "Not connected" to Color(0xFF8B949E)
    }
    val retry = mode != ControlMode.IR && net !is ProjectorNetState.Connected && net !is ProjectorNetState.Connecting
    AssistChip(
        onClick = { if (retry) onRetry() },
        label = { Text(text, maxLines = 1, fontSize = 12.sp, modifier = Modifier.widthIn(max = 170.dp)) },
        leadingIcon = { Box(Modifier.size(9.dp).clip(CircleShape).background(color)) },
        trailingIcon = if (retry) ({ Icon(Icons.Default.Refresh, null, Modifier.size(16.dp)) }) else null,
    )
}

@Composable
private fun Labeled(label: String, color: Color, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        content()
    }
}

@Composable
private fun PairBox(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.width(92.dp).border(1.5.dp, TopPanel, RoundedCornerShape(8.dp)).clip(RoundedCornerShape(8.dp)), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().background(TopPanel).padding(vertical = 2.dp, horizontal = 10.dp), contentAlignment = Alignment.Center) {
            Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, content = content)
    }
}

@Composable
private fun EpKey(
    key: EpsonKey,
    press: (EpsonKey) -> Unit,
    text: String? = null,
    textColor: Color = KeyText,
    icon: ImageVector? = null,
    iconTint: Color = KeyText,
    color: Color = KeyCap,
    width: Dp = 72.dp,
    onRepeat: (() -> Unit)? = null,
) {
    Pressable(Modifier.size(width, 32.dp), RoundedCornerShape(8.dp), color, key.label, { press(key) }, onRepeat) {
        when {
            icon != null -> Icon(icon, null, tint = iconTint, modifier = Modifier.size(20.dp))
            text != null -> Text(text, color = textColor, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
    }
}

@Composable
private fun RoundEp(key: EpsonKey, press: (EpsonKey) -> Unit) {
    Pressable(Modifier.size(46.dp), CircleShape, KeyCap, key.label, { press(key) }) {}
}

/** Four arrow keys around a round Enter key, like the Epson remote. */
@Composable
private fun EpsonDPad(modifier: Modifier, press: (EpsonKey) -> Unit, rep: (EpsonKey) -> (() -> Unit)?) {
    Box(modifier.size(190.dp)) {
        val tint = KeyText
        Pressable(Modifier.size(96.dp, 44.dp).align(Alignment.TopCenter), RoundedCornerShape(50), KeyCap, "Up", { press(EpsonKey.UP) }, rep(EpsonKey.UP)) {
            Icon(Icons.Default.ArrowDropUp, null, tint = tint, modifier = Modifier.size(30.dp))
        }
        Pressable(Modifier.size(96.dp, 44.dp).align(Alignment.BottomCenter), RoundedCornerShape(50), KeyCap, "Down", { press(EpsonKey.DOWN) }, rep(EpsonKey.DOWN)) {
            Icon(Icons.Default.ArrowDropDown, null, tint = tint, modifier = Modifier.size(30.dp))
        }
        Pressable(Modifier.size(44.dp, 96.dp).align(Alignment.CenterStart), RoundedCornerShape(50), KeyCap, "Left", { press(EpsonKey.LEFT) }, rep(EpsonKey.LEFT)) {
            Icon(Icons.AutoMirrored.Filled.ArrowLeft, null, tint = tint, modifier = Modifier.size(30.dp))
        }
        Pressable(Modifier.size(44.dp, 96.dp).align(Alignment.CenterEnd), RoundedCornerShape(50), KeyCap, "Right", { press(EpsonKey.RIGHT) }, rep(EpsonKey.RIGHT)) {
            Icon(Icons.AutoMirrored.Filled.ArrowRight, null, tint = tint, modifier = Modifier.size(30.dp))
        }
        Pressable(Modifier.size(74.dp).align(Alignment.Center), CircleShape, KeyCap, "Enter", { press(EpsonKey.ENTER) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardReturn, null, tint = tint, modifier = Modifier.size(28.dp))
        }
    }
}


/** Add an Epson projector: IR (no setup) and/or LAN (scan or IP + optional password). */
@Composable
fun ProjectorSetupScreen(onBack: () -> Unit, onDone: () -> Unit, vm: ProjectorSetupViewModel = hiltViewModel()) {
    val scanning by vm.scanning.collectAsStateWithLifecycle()
    val found by vm.found.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val done by vm.done.collectAsStateWithLifecycle()
    var name by remember { mutableStateOf("Epson projector") }
    var ip by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    LaunchedEffect(done) { if (done) onDone() }
    val validIp = ip.trim().matches(Regex("^\\d{1,3}(\\.\\d{1,3}){3}$"))

    Column(Modifier.fillMaxSize()) {
        SimpleTopBar("Add Epson projector", onBack)
        Column(
            Modifier.fillMaxSize().widthIn(max = 560.dp).align(Alignment.CenterHorizontally)
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())

            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.SettingsRemote, null); Spacer(Modifier.width(10.dp))
                        Text("IR (phone's IR blaster)", fontWeight = FontWeight.Bold)
                    }
                    if (vm.hasIr) {
                        Text("Point the top of the phone at the projector (front or back sensor) and test Power.")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = vm::testIr) { Icon(Icons.Default.PowerSettingsNew, null); Spacer(Modifier.width(6.dp)); Text("Test Power") }
                            Button(onClick = { vm.saveIr(name) }) { Text("Use IR") }
                        }
                    } else {
                        Text("This phone has no IR blaster. Use LAN control below.", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Lan, null); Spacer(Modifier.width(10.dp))
                        Text("LAN / Wi-Fi (no pointing needed)", fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "Connect the projector to the same network (LAN cable or wireless LAN). On the projector: Menu → Network → " +
                            "Network Settings, note the IP address, and set Standby Mode to \"Communication On\" so it can be turned on remotely.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedButton(onClick = vm::scan, enabled = !scanning) {
                        if (scanning) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Icon(Icons.Default.Search, null)
                        Spacer(Modifier.width(8.dp)); Text(if (scanning) "Scanning network…" else "Find projector on Wi-Fi")
                    }
                    found.forEach { host ->
                        ListItem(
                            headlineContent = { Text(host) },
                            supportingContent = { Text("Epson control port 3629 open") },
                            leadingContent = { Icon(Icons.Default.Videocam, null) },
                            modifier = Modifier.clickable { ip = host },
                        )
                    }
                    OutlinedTextField(ip, { ip = it.trim() }, label = { Text("Projector IP address") }, placeholder = { Text("192.168.1.50") },
                        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(password, { password = it.take(16) }, label = { Text("Projector password (if set)") },
                        singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                    Button(onClick = { vm.connectLan(name, ip, password) }, enabled = validIp && busy == null, modifier = Modifier.fillMaxWidth()) {
                        Text("Connect over LAN")
                    }
                }
            }
        }
    }

    busy?.let {
        AlertDialog(onDismissRequest = {}, confirmButton = {},
            text = { Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(24.dp)); Spacer(Modifier.width(16.dp)); Text(it) } })
    }
    error?.let {
        AlertDialog(
            onDismissRequest = vm::clearError,
            icon = { Icon(Icons.Default.ErrorOutline, null) },
            title = { Text(if (it.startsWith("Projector not found") || it.startsWith("No projector")) "Projector not found" else "Connection failed") },
            text = { Text(it) },
            confirmButton = { TextButton(onClick = vm::clearError) { Text("OK") } },
        )
    }
}
