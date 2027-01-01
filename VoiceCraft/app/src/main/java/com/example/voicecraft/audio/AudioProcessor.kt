package com.example.voicecraft.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min

enum class OutputAudioFormat(val extension: String, val label: String) {
    WAV("wav", "WAV (Lossless PCM)"),
    M4A("m4a", "M4A (AAC Audio)"),
    OGG("ogg", "OGG (Opus, Android 10+)")
}

data class DecodedPcm(
    val samples: ShortArray,
    val sampleRate: Int,
    val channelCount: Int
)

object AudioProcessor {

    const val TARGET_ASR_SAMPLE_RATE = 16000

    suspend fun decodeUriTo16kMonoPcmBytes(
        context: Context,
        uri: Uri
    ): ByteArray = withContext(Dispatchers.IO) {
        val decoded = decodeUriToPcm(context, uri)
        val mono = toMono(decoded.samples, decoded.channelCount)
        val resampled = resampleLinear(mono, decoded.sampleRate, TARGET_ASR_SAMPLE_RATE)
        shortsToLittleEndianBytes(resampled)
    }

    suspend fun convertAudio(
        context: Context,
        inputUri: Uri,
        outputFile: File,
        targetFormat: OutputAudioFormat,
        onProgress: (String) -> Unit
    ): File = withContext(Dispatchers.IO) {
        onProgress("Decoding input audio...")
        val decoded = decodeUriToPcm(context, inputUri)
        val pcmBytes = shortsToLittleEndianBytes(decoded.samples)

        when (targetFormat) {
            OutputAudioFormat.WAV -> {
                onProgress("Writing WAV file...")
                writeWavFile(
                    pcmBytes = pcmBytes,
                    sampleRate = decoded.sampleRate,
                    channels = decoded.channelCount,
                    outFile = outputFile
                )
            }
            OutputAudioFormat.M4A -> {
                onProgress("Encoding to M4A (AAC)...")
                encodeWithMediaMuxer(
                    pcmBytes = pcmBytes,
                    sampleRate = decoded.sampleRate,
                    channels = decoded.channelCount,
                    mimeType = MediaFormat.MIMETYPE_AUDIO_AAC,
                    muxerFormat = MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4,
                    bitRate = 128_000,
                    outFile = outputFile
                )
            }
            OutputAudioFormat.OGG -> {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    throw UnsupportedOperationException("OGG/Opus encoding requires Android 10 (API 29) or higher.")
                }
                onProgress("Encoding to OGG (Opus)...")
                val resampled48k = resamplePerChannel(decoded.samples, decoded.channelCount, decoded.sampleRate, 48000)
                encodeWithMediaMuxer(
                    pcmBytes = shortsToLittleEndianBytes(resampled48k),
                    sampleRate = 48000,
                    channels = decoded.channelCount,
                    mimeType = MediaFormat.MIMETYPE_AUDIO_OPUS,
                    muxerFormat = MediaMuxer.OutputFormat.MUXER_OUTPUT_OGG,
                    bitRate = 96_000,
                    outFile = outputFile
                )
            }
        }
        onProgress("Conversion complete!")
        outputFile
    }

    fun writeWavFile(pcmBytes: ByteArray, sampleRate: Int, channels: Int, outFile: File) {
        val bitsPerSample = 16
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        val dataSize = pcmBytes.size
        val chunkSize = 36 + dataSize

        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(chunkSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1.toShort())
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign.toShort())
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()

        FileOutputStream(outFile).use { fos ->
            fos.write(header)
            fos.write(pcmBytes)
        }
    }

    private fun decodeUriToPcm(context: Context, uri: Uri): DecodedPcm {
        val extractor = MediaExtractor()
        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
            extractor.setDataSource(pfd.fileDescriptor)
        } ?: throw IllegalArgumentException("Unable to open selected audio file.")

        var audioTrackIndex = -1
        var trackFormat: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val fmt = extractor.getTrackFormat(i)
            val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
            if (mime.startsWith("audio/")) {
                audioTrackIndex = i
                trackFormat = fmt
                break
            }
        }
        if (audioTrackIndex < 0 || trackFormat == null) {
            extractor.release()
            throw IllegalArgumentException("No audio track found in selected file.")
        }

        extractor.selectTrack(audioTrackIndex)
        val mime = trackFormat.getString(MediaFormat.KEY_MIME)!!
        var sampleRate = trackFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        var channels = trackFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

        val codec = MediaCodec.createDecoderByType(mime)
        codec.configure(trackFormat, null, null, 0)
        codec.start()

        val pcmOut = ByteArrayOutputStream()
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false

        try {
            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)!!
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(info, 10_000)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val newFmt = codec.outputFormat
                        if (newFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = newFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (newFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channels = newFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)!!
                        if (info.size > 0) {
                            val chunk = ByteArray(info.size)
                            outBuf.position(info.offset)
                            outBuf.get(chunk)
                            pcmOut.write(chunk)
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }
        } finally {
            codec.stop()
            codec.release()
            extractor.release()
        }

        val rawBytes = pcmOut.toByteArray()
        val shorts = ShortArray(rawBytes.size / 2)
        ByteBuffer.wrap(rawBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(shorts)
        return DecodedPcm(shorts, sampleRate, channels)
    }

    private fun encodeWithMediaMuxer(
        pcmBytes: ByteArray,
        sampleRate: Int,
        channels: Int,
        mimeType: String,
        muxerFormat: Int,
        bitRate: Int,
        outFile: File
    ) {
        val format = MediaFormat.createAudioFormat(mimeType, sampleRate, channels).apply {
            setInteger(MediaFormat.KEY_BIT_RATE, bitRate)
            if (mimeType == MediaFormat.MIMETYPE_AUDIO_AAC) {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            }
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        }

        val encoder = MediaCodec.createEncoderByType(mimeType)
        encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        encoder.start()

        val muxer = MediaMuxer(outFile.absolutePath, muxerFormat)
        var trackIndex = -1
        var muxerStarted = false

        val info = MediaCodec.BufferInfo()
        var offset = 0
        var inputDone = false
        var outputDone = false
        var totalSamplesFed = 0L
        val bytesPerFrame = channels * 2

        try {
            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = encoder.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val inBuf = encoder.getInputBuffer(inIdx)!!
                        inBuf.clear()
                        if (offset >= pcmBytes.size) {
                            encoder.queueInputBuffer(
                                inIdx, 0, 0,
                                (totalSamplesFed * 1_000_000L) / sampleRate,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            inputDone = true
                        } else {
                            val chunkSize = min(inBuf.remaining(), pcmBytes.size - offset)
                            inBuf.put(pcmBytes, offset, chunkSize)
                            val ptsUs = (totalSamplesFed * 1_000_000L) / sampleRate
                            totalSamplesFed += (chunkSize / bytesPerFrame)
                            offset += chunkSize
                            encoder.queueInputBuffer(inIdx, 0, chunkSize, ptsUs, 0)
                        }
                    }
                }

                val outIdx = encoder.dequeueOutputBuffer(info, 10_000)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        if (muxerStarted) throw IllegalStateException("Format changed twice")
                        trackIndex = muxer.addTrack(encoder.outputFormat)
                        muxer.start()
                        muxerStarted = true
                    }
                    outIdx >= 0 -> {
                        val encodedBuf = encoder.getOutputBuffer(outIdx)!!
                        if ((info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                            info.size = 0
                        }
                        if (info.size > 0 && muxerStarted) {
                            encodedBuf.position(info.offset)
                            encodedBuf.limit(info.offset + info.size)
                            muxer.writeSampleData(trackIndex, encodedBuf, info)
                        }
                        encoder.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }
        } finally {
            encoder.stop()
            encoder.release()
            if (muxerStarted) {
                muxer.stop()
            }
            muxer.release()
        }
    }

    private fun toMono(samples: ShortArray, channels: Int): ShortArray {
        if (channels <= 1) return samples
        val frames = samples.size / channels
        val mono = ShortArray(frames)
        for (i in 0 until frames) {
            var sum = 0
            for (c in 0 until channels) {
                sum += samples[i * channels + c]
            }
            mono[i] = (sum / channels).toShort()
        }
        return mono
    }

    private fun resampleLinear(input: ShortArray, inRate: Int, outRate: Int): ShortArray {
        if (inRate == outRate || input.isEmpty()) return input
        val ratio = inRate.toDouble() / outRate.toDouble()
        val outLen = ((input.size) / ratio).toInt().coerceAtLeast(1)
        val output = ShortArray(outLen)
        for (i in 0 until outLen) {
            val pos = i * ratio
            val idx = pos.toInt()
            val frac = pos - idx
            val s0 = input[idx].toDouble()
            val s1 = if (idx + 1 < input.size) input[idx + 1].toDouble() else s0
            output[i] = (s0 + (s1 - s0) * frac).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return output
    }

    private fun resamplePerChannel(input: ShortArray, channels: Int, inRate: Int, outRate: Int): ShortArray {
        if (inRate == outRate || input.isEmpty()) return input
        if (channels <= 1) return resampleLinear(input, inRate, outRate)
        val framesIn = input.size / channels
        val ratio = inRate.toDouble() / outRate.toDouble()
        val framesOut = (framesIn / ratio).toInt().coerceAtLeast(1)
        val output = ShortArray(framesOut * channels)
        for (i in 0 until framesOut) {
            val pos = i * ratio
            val idx = pos.toInt()
            val frac = pos - idx
            for (c in 0 until channels) {
                val s0 = input[idx * channels + c].toDouble()
                val s1 = if (idx + 1 < framesIn) input[(idx + 1) * channels + c].toDouble() else s0
                output[i * channels + c] = (s0 + (s1 - s0) * frac).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }
        return output
    }

    fun shortsToLittleEndianBytes(shorts: ShortArray): ByteArray {
        val bytes = ByteArray(shorts.size * 2)
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(shorts)
        return bytes
    }
}