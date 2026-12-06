package com.remote.haiertv.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.remote.haiertv.core.ControlMode
import com.remote.haiertv.core.RemoteKey
import com.remote.haiertv.core.TV_APPS
import com.remote.haiertv.ui.RemoteViewModel
import com.remote.haiertv.ui.components.ModeSwitch
import com.remote.haiertv.ui.components.PillKey
import com.remote.haiertv.ui.components.Pressable
import com.remote.haiertv.ui.components.Rocker
import com.remote.haiertv.ui.components.RoundKey
import com.remote.haiertv.ui.components.SimpleTopBar
import com.remote.haiertv.ui.theme.LocalRemoteColors
import com.remote.haiertv.wifi.WifiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteScreen(
    onBack: () -> Unit,
    onTouchpad: () -> Unit,
    onApps: () -> Unit,
    onSettings: () -> Unit,
    onPair: (String) -> Unit,
    vm: RemoteViewModel = hiltViewModel(),
) {
    val mode by vm.mode.collectAsStateWithLifecycle()
    val tv by vm.activeTv.collectAsStateWithLifecycle()
    val conn by vm.connection.collectAsStateWithLifecycle()
    val autoRepeat by vm.autoRepeat.collectAsStateWithLifecycle()
    var showNumbers by remember { mutableStateOf(false) }
    var showKeyboard by remember { mutableStateOf(false) }
    var listening by remember { mutableStateOf(false) }
    val voice = rememberVoiceInput(onResult = { vm.voiceSearch(it) }, onListening = { listening = it }, onError = { vm.controller.toast(it) })

    val press: (RemoteKey) -> Unit = { vm.press(it) }
    val rep: (RemoteKey) -> (() -> Unit)? = { k -> if (autoRepeat && k.repeatable) ({ vm.repeat(k) }) else null }
    val c = LocalRemoteColors.current

    Column(Modifier.fillMaxSize()) {
        SimpleTopBar(tv?.name ?: "Haier TV Remote", onBack) {
            IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "Settings") }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            StatusChip(mode, conn, onRetry = vm::reconnect, onPair = onPair)
            Spacer(Modifier.weight(1f))
            ModeSwitch(mode, vm::setMode)
        }
        // Quick tools row
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            ToolChip(Icons.Default.Dialpad, "123") { showNumbers = true }
            ToolChip(Icons.Default.TouchApp, "Touchpad", onTouchpad)
            ToolChip(Icons.Default.Keyboard, "Keyboard") { showKeyboard = true }
            ToolChip(Icons.Default.Apps, "Apps", onApps)
        }

        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(36.dp))
                    .background(c.body)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Row 1: Power · Mute · Input (top of the Haier remote)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    RoundKey(Icons.Default.PowerSettingsNew, description = "Power", size = 60.dp, color = c.power, contentColor = Color.White) { press(RemoteKey.POWER) }
                    RoundKey(Icons.AutoMirrored.Filled.VolumeOff, description = "Mute", size = 48.dp) { press(RemoteKey.MUTE) }
                    RoundKey(Icons.Default.Input, description = "Input / Source", size = 60.dp) { press(RemoteKey.INPUT) }
                }
                Spacer(Modifier.height(14.dp))
                // Row 2: Subtitle · Guide (TV) · MEDIA
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    PillKey("CC", "Subtitle", icon = Icons.Default.Subtitles) { press(RemoteKey.SUBTITLE) }
                    PillKey("Guide", "Guide", icon = Icons.Default.Tv) { press(RemoteKey.GUIDE) }
                    PillKey("MEDIA") { press(RemoteKey.MEDIA) }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    PillKey("123", "Number pad", icon = Icons.Default.Dialpad) { showNumbers = true }
                    PillKey("INFO") { press(RemoteKey.INFO) }
                    PillKey("Sleep", "Sleep", icon = Icons.Default.Bedtime) { press(RemoteKey.SLEEP) }
                }
                Spacer(Modifier.height(18.dp))

                // Assistant / voice
                RoundKey(
                    if (listening) Icons.Default.GraphicEq else Icons.Default.Mic,
                    description = "Voice search", size = 50.dp,
                    color = if (listening) MaterialTheme.colorScheme.primary else c.ring, contentColor = if (listening) Color.White else Color(0xFF2B6CFF),
                ) {
                    if (mode == ControlMode.IR) vm.controller.toast("Voice search needs Wi-Fi mode") else voice()
                }
                Spacer(Modifier.height(8.dp))
                // Profile · D-pad · Settings / Back · Live TV
                Box(Modifier.fillMaxWidth().height(270.dp)) {
                    Box(Modifier.align(Alignment.TopStart)) { RoundKey(Icons.Default.Person, description = "Profile", size = 46.dp) { press(RemoteKey.PROFILE) } }
                    Box(Modifier.align(Alignment.TopEnd)) { RoundKey(Icons.Default.Settings, description = "TV settings", size = 46.dp) { press(RemoteKey.SETTINGS) } }
                    Box(Modifier.align(Alignment.BottomStart)) { RoundKey(Icons.AutoMirrored.Filled.ArrowBack, description = "Back", size = 50.dp) { press(RemoteKey.BACK) } }
                    Box(Modifier.align(Alignment.BottomEnd)) { RoundKey(Icons.Default.LiveTv, description = "Live TV", size = 50.dp) { press(RemoteKey.LIVE_TV) } }
                    DPad(Modifier.align(Alignment.Center), press, rep)
                }
                // Home
                RoundKey(Icons.Default.Home, description = "Home", size = 54.dp, color = c.ring, contentColor = c.ringContent) { press(RemoteKey.HOME) }
                Spacer(Modifier.height(18.dp))

                // VOL rocker · Menu · CH rocker
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Rocker("VOL", Icons.Default.Add, Icons.Default.Remove,
                        { press(RemoteKey.VOL_UP) }, rep(RemoteKey.VOL_UP), { press(RemoteKey.VOL_DOWN) }, rep(RemoteKey.VOL_DOWN))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        RoundKey(Icons.Default.Menu, description = "Menu", size = 54.dp) { press(RemoteKey.MENU) }
                        Spacer(Modifier.height(14.dp))
                        RoundKey(Icons.AutoMirrored.Filled.VolumeOff, description = "Mute", size = 44.dp) { press(RemoteKey.MUTE) }
                    }
                    Rocker("CH", Icons.Default.KeyboardArrowUp, Icons.Default.KeyboardArrowDown,
                        { press(RemoteKey.CH_UP) }, rep(RemoteKey.CH_UP), { press(RemoteKey.CH_DOWN) }, rep(RemoteKey.CH_DOWN))
                }
                Spacer(Modifier.height(20.dp))

                // App shortcut keys (YouTube / Netflix / Prime Video / YouTube Music)
                val apps = TV_APPS.take(4)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    AppKey(apps[0].name, Color.White, Color(0xFFE62117)) { vm.launch(apps[0]) }
                    AppKey("NETFLIX", Color(0xFFF2F2F2), Color(0xFFE50914)) { vm.launch(apps[1]) }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    AppKey("prime video", Color.White, Color(0xFF1A98FF)) { vm.launch(apps[2]) }
                    AppKey("YouTube Music", Color(0xFFF2F2F2), Color(0xFFE62117)) { vm.launch(apps[3]) }
                }
                Spacer(Modifier.height(16.dp))

                // Colour keys
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    PillKey("", "Red", width = 64.dp, height = 26.dp, color = Color(0xFFE5484D)) { press(RemoteKey.RED) }
                    PillKey("", "Green", width = 64.dp, height = 26.dp, color = Color(0xFF30A46C)) { press(RemoteKey.GREEN) }
                    PillKey("", "Yellow", width = 64.dp, height = 26.dp, color = Color(0xFFF5D90A)) { press(RemoteKey.YELLOW) }
                    PillKey("", "Blue", width = 64.dp, height = 26.dp, color = Color(0xFF0090FF)) { press(RemoteKey.BLUE) }
                }
                Spacer(Modifier.height(16.dp))
                // Media transport
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    RoundKey(Icons.Default.FastRewind, description = "Rewind", size = 50.dp, onRepeat = rep(RemoteKey.REWIND)) { press(RemoteKey.REWIND) }
                    RoundKey(Icons.Default.PlayArrow, description = "Play / Pause", size = 50.dp) { press(RemoteKey.PLAY_PAUSE) }
                    RoundKey(Icons.Default.Stop, description = "Stop", size = 50.dp) { press(RemoteKey.STOP) }
                    RoundKey(Icons.Default.FastForward, description = "Forward", size = 50.dp, onRepeat = rep(RemoteKey.FORWARD)) { press(RemoteKey.FORWARD) }
                }
                Spacer(Modifier.height(18.dp))
                Text("Haier", color = Color(0xFFB8C0CC), fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            }
        }
    }

    if (showNumbers) {
        ModalBottomSheet(onDismissRequest = { showNumbers = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) { NumberPad(press) }
    }
    if (showKeyboard) {
        KeyboardDialog(
            onDismiss = { showKeyboard = false },
            onSend = { vm.sendText(it) },
            onKey = press,
            irMode = mode == ControlMode.IR,
        )
    }
}

