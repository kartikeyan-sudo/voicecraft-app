package com.example.voicecraft.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.voicecraft.asr.AsrLanguage
import com.example.voicecraft.asr.TranscriptionEngine
import com.example.voicecraft.asr.VoskModelManager
import com.example.voicecraft.audio.AudioProcessor
import com.example.voicecraft.audio.OutputAudioFormat
import com.example.voicecraft.model.ExportFormat
import com.example.voicecraft.model.TranscriptFormatter
import com.example.voicecraft.model.TranscriptionResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class UiState(
    val selectedLanguage: AsrLanguage = VoskModelManager.supportedLanguages.first(),
    val isBusy: Boolean = false,
    val statusMessage: String = "Ready",
    val selectedAudioUri: Uri? = null,
    val selectedAudioName: String = "No file selected",
    val fileTranscript: TranscriptionResult? = null,
    val isRecording: Boolean = false,
    val liveConfirmedText: String = "",
    val livePartialText: String = "",
    val liveTranscript: TranscriptionResult? = null,
    val recordedWavFile: File? = null,
    val convertInputUri: Uri? = null,
    val convertInputName: String = "No file selected",
    val targetOutputFormat: OutputAudioFormat = OutputAudioFormat.M4A,
    val convertedFile: File? = null,
    val errorMessage: String? = null
)

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    @Volatile
    private var stopRecordingFlag = false

    fun selectLanguage(lang: AsrLanguage) {
        _state.update { it.copy(selectedLanguage = lang, errorMessage = null) }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun onAudioFilePicked(uri: Uri, displayName: String) {
        _state.update {
            it.copy(
                selectedAudioUri = uri,
                selectedAudioName = displayName,
                fileTranscript = null,
                errorMessage = null
            )
        }
    }

    fun transcribeSelectedFile() {
        val uri = _state.value.selectedAudioUri ?: return
        val lang = _state.value.selectedLanguage
        val ctx = getApplication<Application>()

        viewModelScope.launch {
            _state.update { it.copy(isBusy = true, errorMessage = null, statusMessage = "Preparing model...") }
            try {
                val model = VoskModelManager.getOrDownloadModel(ctx, lang) { msg ->
                    _state.update { it.copy(statusMessage = msg) }
                }
                _state.update { it.copy(statusMessage = "Decoding audio to 16kHz PCM...") }
                val pcmBytes = AudioProcessor.decodeUriTo16kMonoPcmBytes(ctx, uri)

                val result = TranscriptionEngine.transcribePcmBytes(
                    model = model,
                    languageCode = lang.code,
                    pcmBytes = pcmBytes
                ) { pct ->
                    _state.update { it.copy(statusMessage = "Transcribing: $pct%") }
                }

                _state.update {
                    it.copy(
                        isBusy = false,
                        fileTranscript = result,
                        statusMessage = "Transcription complete (${result.words.size} words)"
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isBusy = false,
                        statusMessage = "Failed",
                        errorMessage = e.localizedMessage ?: "Unknown transcription error"
                    )
                }
            }
        }
    }

    fun startLiveRecording() {
        val lang = _state.value.selectedLanguage
        val ctx = getApplication<Application>()
        stopRecordingFlag = false

        viewModelScope.launch {
            _state.update {
                it.copy(
                    isBusy = true,
                    errorMessage = null,
                    liveConfirmedText = "",
                    livePartialText = "",
                    liveTranscript = null,
                    recordedWavFile = null,
                    statusMessage = "Loading model..."
                )
            }
            try {
                val model = VoskModelManager.getOrDownloadModel(ctx, lang) { msg ->
                    _state.update { it.copy(statusMessage = msg) }
                }
                val outWav = File(ctx.cacheDir, "live_recording_${System.currentTimeMillis()}.wav")
                _state.update {
                    it.copy(
                        isRecording = true,
                        statusMessage = "Listening... Speak into microphone"
                    )
                }

                val result = TranscriptionEngine.recordAndTranscribeLive(
                    model = model,
                    languageCode = lang.code,
                    recordedWavOut = outWav,
                    shouldStop = { stopRecordingFlag },
                    onLiveUpdate = { confirmed, partial ->
                        _state.update {
                            it.copy(liveConfirmedText = confirmed, livePartialText = partial)
                        }
                    }
                )

                _state.update {
                    it.copy(
                        isRecording = false,
                        isBusy = false,
                        liveTranscript = result,
                        recordedWavFile = outWav,
                        statusMessage = "Recording saved (${result.words.size} words)"
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isRecording = false,
                        isBusy = false,
                        statusMessage = "Failed",
                        errorMessage = e.localizedMessage ?: "Recording error"
                    )
                }
            }
        }
    }

    fun stopLiveRecording() {
        stopRecordingFlag = true
        _state.update { it.copy(statusMessage = "Finalizing recording...") }
    }

    fun onConvertFilePicked(uri: Uri, displayName: String) {
        _state.update {
            it.copy(
                convertInputUri = uri,
                convertInputName = displayName,
                convertedFile = null,
                errorMessage = null
            )
        }
    }

    fun selectOutputFormat(format: OutputAudioFormat) {
        _state.update { it.copy(targetOutputFormat = format, convertedFile = null) }
    }

    fun convertSelectedAudio() {
        val uri = _state.value.convertInputUri ?: return
        val fmt = _state.value.targetOutputFormat
        val ctx = getApplication<Application>()

        viewModelScope.launch {
            _state.update { it.copy(isBusy = true, errorMessage = null, convertedFile = null) }
            try {
                val outFile = File(ctx.cacheDir, "converted_${System.currentTimeMillis()}.${fmt.extension}")
                AudioProcessor.convertAudio(ctx, uri, outFile, fmt) { msg ->
                    _state.update { it.copy(statusMessage = msg) }
                }
                _state.update {
                    it.copy(
                        isBusy = false,
                        convertedFile = outFile,
                        statusMessage = "Converted to ${fmt.extension.uppercase()} successfully"
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isBusy = false,
                        statusMessage = "Conversion failed",
                        errorMessage = e.localizedMessage ?: "Conversion error"
                    )
                }
            }
        }
    }

    fun exportTranscriptToUri(result: TranscriptionResult, format: ExportFormat, targetUri: Uri) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            try {
                val content = TranscriptFormatter.format(result, format)
                ctx.contentResolver.openOutputStream(targetUri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                }
                _state.update { it.copy(statusMessage = "Saved ${format.label}") }
            } catch (e: Exception) {
                _state.update { it.copy(errorMessage = "Save failed: ${e.localizedMessage}") }
            }
        }
    }

    fun copyFileToUri(source: File, targetUri: Uri) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            try {
                ctx.contentResolver.openOutputStream(targetUri)?.use { out ->
                    source.inputStream().use { input -> input.copyTo(out) }
                }
                _state.update { it.copy(statusMessage = "Audio file saved!") }
            } catch (e: Exception) {
                _state.update { it.copy(errorMessage = "Save failed: ${e.localizedMessage}") }
            }
        }
    }
}