package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

object SupportedMedia {
    val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "opus", "ogg", "flac", "wav")
    val VIDEO_EXTENSIONS = setOf("mp4", "webm", "mkv", "mov")
    val ALL_EXTENSIONS = AUDIO_EXTENSIONS + VIDEO_EXTENSIONS
    val TEMP_EXTENSIONS = setOf("part", "ytdl", "tmp", "temp", "crdownload")
    val PODCAST_KEYWORDS = listOf("podcast", "episodio", "ep.", "charla", "entrevista")

    val PICKER_MIME_TYPES = arrayOf(
        "audio/mpeg",
        "audio/mp4",
        "audio/x-m4a",
        "audio/opus",
        "audio/ogg",
        "audio/flac",
        "audio/wav",
        "audio/x-wav",
        "audio/*",
        "video/mp4",
        "video/webm",
        "video/x-matroska",
        "video/mkv",
        "video/quicktime",
        "video/*"
    )

    fun isHiddenOrTempFile(fileName: String): Boolean {
        val trimmed = fileName.trim()
        if (trimmed.isEmpty() || trimmed.startsWith(".")) return true
        val lower = trimmed.lowercase()
        val ext = lower.substringAfterLast('.', "")
        if (ext in TEMP_EXTENSIONS) return true
        return TEMP_EXTENSIONS.any { lower.endsWith(".$it") }
    }

    fun classifyInitialCategory(
        isVideo: Boolean,
        durationMs: Long,
        title: String,
        fileName: String,
        folderName: String
    ): MediaCategory {
        // Bug 2 fix: ALL video files go strictly to VIDEO regardless of duration
        if (isVideo) return MediaCategory.VIDEO
        // PODCAST only for audio > 15 minutes OR matching podcast keywords
        if (durationMs > 15 * 60 * 1000L) return MediaCategory.PODCAST
        val haystack = "$title $fileName $folderName".lowercase()
        return if (PODCAST_KEYWORDS.any { haystack.contains(it) }) {
            MediaCategory.PODCAST
        } else {
            MediaCategory.MUSIC
        }
    }
}

data class ImportResult(
    val importedCount: Int,
    val skippedCount: Int,
    val updatedThumbCount: Int = 0,
    val folderLabel: String? = null
)

data class FolderScanOutput(
    val folderLabel: String,
    val items: List<MediaItemEntity>,
    val skippedCount: Int
)

class LocalMediaImporter(private val context: Context) {

    private companion object {
        const val MAX_THUMB_SIDE_PX = 480
        const val THUMB_JPEG_QUALITY = 76
        const val VIDEO_THUMB_SECOND_5_US = 5_000_000L
    }

    suspend fun importDocumentUris(uris: List<Uri>, folderLabel: String? = null): Pair<List<MediaItemEntity>, Int> =
        withContext(Dispatchers.IO) {
            val items = mutableListOf<MediaItemEntity>()
            var skipped = 0
            for (uri in uris) {
                try {
                    val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
                    runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
                    val entity = extractMetadata(uri, folderLabel, lrcText = "")
                    if (entity != null) {
                        items.add(entity)
                    } else {
                        skipped++
                    }
                } catch (_: Exception) {
                    // Silent skip on unreadable/partial files
                    skipped++
                }
            }
            items to skipped
        }

    suspend fun scanDocumentTree(treeUri: Uri): FolderScanOutput =
        withContext(Dispatchers.IO) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            runCatching { context.contentResolver.takePersistableUriPermission(treeUri, flags) }

            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val rootName = queryDisplayName(treeUri, rootDocId) ?: "Carpeta local"
            val discoveredMedia = mutableListOf<Triple<Uri, String, String>>() // uri, folder, fileName
            val discoveredLrc = mutableMapOf<String, Uri>() // baseNameLower -> uri

            collectDocuments(
                treeUri = treeUri,
                parentDocId = rootDocId,
                folderName = rootName,
                depth = 0,
                outMedia = discoveredMedia,
                outLrc = discoveredLrc
            )

