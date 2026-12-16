package com.example.data.sync

import android.content.Context
import android.net.Uri
import com.example.data.model.ParsedRoomTelemetry
import com.example.data.model.ParsedScoreRow
import com.example.data.model.SyncSource
import com.example.data.model.TournamentStatus
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

object ScreenshotOcrScanner {

    suspend fun scanUri(context: Context, imageUri: Uri): Result<ParsedRoomTelemetry> {
        return try {
            val rawText = withContext(Dispatchers.IO) {
                val image = InputImage.fromFilePath(context, imageUri)
                val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                try {
                    recognizer.process(image).await().text
                } finally {
                    recognizer.close()
                }
            }
            if (rawText.isBlank()) {
                Result.failure(IllegalStateException("No readable text detected in the selected screenshot."))
            } else {
                Result.success(parseScarfallScreenshotText(rawText))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun parseScarfallScreenshotText(rawText: String): ParsedRoomTelemetry {
        val roomCodeRegex = Regex(
            pattern = """(?i)(?:room\s*id|room\s*code|lobby\s*id|room)\s*[:#=\-]?\s*([A-Z0-9][A-Z0-9\-_]{3,20})"""
        )
        val fallbackIdRegex = Regex("""(?i)\bID\s*[:#=\-]?\s*([A-Z0-9\-]{5,18})""")
        val passwordRegex = Regex(
            pattern = """(?i)(?:pass(?:word)?|pwd|pin)\s*[:#=\-]?\s*([A-Za-z0-9@#_\-]{2,20})"""
        )
        val slotsRegex = Regex("""(?i)(?:players?|slots?|joined)?\s*[:\-]?\s*(\d{1,3})\s*/\s*(\d{1,3})""")
        val scoreLineRegex = Regex(
            pattern = """^\s*#?(\d{1,2})[.)\s]+([A-Za-z0-9_.\-]{2,24})\s+(\d{1,2})(?:\s*(?:kills?|elims?))?\s*$""",
            options = setOf(RegexOption.IGNORE_CASE)
        )

        val roomCode = roomCodeRegex.find(rawText)?.groupValues?.getOrNull(1)?.trim()
            ?: fallbackIdRegex.find(rawText)?.groupValues?.getOrNull(1)?.trim()

        val roomPassword = passwordRegex.find(rawText)?.groupValues?.getOrNull(1)?.trim()

        var filledSlots: Long? = null
        var maxSlots: Long? = null
        for (match in slotsRegex.findAll(rawText)) {
            val filled = match.groupValues[1].toLongOrNull() ?: continue
            val max = match.groupValues[2].toLongOrNull() ?: continue
            if (max in 2L..100L && filled in 0L..max) {
                filledSlots = filled
                maxSlots = max
                break
            }
        }

        val lower = rawText.lowercase()
        val inferredStatus = when {
            listOf("victory", "winner", "match over", "completed", "final stand").any { it in lower } ->
                TournamentStatus.COMPLETED
            listOf("in match", "match live", "dropping", "started").any { it in lower } ->
                TournamentStatus.LIVE
            listOf("waiting", "custom lobby", "open").any { it in lower } ->
                TournamentStatus.OPEN
            else -> null
        }

        val scoreRows = mutableListOf<ParsedScoreRow>()
        val seenIgns = mutableSetOf<String>()
        rawText.lines().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isBlank()) return@forEach
            val lowerLine = trimmed.lowercase()
            if (lowerLine.contains("room") || lowerLine.contains("pass") || lowerLine.contains("pwd")) {
                return@forEach
            }
            val match = scoreLineRegex.find(trimmed) ?: return@forEach
            val place = match.groupValues[1].toLongOrNull() ?: return@forEach
            val ign = match.groupValues[2].trim()
            val kills = match.groupValues[3].toLongOrNull() ?: return@forEach
            if (place in 1L..100L && kills in 0L..99L && ign.length in 2..24) {
                val key = ign.lowercase()
                if (seenIgns.add(key)) {
                    scoreRows.add(
                        ParsedScoreRow(
                            ign = ign,
                            kills = kills,
                            placement = place
                        )
                    )
                }
            }
        }

        return ParsedRoomTelemetry(
            roomCode = roomCode,
            roomPassword = roomPassword,
            filledSlots = filledSlots,
            maxSlots = maxSlots,
            status = inferredStatus,
            scoreRows = scoreRows.sortedBy { it.placement },
            rawText = rawText,
            source = SyncSource.OCR_SCREENSHOT
        )
    }
}
