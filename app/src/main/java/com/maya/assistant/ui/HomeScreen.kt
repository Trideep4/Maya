package com.maya.assistant.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

@Composable
fun HomeScreen(vm: MainViewModel) {
    val ctx = LocalContext.current
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) vm.startListening()
    }
    val multiPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        vm.onPermissionResult(r)
    }
    LaunchedEffect(vm.permissionRequest) {
        vm.permissionRequest?.let { multiPermission.launch(it.toTypedArray()) }
    }
    fun onMic() {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
            vm.startListening()
        else micPermission.launch(Manifest.permission.RECORD_AUDIO)
    }

    LaunchedEffect(vm.messages.size) {
        if (vm.messages.isNotEmpty()) listState.animateScrollToItem(vm.messages.lastIndex)
    }

    var showSettings by remember { mutableStateOf(false) }
    if (showSettings) {
        var url by remember { mutableStateOf(vm.brainUrl()) }
        var token by remember { mutableStateOf(vm.brainToken()) }
        AlertDialog(
            onDismissRequest = { showSettings = false },
            title = { Text("AI Brain settings") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(url, { url = it }, label = { Text("Worker URL (https://...)") }, singleLine = true)
                    OutlinedTextField(
                        token, { token = it }, label = { Text("App token") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                    )
                }
            },
            confirmButton = { TextButton(onClick = { vm.saveBrain(url, token); showSettings = false }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { showSettings = false }) { Text("Cancel") } },
        )
    }

    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(MayaBg, MayaSurface)))
            .statusBarsPadding().navigationBarsPadding().imePadding()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            IconButton(onClick = { showSettings = true }) { Icon(Icons.Filled.Settings, "Settings") }
        }
        Text("MAYA", style = MaterialTheme.typography.headlineMedium, color = MayaBlue)
        Text("Your Personal AI Assistant", style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(12.dp))
        AiOrb(vm.orb)
        Text(vm.status, style = MaterialTheme.typography.bodyMedium, color = MayaPurple)
        Spacer(Modifier.height(12.dp))

        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(vm.messages) { m ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (m.fromUser) Arrangement.End else Arrangement.Start) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (m.fromUser) MayaPurple.copy(alpha = 0.5f) else MayaSurface,
                    ) { Text(m.text, Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) }
                }
            }
        }

        if (vm.awaitingConfirm) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { vm.submit("haan") }, modifier = Modifier.weight(1f)) { Text("Haan") }
                OutlinedButton(onClick = { vm.submit("nahi") }, modifier = Modifier.weight(1f)) { Text("Nahi") }
            }
        }

        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input, onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Type a command…") },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
            )
            IconButton(onClick = { vm.submit(input); input = "" }) { Icon(Icons.Filled.Send, "Send") }
            val busy = vm.orb != OrbState.IDLE
            FilledIconButton(
                onClick = { if (busy) vm.stopAll() else onMic() },
                modifier = Modifier.size(52.dp),
            ) { Icon(if (busy) Icons.Filled.Stop else Icons.Filled.Mic, if (busy) "Stop" else "Speak") }
        }
    }
}