@Composable
private fun StatusChip(mode: ControlMode, conn: WifiState, onRetry: () -> Unit, onPair: (String) -> Unit) {
    val (text, color) = when {
        mode == ControlMode.IR -> "IR blaster" to Color(0xFF30A46C)
        conn is WifiState.Connected -> "Connected" to Color(0xFF30A46C)
        conn is WifiState.Connecting -> "Connecting…" to Color(0xFFF5A524)
        conn is WifiState.NeedsPairing -> "Pairing needed" to Color(0xFFE5484D)
        conn is WifiState.Error -> conn.message to Color(0xFFE5484D)
        else -> "Not connected" to Color(0xFF8B949E)
    }
    val click: (() -> Unit)? = when (conn) {
        is WifiState.NeedsPairing -> ({ onPair(conn.host) })
        is WifiState.Error, WifiState.Disconnected -> if (mode != ControlMode.IR) onRetry else null
        else -> null
    }
    AssistChip(
        onClick = { click?.invoke() },
        label = { Text(text, maxLines = 1, fontSize = 12.sp, modifier = Modifier.widthIn(max = 150.dp)) },
        leadingIcon = { Box(Modifier.size(9.dp).clip(CircleShape).background(color)) },
        trailingIcon = if (click != null) ({ Icon(if (conn is WifiState.NeedsPairing) Icons.Default.Link else Icons.Default.Refresh, null, Modifier.size(16.dp)) }) else null,
    )
}

