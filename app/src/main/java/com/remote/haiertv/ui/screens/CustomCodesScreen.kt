package com.remote.haiertv.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.remote.haiertv.core.RemoteKey
import com.remote.haiertv.ui.CustomCodesViewModel
import com.remote.haiertv.ui.components.SimpleTopBar

private val EDITABLE = RemoteKey.entries.filter { it != RemoteKey.ASSISTANT && it != RemoteKey.DEL && it != RemoteKey.ENTER }

@Composable
fun CustomCodesScreen(onBack: () -> Unit, vm: CustomCodesViewModel = hiltViewModel()) {
    val codes by vm.codes.collectAsStateWithLifecycle()
    val custom by vm.custom.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<RemoteKey?>(null) }

    Column(Modifier.fillMaxSize()) {
        SimpleTopBar("Custom IR codes", onBack)
        LazyColumn(
            Modifier.fillMaxSize().widthIn(max = 640.dp).align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item {
                Text(
                    "Override any button for unsupported models. Formats: \"NEC 0x04 0x08\", \"NECext 0x1010 0xD02F\", " +
                        "raw microseconds \"9000,4500,560,560,…\" (or \"RAW 38000 …\"), or Pronto hex \"0000 006D …\".",
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            items(EDITABLE, key = { it.name }) { key ->
                val code = codes[key]
                ListItem(
                    modifier = Modifier.clickable { editing = key },
                    headlineContent = { Text(key.label + if (custom.containsKey(key)) "  · custom" else "") },
                    supportingContent = {
                        Text(code?.describe()?.take(60) ?: "No code", fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                    },
                    trailingContent = { Icon(Icons.Default.Edit, "Edit") },
                )
            }
        }
    }

    editing?.let { key ->
        var text by remember(key) { mutableStateOf(codes[key]?.describe().orEmpty()) }
        var error by remember(key) { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Code for ${key.label}") },
            text = {
                Column {
                    OutlinedTextField(
                        value = text, onValueChange = { text = it; error = null },
                        minLines = 3, maxLines = 6, isError = error != null,
                        supportingText = { error?.let { Text(it) } },
                        textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 13.sp),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { vm.test(text) }) { Text("Test") }
                        if (custom.containsKey(key)) OutlinedButton(onClick = { vm.reset(key); editing = null }) { Text("Reset") }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { if (vm.save(key, text)) editing = null else error = "Can't read this code" }) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } },
        )
    }
}
