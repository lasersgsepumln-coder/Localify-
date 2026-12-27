package com.example.data

/**
 * Cleans typical download noise from media titles visually without altering
 * the real filename on disk.
 */
object TitleCleaner {

    private val NOISE_PATTERNS = listOf(
        // Bracketed video/audio tags (case-insensitive)
        Regex("\\[\\s*(official\\s*(music\\s*)?video|official\\s*audio|lyric\\s*video|lyrics|visualizer|hd|4k|8k|1080p|720p|480p|60fps|mv|m/v|audio|video\\s*oficial|audio\\s*oficial|sub\\.?\\s*español|espanol|remastered|clean|explicit|hq|flac|mp3|feat\\.?[^\\]]*)\\s*\\]", RegexOption.IGNORE_CASE),
        // Parenthetical download tags
        Regex("\\(\\s*(official\\s*(music\\s*)?video|official\\s*audio|lyric\\s*video|lyrics|visualizer|hd|4k|8k|1080p|720p|480p|60fps|mv|m/v|audio|video\\s*oficial|audio\\s*oficial|sub\\.?\\s*español|espanol|remastered\\s*\\d*|clean|explicit|hq|audio\\s*only|video\\s*clip|en\\s*vivo|live\\s*performance)\\s*\\)", RegexOption.IGNORE_CASE),
        // YouTube / Seal IDs at end: [dQw4w9WgXcQ]
        Regex("\\s*\\[[a-zA-Z0-9_-]{8,15}\\]$"),
        // Standalone resolution markers
        Regex("\\b(2160p|1440p|1080p|720p|480p|360p|HDR|60fps)\\b", RegexOption.IGNORE_CASE),
        // Leading track numbers: "01 - ", "02. "
        Regex("^\\d{1,3}\\s*[.\\-)]\\s*")
    )

    fun cleanDisplayTitle(raw: String): String {
        var result = raw.replace('_', ' ').trim()
        for (pattern in NOISE_PATTERNS) {
            result = result.replace(pattern, " ")
        }
        return result
            .replace(Regex("\\s{2,}"), " ")
            .trim(' ', '-', '·', '|', '_')
            .ifBlank { raw.trim() }
    }

    fun parseArtistAndTitle(rawFileName: String): Pair<String, String> {
        val base = rawFileName.substringBeforeLast('.')
        val cleaned = cleanDisplayTitle(base)
        val parts = cleaned.split(" - ").map { it.trim() }.filter { it.isNotEmpty() }
        return when {
            parts.size >= 2 -> parts[0] to cleanDisplayTitle(parts.drop(1).joinToString(" - "))
            cleaned.isNotEmpty() -> "Archivo local" to cleaned
            else -> "Archivo local" to "Pista local"
        }
    }

    fun baseNameWithoutExtension(fileName: String): String {
        return fileName.substringBeforeLast('.').trim().lowercase()
    }
}
