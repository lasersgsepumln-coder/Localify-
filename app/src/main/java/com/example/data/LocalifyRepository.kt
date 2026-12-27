package com.example.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.io.File

object DynamicPlaylistIds {
    const val MOST_PLAYED = -101L
    const val RECENTLY_ADDED = -102L
    const val NEVER_PLAYED = -103L
}

class LocalifyRepository(
    private val context: Context,
    private val dao: LocalifyDao,
    private val importer: LocalMediaImporter
) {
    val allTracks: Flow<List<MediaItemEntity>> = dao.observeAllTracks()
    val favorites: Flow<List<MediaItemEntity>> = dao.observeFavorites()
    val videosAndPodcasts: Flow<List<MediaItemEntity>> = dao.observeVideosAndPodcasts()
    val recentPlayed: Flow<List<MediaItemEntity>> = dao.observeRecentPlayed()
    val linkedFolders: Flow<List<LinkedFolderEntity>> = dao.observeLinkedFolders()

    val dynamicPlaylists: Flow<List<PlaylistModel>> = dao.observeAllTracks().map { tracks ->
        if (tracks.isEmpty()) return@map emptyList()
        val mostPlayed = tracks.filter { it.playCount > 0 }.sortedByDescending { it.playCount }.take(25)
        val recentlyAdded = tracks.sortedByDescending { it.dateAdded }.take(25)
        val neverPlayed = tracks.filter { it.playCount == 0 }.sortedByDescending { it.dateAdded }.take(40)
        listOf(
            PlaylistModel(
                entity = PlaylistEntity(
                    id = DynamicPlaylistIds.MOST_PLAYED,
                    name = "Más escuchadas",
                    description = "Automática · según tu historial"
                ),
                tracks = mostPlayed,
                isDynamic = true
            ),
            PlaylistModel(
                entity = PlaylistEntity(
                    id = DynamicPlaylistIds.RECENTLY_ADDED,
                    name = "Añadidas recientemente",
                    description = "Automática · últimas importaciones"
                ),
                tracks = recentlyAdded,
                isDynamic = true
            ),
            PlaylistModel(
                entity = PlaylistEntity(
                    id = DynamicPlaylistIds.NEVER_PLAYED,
                    name = "Nunca reproducidas",
                    description = "Automática · descubre tu colección"
                ),
                tracks = neverPlayed,
                isDynamic = true
            )
        )
    }

    val playlistsWithTracks: Flow<List<PlaylistModel>> = combine(
        dao.observePlaylists(),
        dao.observeAllPlaylistRefs(),
        dao.observeAllTracks()
    ) { playlists, refs, tracks ->
        val trackMap = tracks.associateBy { it.id }
        val refsByPlaylist = refs.groupBy { it.playlistId }
        playlists.map { pl ->
            val ordered = refsByPlaylist[pl.id]
                .orEmpty()
                .sortedBy { it.sortOrder }
                .mapNotNull { trackMap[it.trackId] }
            PlaylistModel(entity = pl, tracks = ordered, isDynamic = false)
        }
    }

    suspend fun importFiles(uris: List<Uri>): ImportResult {
        val (entities, skipped) = importer.importDocumentUris(uris)
        return mergeScannedEntities(entities, skipped, null)
    }

    suspend fun importFolder(treeUri: Uri): ImportResult {
        val scan = runCatching { importer.scanDocumentTree(treeUri) }.getOrNull()
            ?: return ImportResult(importedCount = 0, skippedCount = 0, folderLabel = null)
        val result = mergeScannedEntities(scan.items, scan.skippedCount, scan.folderLabel)
        runCatching {
            dao.upsertLinkedFolder(
                LinkedFolderEntity(
                    uriString = treeUri.toString(),
                    label = scan.folderLabel,
                    lastScannedAt = System.currentTimeMillis(),
                    mediaCount = scan.items.size
                )
            )
        }
        return result
    }

    /**
     * Re-scans all linked SAF folders safely. Never overwrites user playlists,
     * favorites, notes, resume positions, or manually locked categories.
     */
    suspend fun reindexAllLinkedFolders(): ImportResult {
        val folders = dao.getLinkedFoldersOnce()
        if (folders.isEmpty()) {
            return ImportResult(importedCount = 0, skippedCount = 0, folderLabel = null)
        }
        var totalAdded = 0
        var totalSkipped = 0
        var totalThumbs = 0
        for (folder in folders) {
            val treeUri = runCatching { Uri.parse(folder.uriString) }.getOrNull() ?: continue
            val scan = runCatching { importer.scanDocumentTree(treeUri) }.getOrNull() ?: continue
            val merged = mergeScannedEntities(scan.items, scan.skippedCount, scan.folderLabel)
            totalAdded += merged.importedCount
            totalSkipped += merged.skippedCount
            totalThumbs += merged.updatedThumbCount
            dao.updateFolderScanStats(
                folderId = folder.id,
                timestamp = System.currentTimeMillis(),
                count = scan.items.size
            )
        }
        return ImportResult(
            importedCount = totalAdded,
            skippedCount = totalSkipped,
            updatedThumbCount = totalThumbs,
            folderLabel = "${folders.size} carpetas"
        )
    }

    private suspend fun mergeScannedEntities(
        entities: List<MediaItemEntity>,
        skipped: Int,
        folderLabel: String?
    ): ImportResult {
        var added = 0
        var dupOrSkipped = skipped
        var updatedMeta = 0
        for (entity in entities) {
            val id = dao.insertTrack(entity)
            if (id > 0) {
                added++
            } else {
                val existing = dao.getTrackByUri(entity.uriString)
                if (existing != null) {
                    val needsCover = existing.coverPath == null && entity.coverPath != null
                    val needsDur = existing.durationMs == 0L && entity.durationMs > 0L
                    val needsLrc = existing.lrcContent.isBlank() && entity.lrcContent.isNotBlank()
                    if (needsCover || needsDur || needsLrc) {
                        dao.updateMissingMetadata(
                            id = existing.id,
                            coverPath = entity.coverPath,
                            durationMs = entity.durationMs,
                            lrcContent = entity.lrcContent
                        )
                        updatedMeta++
                    }
                }
                dupOrSkipped++
            }
        }
        return ImportResult(
            importedCount = added,
            skippedCount = dupOrSkipped,
            updatedThumbCount = updatedMeta,
            folderLabel = folderLabel
        )
    }

    suspend fun importM3uPlaylist(playlistName: String, rawContent: String): Pair<Int, Int> {
        val entries = FormatUtils.parseM3uEntries(rawContent)
        if (entries.isEmpty()) return 0 to 0
        val cleanName = playlistName.substringBeforeLast('.').ifBlank { "Lista importada" }
        val existingPl = dao.getPlaylistByName(cleanName)
        val plId = existingPl?.id ?: dao.insertPlaylist(
            PlaylistEntity(name = cleanName, description = "Importada desde .m3u")
        )
        var matched = 0
        var missing = 0
        val allTracks = dao.getAllTracksOnce()
        val byFileLower = allTracks.associateBy { it.fileName.lowercase() }
        entries.forEachIndexed { idx, entryName ->
            val track = byFileLower[entryName.lowercase()]
            if (track != null) {
                dao.insertPlaylistRef(PlaylistTrackCrossRef(plId, track.id, idx))
                matched++
            } else {
                missing++
            }
        }
        return matched to missing
    }

    suspend fun deleteLinkedFolder(folderId: Long) {
        dao.deleteLinkedFolder(folderId)
    }

    suspend fun loadDemoAudio(): Int {
        val demos = importer.generateRealDemoAudio()
        var added = 0
        for (item in demos) {
            if (dao.insertTrack(item) > 0) added++
        }
        return added
    }

    suspend fun clearDemoAudio() {
        dao.deleteAllDemoTracks()
        runCatching {
            File(context.filesDir, "demo_audio").deleteRecursively()
        }
    }

    suspend fun toggleFavorite(track: MediaItemEntity) {
        dao.setFavorite(track.id, !track.isFavorite)
    }

    suspend fun savePosition(trackId: Long, positionMs: Long) {
        dao.updatePosition(trackId, positionMs.coerceAtLeast(0L))
    }

    suspend fun markPlayed(trackId: Long) {
        dao.markPlayed(trackId, System.currentTimeMillis())
    }

    suspend fun saveNotes(trackId: Long, notes: String) {
        dao.updateNotes(trackId, notes)
    }

    suspend fun saveLrcContent(trackId: Long, lrcContent: String) {
        dao.updateLrcContent(trackId, lrcContent)
    }

    suspend fun setTrackCategoryLocked(trackId: Long, category: MediaCategory) {
        dao.setCategoryLocked(
            id = trackId,
            category = category.id,
            isPodcast = category == MediaCategory.PODCAST
        )
    }

    suspend fun updateTrackCover(trackId: Long, coverPath: String?) {
        dao.updateTrackCover(trackId, coverPath)
    }

    suspend fun clearTrackCover(trackId: Long) {
        dao.updateTrackCover(trackId, null)
    }

    suspend fun saveCustomImageFromUri(
        uri: Uri,
        keyPrefix: String,
        maxDimPx: Int = 720,
        jpegQuality: Int = 84
    ): String? = importer.saveCustomCoverFromUri(uri, keyPrefix, maxDimPx, jpegQuality)

    suspend fun extractAndSaveTrackFrame(
        track: MediaItemEntity,
        positionOverrideMs: Long? = null
    ): String? {
        val path = importer.extractFrameCoverFromTrack(
            uriString = track.uriString,
            durationMs = track.durationMs,
            keyPrefix = "track_${track.id}",
            positionOverrideMs = positionOverrideMs
        )
        if (path != null) {
            dao.updateTrackCover(track.id, path)
        }
        return path
    }

    suspend fun deleteTrack(trackId: Long) {
        dao.deleteTrackById(trackId)
    }

    suspend fun createPlaylist(name: String, description: String, coverPath: String? = null): Long {
        return dao.insertPlaylist(
            PlaylistEntity(
                name = name.trim(),
                description = description.trim(),
                coverPath = coverPath
            )
        )
    }

    suspend fun updatePlaylist(id: Long, name: String, description: String, coverPath: String?) {
        dao.updatePlaylistDetails(
            id = id,
            name = name.trim(),
            description = description.trim(),
            coverPath = coverPath
        )
    }

    suspend fun updatePlaylistCover(id: Long, coverPath: String?) {
        dao.updatePlaylistCover(id, coverPath)
    }

    suspend fun deletePlaylist(playlistId: Long) {
        dao.deletePlaylistById(playlistId)
    }

    suspend fun addTrackToPlaylist(playlistId: Long, trackId: Long) {
        val nextOrder = dao.getMaxSortOrder(playlistId) + 1
        dao.insertPlaylistRef(PlaylistTrackCrossRef(playlistId, trackId, nextOrder))
    }

    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: Long) {
        dao.removeTrackFromPlaylist(playlistId, trackId)
    }
}
