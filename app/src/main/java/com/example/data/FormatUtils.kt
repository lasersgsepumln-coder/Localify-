package com.example.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class UsbCompatibilityReport(
    val incompatibleCount: Int,
    val detectedFormats: List<String>
)

object FormatUtils {

    private val CAR_INCOMPATIBLE_EXTS = setOf("opus", "webm")

    fun formatDuration(ms: Long): String {
        if (ms <= 0L) return "0:00"
        val totalSeconds = ms / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0) {
            "%d:%02d:%02d".format(hours, minutes, seconds)
        } else {
            "%d:%02d".format(minutes, seconds)
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 KB"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> "%.2f GB".format(Locale.US, gb)
            mb >= 1.0 -> "%.1f MB".format(Locale.US, mb)
            else -> "%.0f KB".format(Locale.US, kb)
        }
    }

    fun formatSpeed(speed: Float): String {
        return if (speed % 1f == 0f) {
            "${speed.toInt()}.0x"
        } else {
            "%.1fx".format(Locale.US, speed)
        }
    }

    /**
     * Checks whether selected USB export files include formats poorly supported
     * on older car stereos or portable speakers (.opus, .webm).
     */
    fun checkUsbCompatibility(tracks: List<MediaItemEntity>): UsbCompatibilityReport {
        val flagged = tracks.filter { it.extension.lowercase() in CAR_INCOMPATIBLE_EXTS }
        val formats = flagged.map { ".${it.extension.lowercase()}" }.distinct().sorted()
        return UsbCompatibilityReport(
            incompatibleCount = flagged.size,
            detectedFormats = formats
        )
    }

    fun buildUsbExportSummary(
        listTitle: String,
        tracks: List<MediaItemEntity>
    ): String {
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        val totalDuration = formatDuration(tracks.sumOf { it.durationMs })
        val totalSize = formatFileSize(tracks.sumOf { it.fileSizeBytes })
        val compat = checkUsbCompatibility(tracks)
        val sb = StringBuilder()
        sb.appendLine("LOCALIFY · LISTA PARA USB / CARPETA")
        sb.appendLine("Lista: $listTitle")
        sb.appendLine("Generado: $dateStr")
        sb.appendLine("Total: ${tracks.size} archivos | $totalDuration | $totalSize")
        if (compat.incompatibleCount > 0) {
            sb.appendLine("Aviso compatibilidad auto/bocinas: ${compat.incompatibleCount} archivos (${compat.detectedFormats.joinToString(", ")})")
        }
        sb.appendLine("----------------------------------------")
        tracks.forEachIndexed { index, track ->
            val num = (index + 1).toString().padStart(2, '0')
            val typeTag = "${track.category.label.uppercase()}·${track.extension.uppercase()}"
            val dur = formatDuration(track.durationMs)
            val size = formatFileSize(track.fileSizeBytes)
            sb.appendLine("$num. ${track.title} — ${track.artist} [$typeTag · $dur · $size]")
            sb.appendLine("    Carpeta: ${track.folderName} | Archivo: ${track.fileName}")
        }
        sb.appendLine("----------------------------------------")
        sb.appendLine("Nota: Exportación segura de solo resumen (sin modificar carpetas externas).")
        return sb.toString()
    }

    fun buildM3u8Content(tracks: List<MediaItemEntity>): String {
        val sb = StringBuilder()
        sb.appendLine("#EXTM3U")
        tracks.forEach { track ->
            val seconds = (track.durationMs / 1000L).toInt()
            sb.appendLine("#EXTINF:$seconds,${track.artist} - ${track.title}")
            sb.appendLine(track.fileName)
        }
        return sb.toString()
    }

    /**
     * Parses .m3u / .m3u8 playlist lines into ordered file/URI references.
     */
    fun parseM3uEntries(rawContent: String): List<String> {
        return rawContent.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .map { it.substringAfterLast('/').substringAfterLast('\\') }
            .toList()
    }
}
