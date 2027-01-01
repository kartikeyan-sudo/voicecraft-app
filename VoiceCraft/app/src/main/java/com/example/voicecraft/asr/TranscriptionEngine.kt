package com.example.voicecraft.asr

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.example.voicecraft.audio.AudioProcessor
import com.example.voicecraft.model.TranscriptionResult
import com.example.voicecraft.model.WordTimestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.coroutines.coroutineContext

object TranscriptionEngine {

    suspend fun transcribePcmBytes(
        model: Model,
        languageCode: String,
        pcmBytes: ByteArray,
        onProgress: (Int) -> Unit
    ): TranscriptionResult = withContext(Dispatchers.IO) {
        val recognizer = Recognizer(model, 16000.0f).apply {
            setWords(true)
        }

        val allWords = mutableListOf<WordTimestamp>()
        val textParts = mutableListOf<String>()
        val chunkSize = 4096
        var offset = 0

        try {
            while (offset < pcmBytes.size && coroutineContext.isActive) {
                val len = minOf(chunkSize, pcmBytes.size - offset)
                val chunk = pcmBytes.copyOfRange(offset, offset + len)
                if (recognizer.acceptWaveForm(chunk, len)) {
                    parseResultJson(recognizer.result, allWords, textParts)
                }
                offset += len
                val pct = ((offset.toLong() * 100) / pcmBytes.size.coerceAtLeast(1)).toInt()
                onProgress(pct)
            }
            parseResultJson(recognizer.finalResult, allWords, textParts)
        } finally {
            recognizer.close()
        }

        TranscriptionResult(
            languageCode = languageCode,
            fullText = textParts.joinToString(" ").trim(),
            words = allWords
        )
    }

    @SuppressLint("MissingPermission")
    suspend fun recordAndTranscribeLive(
        model: Model,
        languageCode: String,
        recordedWavOut: File,
        shouldStop: () -> Boolean,
        onLiveUpdate: (confirmedText: String, partialText: String) -> Unit
    ): TranscriptionResult = withContext(Dispatchers.IO) {
        val sampleRate = 16000
        val minBufSize = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val audioRecord = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBufSize * 2
        )

        val recognizer = Recognizer(model, sampleRate.toFloat()).apply {
            setWords(true)
        }

        val recordedPcm = ByteArrayOutputStream()
        val allWords = mutableListOf<WordTimestamp>()
        val textParts = mutableListOf<String>()
        val buffer = ByteArray(4096)

        try {
            audioRecord.startRecording()
            while (!shouldStop() && coroutineContext.isActive) {
                val read = audioRecord.read(buffer, 0, buffer.size)
                if (read > 0) {
                    recordedPcm.write(buffer, 0, read)
                    if (recognizer.acceptWaveForm(buffer, read)) {
                        parseResultJson(recognizer.result, allWords, textParts)
                        onLiveUpdate(textParts.joinToString(" "), "")
                    } else {
                        val partial = parsePartialJson(recognizer.partialResult)
                        onLiveUpdate(textParts.joinToString(" "), partial)
                    }
                }
            }
            audioRecord.stop()
            parseResultJson(recognizer.finalResult, allWords, textParts)
            onLiveUpdate(textParts.joinToString(" "), "")

            AudioProcessor.writeWavFile(
                pcmBytes = recordedPcm.toByteArray(),
                sampleRate = sampleRate,
                channels = 1,
                outFile = recordedWavOut
            )
        } finally {
            audioRecord.release()
            recognizer.close()
        }

        TranscriptionResult(
            languageCode = languageCode,
            fullText = textParts.joinToString(" ").trim(),
            words = allWords
        )
    }

    private fun parseResultJson(
        jsonStr: String,
        wordsOut: MutableList<WordTimestamp>,
        textPartsOut: MutableList<String>
    ) {
        if (jsonStr.isBlank()) return
        val obj = JSONObject(jsonStr)
        val text = obj.optString("text", "").trim()
        if (text.isNotEmpty()) {
            textPartsOut.add(text)
        }
        val arr = obj.optJSONArray("result") ?: return
        for (i in 0 until arr.length()) {
            val w = arr.getJSONObject(i)
            wordsOut.add(
                WordTimestamp(
                    word = w.optString("word", ""),
                    startSec = w.optDouble("start", 0.0),
                    endSec = w.optDouble("end", 0.0),
                    confidence = w.optDouble("conf", 1.0)
                )
            )
        }
    }

    private fun parsePartialJson(jsonStr: String): String {
        if (jsonStr.isBlank()) return ""
        return JSONObject(jsonStr).optString("partial", "").trim()
    }
}