            val items = mutableListOf<MediaItemEntity>()
            var skipped = 0
            for ((docUri, folder, fileName) in discoveredMedia) {
                val baseKey = TitleCleaner.baseNameWithoutExtension(fileName)
                val lrcText = discoveredLrc[baseKey]?.let { readTextSafely(it) }.orEmpty()
                val entity = extractMetadata(docUri, folder, lrcText)
                if (entity != null) {
                    items.add(entity)
                } else {
                    skipped++
                }
            }
            FolderScanOutput(folderLabel = rootName, items = items, skippedCount = skipped)
        }

    private fun collectDocuments(
        treeUri: Uri,
        parentDocId: String,
        folderName: String,
        depth: Int,
        outMedia: MutableList<Triple<Uri, String, String>>,
        outLrc: MutableMap<String, Uri>
    ) {
        if (depth > 4 || outMedia.size >= 500) return
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )
        runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                while (cursor.moveToNext() && outMedia.size < 500) {
                    val docId = if (idIdx >= 0) cursor.getString(idIdx) else continue
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) ?: "" else ""
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) ?: "" else ""
                    val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else -1L

                    if (name.startsWith(".")) continue // Ignore hidden files/folders

                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        val subFolder = name.ifBlank { folderName }
                        collectDocuments(treeUri, docId, subFolder, depth + 1, outMedia, outLrc)
                    } else {
                        if (SupportedMedia.isHiddenOrTempFile(name)) continue
                        if (size == 0L) continue // Bug 3 fix: skip empty 0-byte files

                        val ext = name.substringAfterLast('.', "").lowercase()
                        if (ext == "lrc") {
                            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                            outLrc[TitleCleaner.baseNameWithoutExtension(name)] = docUri
                            continue
                        }

                        val isSupported = ext in SupportedMedia.ALL_EXTENSIONS ||
                            mime.startsWith("audio/") || mime.startsWith("video/")
                        if (isSupported) {
                            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                            outMedia.add(Triple(docUri, folderName, name))
                        }
                    }
                }
            }
        }
    }

    private fun readTextSafely(uri: Uri): String {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { reader ->
                reader.readText().take(65_000)
            }.orEmpty()
        }.getOrDefault("")
    }

    private fun queryDisplayName(treeUri: Uri, docId: String): String? {
        val uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null, null, null
            )?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }

    private fun extractMetadata(uri: Uri, folderOverride: String?, lrcText: String): MediaItemEntity? {
        val resolver = context.contentResolver
        var fileName = "archivo_local"
        var fileSize = -1L

        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) cursor.getString(nameIdx)?.let { fileName = it }
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) fileSize = cursor.getLong(sizeIdx)
                    }
                }
        }

        // Bug 3 fix: filter hidden, temp, or 0-byte incomplete files
        if (SupportedMedia.isHiddenOrTempFile(fileName) || fileSize == 0L) {
            return null
        }

        val mime = resolver.getType(uri) ?: ""
        val ext = fileName.substringAfterLast('.', "").lowercase().ifBlank {
            when {
                mime.contains("opus") -> "opus"
                mime.contains("mpeg") -> "mp3"
                mime.contains("matroska") || mime.contains("mkv") -> "mkv"
                mime.contains("mp4") && mime.startsWith("video") -> "mp4"
                mime.contains("mp4") || mime.contains("m4a") -> "m4a"
                mime.contains("ogg") -> "ogg"
                mime.contains("flac") -> "flac"
                mime.contains("wav") -> "wav"
                mime.contains("webm") -> "webm"
                mime.contains("quicktime") -> "mov"
                else -> ""
            }
        }

        if (ext.isBlank() || ext in SupportedMedia.TEMP_EXTENSIONS) return null
        val isVideo = ext in SupportedMedia.VIDEO_EXTENSIONS || mime.startsWith("video/")
        if (ext !in SupportedMedia.ALL_EXTENSIONS && !mime.startsWith("audio/") && !mime.startsWith("video/")) {
            return null
        }

        var rawTitle: String? = null
        var artist: String? = null
        var album: String? = null
        var durationMs = 0L
        var coverPath: String? = null
        var hasVideoTrack = isVideo

        val cachedCover = existingCoverFile(uri.toString())
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            rawTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.trim()
            artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.trim()
                ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)?.trim()
            album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.trim()
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val hasVideoMeta = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)
            if (hasVideoMeta.equals("yes", ignoreCase = true)) {
                hasVideoTrack = true
            }

            if (durationMs <= 0L) {
                // Bug 3 fix: silently skip incomplete/still-downloading files with invalid duration
                return null
            }

            if (cachedCover.exists()) {
                coverPath = cachedCover.absolutePath
            } else {
                val picBytes = runCatching { retriever.embeddedPicture }.getOrNull()
                if (picBytes != null && picBytes.isNotEmpty()) {
                    coverPath = saveDownscaledBytes(cachedCover, picBytes)
                } else if (hasVideoTrack) {
                    // Part 2.A.2: Extract video thumbnail around second 5 (fallback for shorter clips)
                    val sampleTimeUs = when {
                        durationMs >= 7_000L -> VIDEO_THUMB_SECOND_5_US
                        durationMs >= 1_500L -> durationMs * 300L
                        else -> 0L
                    }
                    val frame = runCatching {
                        retriever.getFrameAtTime(sampleTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    }.getOrNull() ?: runCatching {
                        retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    }.getOrNull()
                    if (frame != null) {
                        coverPath = saveDownscaledBitmap(cachedCover, frame)
                        runCatching { frame.recycle() }
                    }
                }
            }
        } catch (_: Throwable) {
            // Silently ignore unreadable / partially downloaded files
            return null
        } finally {
            runCatching { retriever.release() }
        }

        // Silent final guard for invalid duration
        if (durationMs <= 0L) return null

        val parsed = TitleCleaner.parseArtistAndTitle(fileName)
        val finalTitle = rawTitle?.takeIf { it.isNotBlank() }?.let { TitleCleaner.cleanDisplayTitle(it) } ?: parsed.second
        val finalArtist = artist?.takeIf { it.isNotBlank() } ?: parsed.first
        val finalAlbum = album?.takeIf { it.isNotBlank() } ?: (folderOverride ?: "Archivo local")
        val finalFolder = folderOverride ?: if (hasVideoTrack) "Videos / Seal" else "Importados"

        val category = SupportedMedia.classifyInitialCategory(
            isVideo = hasVideoTrack,
            durationMs = durationMs,
            title = finalTitle,
            fileName = fileName,
            folderName = finalFolder
        )

        val resolvedMime = mime.ifBlank {
            when {
                ext == "mkv" -> "video/x-matroska"
                ext == "opus" -> "audio/opus"
                hasVideoTrack -> "video/$ext"
                else -> "audio/$ext"
            }
        }

        return MediaItemEntity(
            uriString = uri.toString(),
            title = finalTitle,
            artist = finalArtist,
            album = finalAlbum,
            folderName = finalFolder,
            fileName = fileName,
            extension = ext,
            mimeType = resolvedMime,
            isVideo = hasVideoTrack,
            isPodcast = category == MediaCategory.PODCAST,
            durationMs = durationMs,
            fileSizeBytes = fileSize.coerceAtLeast(0L),
            coverPath = coverPath,
            isDemo = false,
            mediaCategory = category.id,
            categoryLocked = false,
            lrcContent = lrcText
        )
    }

    private fun existingCoverFile(key: String): File {
        val coversDir = File(context.filesDir, "covers").apply { mkdirs() }
        val hash = MessageDigest.getInstance("MD5").digest(key.toByteArray())
            .joinToString("") { "%02x".format(it) }
        return File(coversDir, "thumb_$hash.jpg")
    }

    private fun saveDownscaledBytes(target: File, bytes: ByteArray): String? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while (bounds.outWidth / sample > MAX_THUMB_SIDE_PX * 2 ||
                bounds.outHeight / sample > MAX_THUMB_SIDE_PX * 2
            ) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
            val path = saveDownscaledBitmap(target, decoded)
            decoded.recycle()
            path
        }.getOrNull()
    }

    private fun saveDownscaledBitmap(target: File, source: Bitmap): String? {
        return runCatching {
            val maxDim = maxOf(source.width, source.height)
            val scaled = if (maxDim > MAX_THUMB_SIDE_PX) {
                val ratio = MAX_THUMB_SIDE_PX.toFloat() / maxDim.toFloat()
                val newW = (source.width * ratio).roundToInt().coerceAtLeast(1)
                val newH = (source.height * ratio).roundToInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(source, newW, newH, true)
            } else {
                source
            }
            FileOutputStream(target).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, THUMB_JPEG_QUALITY, out)
            }
            if (scaled !== source) {
                scaled.recycle()
            }
            target.absolutePath
        }.getOrNull()
    }

    /**
     * Copies and downscales an image picked via the zero-permission Android Photo Picker
     * into app-private storage (`filesDir/covers/`), returning the new absolute file path.
     * Never modifies the original gallery file.
     */
    suspend fun saveCustomCoverFromUri(
        uri: Uri,
        keyPrefix: String,
        maxDimPx: Int = 720,
        jpegQuality: Int = 84
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val coversDir = File(context.filesDir, "covers").apply { mkdirs() }
            val safePrefix = keyPrefix.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val target = File(coversDir, "${safePrefix}_${System.currentTimeMillis()}.jpg")

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            var sample = 1
            if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                while (bounds.outWidth / sample > maxDimPx * 2 ||
                    bounds.outHeight / sample > maxDimPx * 2
                ) {
                    sample *= 2
                }
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@runCatching null

            val maxSide = maxOf(decoded.width, decoded.height)
            val scaled = if (maxSide > maxDimPx) {
                val ratio = maxDimPx.toFloat() / maxSide.toFloat()
                val newW = (decoded.width * ratio).roundToInt().coerceAtLeast(1)
                val newH = (decoded.height * ratio).roundToInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(decoded, newW, newH, true)
            } else {
                decoded
            }
            FileOutputStream(target).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, jpegQuality, out)
            }
            if (scaled !== decoded) {
                scaled.recycle()
            }
            decoded.recycle()
            target.absolutePath
        }.getOrNull()
    }

    /**
     * Extracts a video frame from the referenced local track URI (preferring ~25% or 5s)
     * and saves it as a local cover JPEG inside `filesDir/covers/`.
     */
    suspend fun extractFrameCoverFromTrack(
        uriString: String,
        durationMs: Long,
        keyPrefix: String,
        positionOverrideMs: Long? = null
    ): String? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            val uri = Uri.parse(uriString)
            retriever.setDataSource(context, uri)
            val sampleTimeUs = when {
                positionOverrideMs != null && positionOverrideMs > 0L -> positionOverrideMs * 1000L
                durationMs >= 20_000L -> (durationMs / 4L) * 1000L
                durationMs >= 7_000L -> VIDEO_THUMB_SECOND_5_US
                durationMs >= 1_500L -> durationMs * 300L
                else -> 0L
            }
            val frame = runCatching {
                retriever.getFrameAtTime(sampleTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }.getOrNull() ?: runCatching {
                retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }.getOrNull() ?: return@withContext null

            val coversDir = File(context.filesDir, "covers").apply { mkdirs() }
            val safePrefix = keyPrefix.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val target = File(coversDir, "${safePrefix}_frame_${System.currentTimeMillis()}.jpg")
            val path = saveDownscaledBitmap(target, frame)
            runCatching { frame.recycle() }
            path
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun generateRealDemoAudio(): List<MediaItemEntity> = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "demo_audio").apply { mkdirs() }
        data class DemoSpec(
            val fileName: String,
            val title: String,
            val artist: String,
            val album: String,
            val notes: String,
            val lrc: String,
            val category: MediaCategory,
            val durationSec: Int,
            val freqs: List<Double>,
            val tempoBpm: Double
        )

        val specs = listOf(
            DemoSpec(
                fileName = "demo_brisa_lofi.wav",
                title = "Brisa Nocturna (Demo)",
                artist = "Localify Synth",
                album = "Sesión Local Vol. 1",
                notes = "Pista WAV local de demostración.\nPrueba Crossfade, Normalización y el ecualizador Nocturno.",
                lrc = """
                    [00:00.00]♪ Intro instrumental suave
                    [00:04.50]Luces lila y verde en la pantalla
                    [00:09.00]Tu música local siempre contigo
                    [00:14.00]Sin nube, sin cortes, segundo plano activo
                    [00:19.50]Toca cualquier línea para saltar al segundo exacto
                    [00:24.00]♪ Cierre armónico
                """.trimIndent(),
                category = MediaCategory.MUSIC,
                durationSec = 28,
                freqs = listOf(220.0, 261.63, 329.63, 392.0),
                tempoBpm = 76.0
            ),
            DemoSpec(
                fileName = "demo_pulso_neon.wav",
                title = "Pulso de Cristal (Demo)",
                artist = "Lila Glass Lab",
                album = "Sesión Local Vol. 1",
                notes = "Arpegio cristalino generado en almacenamiento local.\nIdeal para probar crossfade de 3–5 segundos.",
                lrc = "",
                category = MediaCategory.MUSIC,
                durationSec = 24,
                freqs = listOf(293.66, 349.23, 440.0, 523.25),
                tempoBpm = 104.0
            ),
            DemoSpec(
                fileName = "demo_horizonte_ambient.wav",
                title = "Horizonte Analógico (Demo)",
                artist = "Tape Drift",
                album = "Ambiente Offline",
                notes = "Pad armónico cálido para probar el temporizador de apagado y normalización de volumen.",
                lrc = "",
                category = MediaCategory.MUSIC,
                durationSec = 32,
                freqs = listOf(196.0, 246.94, 293.66, 392.0),
                tempoBpm = 62.0
            ),
            DemoSpec(
                fileName = "demo_ep01_audio_local.wav",
                title = "Ep. 01 · Guía Seal Offline (Demo)",
                artist = "Localify Podcast",
                album = "Notas Offline",
                notes = "00:00 Vincula tu carpeta de descargas de Seal.\n00:12 Usa Mover a Música / Video / Pódcast en cualquier archivo.\n00:25 Exporta playlists en .m3u o respaldo JSON.",
                lrc = "",
                category = MediaCategory.PODCAST,
                durationSec = 38,
                freqs = listOf(174.61, 220.0, 261.63, 349.23),
                tempoBpm = 88.0
            )
        )

        val result = mutableListOf<MediaItemEntity>()
        for (spec in specs) {
            val file = File(dir, spec.fileName)
            if (!file.exists()) {
                writeAmbientWav(file, spec.durationSec, spec.freqs, spec.tempoBpm)
            }
            val uri = Uri.fromFile(file)
            result.add(
                MediaItemEntity(
                    uriString = uri.toString(),
                    title = spec.title,
                    artist = spec.artist,
                    album = spec.album,
                    folderName = if (spec.category == MediaCategory.PODCAST) "Podcasts demo" else "Música demo",
                    fileName = spec.fileName,
                    extension = "wav",
                    mimeType = "audio/wav",
                    isVideo = false,
                    isPodcast = spec.category == MediaCategory.PODCAST,
                    durationMs = spec.durationSec * 1000L,
                    fileSizeBytes = file.length(),
                    coverPath = null,
                    notes = spec.notes,
                    isDemo = true,
                    mediaCategory = spec.category.id,
                    categoryLocked = false,
                    lrcContent = spec.lrc
                )
            )
        }
        result
    }

    private fun writeAmbientWav(file: File, durationSec: Int, chordFreqs: List<Double>, bpm: Double) {
        val sampleRate = 22050
        val totalSamples = sampleRate * durationSec
        val pcmData = ByteArray(totalSamples * 2)
        val beatDuration = 60.0 / bpm
        val buf = ByteBuffer.wrap(pcmData).order(ByteOrder.LITTLE_ENDIAN)

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val barIdx = ((t / (beatDuration * 4.0)).toInt()) % chordFreqs.size
            val root = chordFreqs[barIdx]
            val localBarT = t % (beatDuration * 4.0)
            val env = (1.0 - exp(-localBarT * 6.0)) * exp(-localBarT * 0.55)
            val arpIdx = ((t / (beatDuration * 0.5)).toInt()) % chordFreqs.size
            val arpFreq = chordFreqs[arpIdx] * 2.0
            val arpT = t % (beatDuration * 0.5)
            val arpEnv = (1.0 - exp(-arpT * 28.0)) * exp(-arpT * 5.0)

            val pad = (
                sin(2.0 * PI * root * t) * 0.42 +
                    sin(2.0 * PI * (root * 1.5) * t) * 0.22 +
                    sin(2.0 * PI * (root * 0.5) * t) * 0.18
                ) * env
            val bell = sin(2.0 * PI * arpFreq * t) * arpEnv * 0.22
            val masterFade = when {
                t < 0.8 -> t / 0.8
                t > durationSec - 1.5 -> ((durationSec - t) / 1.5).coerceAtLeast(0.0)
                else -> 1.0
            }
            val sample = ((pad + bell) * masterFade * 0.52).coerceIn(-0.98, 0.98)
            buf.putShort((sample * Short.MAX_VALUE).toInt().toShort())
        }

        FileOutputStream(file).use { out ->
            val byteRate = sampleRate * 2
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            header.put("RIFF".toByteArray())
            header.putInt(36 + pcmData.size)
            header.put("WAVE".toByteArray())
            header.put("fmt ".toByteArray())
            header.putInt(16)
            header.putShort(1)
            header.putShort(1)
            header.putInt(sampleRate)
            header.putInt(byteRate)
            header.putShort(2)
            header.putShort(16)
            header.put("data".toByteArray())
            header.putInt(pcmData.size)
            out.write(header.array())
            out.write(pcmData)
        }
    }
}
