package com.example.data

data class LrcLine(
    val timeMs: Long,
    val text: String
)

/**
 * Parses standard .lrc synchronized lyric files like:
 * [00:12.40]Hello world
 * [01:05.20][02:10.50]Chorus line
 */
object LrcParser {
    private val TIMESTAMP_REGEX = Regex("\\[(\\d{1,2}):(\\d{2})(?:[.:](\\d{1,3}))?\\]")

    fun parse(rawContent: String): List<LrcLine> {
        if (rawContent.isBlank()) return emptyList()
        val lines = mutableListOf<LrcLine>()
        rawContent.lineSequence().forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) return@forEach
            val matches = TIMESTAMP_REGEX.findAll(trimmed).toList()
            if (matches.isEmpty()) return@forEach
            val text = trimmed.replace(TIMESTAMP_REGEX, "").trim()
            for (match in matches) {
                val min = match.groupValues[1].toLongOrNull() ?: 0L
                val sec = match.groupValues[2].toLongOrNull() ?: 0L
                val fracStr = match.groupValues[3]
                val msFrac = when (fracStr.length) {
                    1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                    3 -> fracStr.toLongOrNull() ?: 0L
                    else -> 0L
                }
                val totalMs = min * 60_000L + sec * 1_000L + msFrac
                lines.add(LrcLine(timeMs = totalMs, text = text.ifEmpty { "♪" }))
            }
        }
        return lines.sortedBy { it.timeMs }
    }

    fun activeLineIndex(lines: List<LrcLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var idx = -1
        for (i in lines.indices) {
            if (lines[i].timeMs <= positionMs + 150L) {
                idx = i
            } else {
                break
            }
        }
        return idx
    }
}
