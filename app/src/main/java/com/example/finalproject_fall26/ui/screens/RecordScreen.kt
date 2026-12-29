package com.example.finalproject_fall26.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.finalproject_fall26.viewmodel.AnalyzeState
import com.example.finalproject_fall26.viewmodel.RecordViewModel
import com.example.finalproject_fall26.viewmodel.RecordingStatus
import com.example.finalproject_fall26.viewmodel.formatSeconds

@Composable
fun RecordScreen(
    onOpenSummary: (String) -> Unit,   // receives the new tour's id; NavGraph decides how to navigate
    vm: RecordViewModel = viewModel()
) {
    // Each StateFlow becomes a value; the screen redraws when any of them changes
    val state by vm.state.collectAsStateWithLifecycle()
    val propertyName by vm.propertyName.collectAsStateWithLifecycle()
    val status by vm.recordingStatus.collectAsStateWithLifecycle()
    val seconds by vm.elapsedSeconds.collectAsStateWithLifecycle()
    val audio by vm.audioInput.collectAsStateWithLifecycle()

    val isBusy = state is AnalyzeState.Loading
    val isIdle = status == RecordingStatus.Idle

    // When analysis succeeds, open the Summary screen once.
    // LaunchedEffect(state) runs every time state changes.
    LaunchedEffect(state) {
        val s = state
        if (s is AnalyzeState.Success) {
            onOpenSummary(s.tourId)
            vm.onSummaryOpened()        // reset, so coming back doesn't navigate again
        }
    }

    // Asks for the microphone permission; the lambda runs with the user's answer
    val micPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) vm.startRecording() else vm.onPermissionDenied()
    }

    // Opens the system file picker; the lambda gets the chosen file (or null if cancelled)
    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { vm.onFilePicked(it) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text("TourNote", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(16.dp))

        OutlinedTextField(
            value = propertyName,
            onValueChange = { vm.onPropertyNameChange(it) },
            label = { Text("Property name (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(16.dp))

        // ----- Recorder -----
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(formatSeconds(seconds), style = MaterialTheme.typography.displayMedium)
                Text(
                    when (status) {
                        RecordingStatus.Idle -> "Ready to record"
                        RecordingStatus.Recording -> "● Recording…"
                        RecordingStatus.Paused -> "Paused"
                    },
                    color = if (status == RecordingStatus.Recording)
                        MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    when (status) {
                        RecordingStatus.Idle ->
                            Button(
                                onClick = { micPermission.launch(Manifest.permission.RECORD_AUDIO) },
                                enabled = !isBusy
                            ) { Text("Record") }

                        RecordingStatus.Recording -> {
                            OutlinedButton(onClick = { vm.pauseRecording() }) { Text("Pause") }
                            Button(onClick = { vm.stopRecording() }) { Text("Stop") }
                        }

                        RecordingStatus.Paused -> {
                            OutlinedButton(onClick = { vm.resumeRecording() }) { Text("Resume") }
                            Button(onClick = { vm.stopRecording() }) { Text("Stop") }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        // ----- Upload -----
        OutlinedButton(
            onClick = { filePicker.launch("audio/*") },   // "audio/*" = show only audio files
            enabled = isIdle && !isBusy,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Upload audio file") }
        Spacer(Modifier.height(12.dp))

        // ----- Analyze -----
        audio?.let {
            Text("Ready to analyze: ${it.label}", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
        }
        Button(
            onClick = { vm.analyze() },
            enabled = audio != null && isIdle && !isBusy,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Analyze") }

        // History is now a tab in the bottom bar, so no "View past tours" button here
        TextButton(onClick = { vm.analyzeTestFile() }, enabled = isIdle && !isBusy) {
            Text("Use sample recording")
        }
        Spacer(Modifier.height(16.dp))

        // ----- Status -----
        when (val s = state) {
            AnalyzeState.Idle ->
                Text("Record a tour or upload an audio file, then tap Analyze.")

            AnalyzeState.Loading ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Analyzing… this can take up to a minute")
                }

            is AnalyzeState.Error ->
                Text(s.message, color = MaterialTheme.colorScheme.error)

            // The result is shown on the Summary screen now (LaunchedEffect above navigates there)
            is AnalyzeState.Success ->
                Text("Saved! Opening summary…")
        }
    }
}
