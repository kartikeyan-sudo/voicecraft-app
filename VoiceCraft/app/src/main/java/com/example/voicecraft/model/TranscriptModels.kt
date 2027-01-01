package com.example.voicecraft.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class WordTimestamp(
    val word: String,
    val startSec: Double,
    val endSec: Double,
    val confidence: Double
)

data class TranscriptionResult(
    val languageCode: String,
    val fullText: String,
    val words: List<WordTimestamp>
)

enum class ExportFormat(val extension: String, val mimeType: String, val label: String) {
    SRT_PHRASES("srt", "application/x-subrip", "SRT (Phrases)"),
    SRT_WORDS("srt", "application/x-subrip", "SRT (Word-Level)"),
    WORD_TIMESTAMPS("txt", "text/plain", "Word Timestamps (.txt)"),
    JSON("json", "application/json", "JSON (.json)")
}

object TranscriptFormatter {

    fun format(result: TranscriptionResult, format: ExportFormat): String {
        return when (format) {
            ExportFormat.SRT_PHRASES -> toSrtPhrases(result.words, result.fullText)
            ExportFormat.SRT_WORDS -> toSrtWordLevel(result.words)
            ExportFormat.WORD_TIMESTAMPS -> toWordLevelText(result.words)
            ExportFormat.JSON -> toJson(result)
        }
    }

    private fun toWordLevelText(words: List<WordTimestamp>): String {
        if (words.isEmpty()) return "No words detected."
        return words.joinToString("\n") { w ->
            "[${formatTimestampDot(w.startSec)} --> ${formatTimestampDot(w.endSec)}] ${w.word} (conf=${String.format(Locale.US, "%.2f", w.confidence)})"
        }
    }

    private fun toSrtWordLevel(words: List<WordTimestamp>): String {
        if (words.isEmpty()) return ""
        return words.mapIndexed { index, w ->
            "${index + 1}\n${formatSrtTime(w.startSec)} --> ${formatSrtTime(w.endSec)}\n${w.word}\n"
        }.joinToString("\n")
    }

    private fun toSrtPhrases(words: List<WordTimestamp>, fallbackText: String): String {
        if (words.isEmpty()) {
            return if (fallbackText.isBlank()) "" else "1\n00:00:00,000 --> 00:00:05,000\n$fallbackText\n"
        }
        val sb = StringBuilder()
        val group = mutableListOf<WordTimestamp>()
        var cueIndex = 1

        fun flushGroup() {
            if (group.isEmpty()) return
            val start = group.first().startSec
            val end = group.last().endSec
            val line = group.joinToString(" ") { it.word }
            sb.append("${cueIndex++}\n")
            sb.append("${formatSrtTime(start)} --> ${formatSrtTime(end)}\n")
            sb.append("$line\n\n")
            group.clear()
        }

        for (w in words) {
            if (group.isNotEmpty()) {
                val gap = w.startSec - group.last().endSec
                if (gap > 0.8 || group.size >= 8) {
                    flushGroup()
                }
            }
            group.add(w)
        }
        flushGroup()
        return sb.toString()
    }

    private fun toJson(result: TranscriptionResult): String {
        val root = JSONObject()
        root.put("language", result.languageCode)
        root.put("text", result.fullText)
        root.put("word_count", result.words.size)

        val wordsArray = JSONArray()
        for (w in result.words) {
            val obj = JSONObject()
            obj.put("word", w.word)
            obj.put("start", w.startSec)
            obj.put("end", w.endSec)
            obj.put("confidence", w.confidence)
            wordsArray.put(obj)
        }
        root.put("words", wordsArray)
        return root.toString(2)
    }

    private fun formatSrtTime(seconds: Double): String {
        val totalMs = (seconds * 1000.0).toLong().coerceAtLeast(0L)
        val hours = totalMs / 3_600_000
        val minutes = (totalMs % 3_600_000) / 60_000
        val secs = (totalMs % 60_000) / 1000
        val ms = totalMs % 1000
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, minutes, secs, ms)
    }

    private fun formatTimestampDot(seconds: Double): String {
        val totalMs = (seconds * 1000.0).toLong().coerceAtLeast(0L)
        val hours = totalMs / 3_600_000
        val minutes = (totalMs % 3_600_000) / 60_000
        val secs = (totalMs % 60_000) / 1000
        val ms = totalMs % 1000
        return String.format(Locale.US, "%02d:%02d:%02d.%03d", hours, minutes, secs, ms)
    }
}