@Composable
private fun ToolChip(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, contentPadding = PaddingValuesSmall) {
        Icon(icon, null, Modifier.size(18.dp)); Spacer(Modifier.size(4.dp)); Text(label, fontSize = 12.sp, maxLines = 1)
    }
}

private val PaddingValuesSmall = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 6.dp)

@Composable
private fun AppKey(text: String, bg: Color, fg: Color, onClick: () -> Unit) {
    Pressable(Modifier.size(width = 128.dp, height = 38.dp), RoundedCornerShape(50), bg, text, onClick) {
        Text(text, color = fg, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, maxLines = 1)
    }
}

/** Light-grey D-pad ring with a dark OK key, as on the Haier remote. */
@Composable
fun DPad(modifier: Modifier, press: (RemoteKey) -> Unit, rep: (RemoteKey) -> (() -> Unit)?) {
    val c = LocalRemoteColors.current
    Box(modifier.size(200.dp).clip(CircleShape).background(c.ring)) {
        val arrow = Modifier.size(70.dp)
        Pressable(arrow.align(Alignment.TopCenter), CircleShape, c.ring, "Up", { press(RemoteKey.UP) }, rep(RemoteKey.UP)) {
            Icon(Icons.Default.ArrowDropUp, null, tint = c.ringContent, modifier = Modifier.size(34.dp))
        }
        Pressable(arrow.align(Alignment.BottomCenter), CircleShape, c.ring, "Down", { press(RemoteKey.DOWN) }, rep(RemoteKey.DOWN)) {
            Icon(Icons.Default.ArrowDropDown, null, tint = c.ringContent, modifier = Modifier.size(34.dp))
        }
        Pressable(arrow.align(Alignment.CenterStart), CircleShape, c.ring, "Left", { press(RemoteKey.LEFT) }, rep(RemoteKey.LEFT)) {
            Icon(Icons.Default.ArrowLeft, null, tint = c.ringContent, modifier = Modifier.size(34.dp))
        }
        Pressable(arrow.align(Alignment.CenterEnd), CircleShape, c.ring, "Right", { press(RemoteKey.RIGHT) }, rep(RemoteKey.RIGHT)) {
            Icon(Icons.Default.ArrowRight, null, tint = c.ringContent, modifier = Modifier.size(34.dp))
        }
        Pressable(Modifier.size(78.dp).align(Alignment.Center), CircleShape, c.okKey, "OK", { press(RemoteKey.OK) }) {
            Text("OK", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun NumberPad(press: (RemoteKey) -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 24.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"))
        rows.forEach { r ->
            Row(Modifier.widthIn(max = 320.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                r.forEach { n -> RoundKey(text = n, description = n, size = 68.dp) { press(RemoteKey.number(n.toInt())) } }
            }
            Spacer(Modifier.height(12.dp))
        }
        Row(Modifier.widthIn(max = 320.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            RoundKey(text = "•", description = "Dot / dash", size = 68.dp) { press(RemoteKey.DOT) }
            RoundKey(text = "0", description = "0", size = 68.dp) { press(RemoteKey.NUM_0) }
            RoundKey(text = "INFO", description = "Info", size = 68.dp) { press(RemoteKey.INFO) }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.widthIn(max = 320.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            PillKey("Recall", width = 90.dp, height = 40.dp) { press(RemoteKey.RECALL) }
            PillKey("CH List", width = 90.dp, height = 40.dp) { press(RemoteKey.CH_LIST) }
            PillKey("Audio", width = 90.dp, height = 40.dp) { press(RemoteKey.AUDIO) }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun KeyboardDialog(onDismiss: () -> Unit, onSend: (String) -> Unit, onKey: (RemoteKey) -> Unit, irMode: Boolean) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Keyboard, null) },
        title = { Text("Type on TV") },
        text = {
            Column {
                if (irMode) Text("Keyboard works in Wi-Fi mode. Switch the mode at the top.", color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                Text("Open a search box on the TV, then type here.", fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = text, onValueChange = { text = it }, singleLine = true,
                    placeholder = { Text("Search YouTube, Netflix…") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { if (text.isNotBlank()) onSend(text) }),
                )
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onKey(RemoteKey.DEL) }) { Icon(Icons.AutoMirrored.Filled.Backspace, "Delete") }
                    OutlinedButton(onClick = { onKey(RemoteKey.ENTER) }) { Text("Enter") }
                }
            }
        },
        confirmButton = { Button(onClick = { if (text.isNotBlank()) onSend(text) }) { Text("Send") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

/** Voice search with Android SpeechRecognizer; RECORD_AUDIO is requested only when used. */
@Composable
fun rememberVoiceInput(onResult: (String) -> Unit, onListening: (Boolean) -> Unit, onError: (String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val result by rememberUpdatedState(onResult)
    val listening by rememberUpdatedState(onListening)
    val error by rememberUpdatedState(onError)
    val recognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) SpeechRecognizer.createSpeechRecognizer(context) else null
    }
    DisposableEffect(recognizer) { onDispose { recognizer?.destroy() } }

    fun start() {
        val r = recognizer ?: run { error("Speech recognition is not available on this phone"); return }
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { listening(true) }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { listening(false) }
            override fun onError(code: Int) { listening(false); if (code != SpeechRecognizer.ERROR_CLIENT) error("Didn't catch that — try again") }
            override fun onResults(results: Bundle?) {
                listening(false)
                results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { result(it) }
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        })
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) start() else error("Microphone permission is needed for voice search")
    }
    return {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) start()
        else permission.launch(Manifest.permission.RECORD_AUDIO)
    }
}
