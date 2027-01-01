package com.example.voicecraft.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.voicecraft.asr.AsrLanguage
import com.example.voicecraft.asr.VoskModelManager
import com.example.voicecraft.audio.OutputAudioFormat
import com.example.voicecraft.model.ExportFormat
import com.example.voicecraft.model.TranscriptionResult
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceCraftApp(viewModel: MainViewModel) {
    val state by viewModel.state.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("VoiceCraft ASR & Audio") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.AudioFile, contentDescription = null) },
                    label = { Text("Transcribe") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Mic, contentDescription = null) },
                    label = { Text("Live Record") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Transform, contentDescription = null) },
                    label = { Text("Converter") }
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            if (state.errorMessage != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = state.errorMessage!!,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { viewModel.clearError() }) {
                            Icon(Icons.Default.Close, contentDescription = "Dismiss")
                        }
                    }
                }
            }

            if (state.isBusy && !state.isRecording) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp))
            }
            Text(
                text = "Status: ${state.statusMessage}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            when (selectedTab) {
                0 -> FileTranscribeTab(state, viewModel)
                1 -> LiveRecordTab(state, viewModel)
                2 -> AudioConverterTab(state, viewModel)
            }
        }
    }
}

@Composable
private fun LanguageDropdown(
    selected: AsrLanguage,
    enabled: Boolean,
    onSelect: (AsrLanguage) -> Unit
) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { expanded = true },
            enabled = enabled,
            modifier = Modifier.fillMaxWidth()
        ) {
            val cached = if (VoskModelManager.isModelDownloaded(context, selected)) " [Offline Ready]" else " [Download Needed]"
            Text("Language: ${selected.displayName}$cached", modifier = Modifier.weight(1f))
            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            VoskModelManager.supportedLanguages.forEach { lang ->
                val ready = VoskModelManager.isModelDownloaded(context, lang)
                DropdownMenuItem(
                    text = { Text("${lang.displayName}${if (ready) " ✓" else ""}") },
                    onClick = {
                        onSelect(lang)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun ExportButtonsRow(
    result: TranscriptionResult,
    onExport: (ExportFormat, Uri) -> Unit
) {
    var pendingFormat by remember { mutableStateOf<ExportFormat?>(null) }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val fmt = pendingFormat
        if (uri != null && fmt != null) {
            onExport(fmt, uri)
        }
    }

    Text("Download Transcript As:", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp, bottom = 6.dp))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ExportFormat.entries.chunked(2).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                rowItems.forEach { fmt ->
                    OutlinedButton(
                        onClick = {
                            pendingFormat = fmt
                            saver.launch("transcript_${System.currentTimeMillis()}.${fmt.extension}")
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(fmt.label, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun FileTranscribeTab(state: UiState, viewModel: MainViewModel) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            viewModel.onAudioFilePicked(uri, getFileName(context, uri))
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LanguageDropdown(
            selected = state.selectedLanguage,
            enabled = !state.isBusy,
            onSelect = { viewModel.selectLanguage(it) }
        )

        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Selected File: ${state.selectedAudioName}", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { picker.launch(arrayOf("audio/*")) },
                        enabled = !state.isBusy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Pick Audio")
                    }
                    Button(
                        onClick = { viewModel.transcribeSelectedFile() },
                        enabled = state.selectedAudioUri != null && !state.isBusy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Transcribe")
                    }
                }
            }
        }

        state.fileTranscript?.let { result ->
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Transcript (${result.words.size} words)", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(result.fullText.ifBlank { "(No speech recognized)" })
                    Spacer(Modifier.height(8.dp))
                    ExportButtonsRow(result) { fmt, uri ->
                        viewModel.exportTranscriptToUri(result, fmt, uri)
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveRecordTab(state: UiState, viewModel: MainViewModel) {
    val context = LocalContext.current
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasMicPermission = granted
        if (granted) viewModel.startLiveRecording()
    }

    var pendingAudioFile by remember { mutableStateOf<File?>(null) }
    val audioSaver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/wav")) { uri ->
        val file = pendingAudioFile
        if (uri != null && file != null) {
            viewModel.copyFileToUri(file, uri)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LanguageDropdown(
            selected = state.selectedLanguage,
            enabled = !state.isBusy && !state.isRecording,
            onSelect = { viewModel.selectLanguage(it) }
        )

        Button(
            onClick = {
                if (state.isRecording) {
                    viewModel.stopLiveRecording()
                } else {
                    if (hasMicPermission) {
                        viewModel.startLiveRecording()
                    } else {
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            },
            enabled = !state.isBusy || state.isRecording,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (state.isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier.fillMaxWidth().height(54.dp)
        ) {
            Icon(if (state.isRecording) Icons.Default.Stop else Icons.Default.Mic, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(if (state.isRecording) "Stop Recording" else "Start Live Recording & Transcription")
        }

        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Live Output", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                val display = buildString {
                    append(state.liveConfirmedText)
                    if (state.livePartialText.isNotBlank()) {
                        if (isNotEmpty()) append(" ")
                        append("[${state.livePartialText}]")
                    }
                }
                Text(display.ifBlank { "Press record and start speaking..." })
            }
        }

        state.liveTranscript?.let { result ->
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    state.recordedWavFile?.let { wavFile ->
                        Button(
                            onClick = {
                                pendingAudioFile = wavFile
                                audioSaver.launch("recording_${System.currentTimeMillis()}.wav")
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Download Recorded Audio (.wav)")
                        }
                    }
                    ExportButtonsRow(result) { fmt, uri ->
                        viewModel.exportTranscriptToUri(result, fmt, uri)
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioConverterTab(state: UiState, viewModel: MainViewModel) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            viewModel.onConvertFilePicked(uri, getFileName(context, uri))
        }
    }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val file = state.convertedFile
        if (uri != null && file != null) {
            viewModel.copyFileToUri(file, uri)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Input Audio (MP3, WAV, M4A, OGG, FLAC...)", fontWeight = FontWeight.Bold)
                Text("Selected: ${state.convertInputName}")
                Button(
                    onClick = { picker.launch(arrayOf("audio/*")) },
                    enabled = !state.isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Choose Audio File")
                }
            }
        }

        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Convert To:", fontWeight = FontWeight.Bold)
                OutputAudioFormat.entries.forEach { fmt ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        RadioButton(
                            selected = state.targetOutputFormat == fmt,
                            onClick = { viewModel.selectOutputFormat(fmt) },
                            enabled = !state.isBusy
                        )
                        Text(fmt.label)
                    }
                }
                Button(
                    onClick = { viewModel.convertSelectedAudio() },
                    enabled = state.convertInputUri != null && !state.isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Transform, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Convert Audio")
                }
            }
        }

        state.convertedFile?.let { file ->
            Button(
                onClick = { saver.launch("converted_${System.currentTimeMillis()}.${state.targetOutputFormat.extension}") },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Download, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Download Converted .${state.targetOutputFormat.extension.uppercase()} (${file.length() / 1024} KB)")
            }
        }
    }
}

private fun getFileName(context: Context, uri: Uri): String {
    var name = "audio_file"
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (idx >= 0 && cursor.moveToFirst()) {
            name = cursor.getString(idx)
        }
    }
    return name
}