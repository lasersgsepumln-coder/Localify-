package com.example.data

import com.example.ui.theme.AccentTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class BackupImportReport(
    val tracksUpdated: Int,
    val playlistsRestored: Int,
    val foldersRestored: Int
)

class LocalifyBackupManager(
    private val dao: LocalifyDao,
    private val prefsManager: PreferencesManager
) {
    suspend fun buildBackupJson(currentPrefs: UserPrefs): String = withContext(Dispatchers.IO) {
        val tracks = dao.getAllTracksOnce()
        val playlists = dao.getAllPlaylistsOnce()
        val refs = dao.getAllPlaylistRefsOnce()
        val folders = dao.getLinkedFoldersOnce()
        val trackById = tracks.associateBy { it.id }

        val root = JSONObject().apply {
            put("app", "Localify")
            put("schemaVersion", 4)
            put("exportedAt", System.currentTimeMillis())

            put("prefs", JSONObject().apply {
                put("accentTheme", currentPrefs.accentTheme.id)
                put("eqPreset", currentPrefs.eqPreset.id)
                put("playbackSpeed", currentPrefs.playbackSpeed.toDouble())
                put("shuffleEnabled", currentPrefs.shuffleEnabled)
                put("repeatMode", currentPrefs.repeatMode.name)
                put("crossfadeSeconds", currentPrefs.crossfadeSeconds)
                put("normalizeVolume", currentPrefs.normalizeVolume)
                put("autoSyncOnLaunch", currentPrefs.autoSyncOnLaunch)
                put("mixWithOtherApps", currentPrefs.mixWithOtherApps)
                put("themeProfile", JSONObject(ThemeProfileBackup.toJson(currentPrefs.themeProfile)))
            })

            put("tracks", JSONArray().apply {
                tracks.forEach { t ->
                    put(JSONObject().apply {
                        put("uriString", t.uriString)
                        put("fileName", t.fileName)
                        put("fileSizeBytes", t.fileSizeBytes)
                        put("title", t.title)
                        put("artist", t.artist)
                        put("album", t.album)
                        put("folderName", t.folderName)
                        put("isFavorite", t.isFavorite)
                        put("isPodcast", t.isPodcast)
                        put("mediaCategory", t.mediaCategory)
                        put("categoryLocked", t.categoryLocked)
                        put("lastPositionMs", t.lastPositionMs)
                        put("lastPlayedAt", t.lastPlayedAt)
                        put("playCount", t.playCount)
                        put("notes", t.notes)
                        put("lrcContent", t.lrcContent)
                    })
                }
            })

            val refsByPlaylist = refs.groupBy { it.playlistId }
            put("playlists", JSONArray().apply {
                playlists.forEach { pl ->
                    put(JSONObject().apply {
                        put("name", pl.name)
                        put("description", pl.description)
                        put("createdAt", pl.createdAt)
                        put("coverPath", pl.coverPath ?: "")
                        put("items", JSONArray().apply {
                            refsByPlaylist[pl.id]
                                .orEmpty()
                                .sortedBy { it.sortOrder }
                                .forEach { ref ->
                                    val tr = trackById[ref.trackId] ?: return@forEach
                                    put(JSONObject().apply {
                                        put("uriString", tr.uriString)
                                        put("fileName", tr.fileName)
                                        put("sortOrder", ref.sortOrder)
                                    })
                                }
                        })
                    })
                }
            })

            put("linkedFolders", JSONArray().apply {
                folders.forEach { f ->
                    put(JSONObject().apply {
                        put("uriString", f.uriString)
                        put("label", f.label)
                        put("lastScannedAt", f.lastScannedAt)
                        put("mediaCount", f.mediaCount)
                    })
                }
            })
        }

        root.toString(2)
    }

    suspend fun restoreBackupJson(rawJson: String): BackupImportReport = withContext(Dispatchers.IO) {
        val root = JSONObject(rawJson)

        root.optJSONObject("prefs")?.let { p ->
            p.optString("accentTheme").takeIf { it.isNotBlank() }?.let {
                prefsManager.setAccentTheme(AccentTheme.fromId(it))
            }
            p.optString("eqPreset").takeIf { it.isNotBlank() }?.let {
                prefsManager.setEqPreset(EqPreset.fromId(it))
            }
            if (p.has("playbackSpeed")) {
                prefsManager.setPlaybackSpeed(p.optDouble("playbackSpeed", 1.0).toFloat())
            }
            if (p.has("shuffleEnabled")) {
                prefsManager.setShuffleEnabled(p.optBoolean("shuffleEnabled", false))
            }
            p.optString("repeatMode").takeIf { it.isNotBlank() }?.let { name ->
                RepeatMode.entries.firstOrNull { it.name == name }?.let {
                    prefsManager.setRepeatMode(it)
                }
            }
            if (p.has("crossfadeSeconds")) {
                prefsManager.setCrossfadeSeconds(p.optInt("crossfadeSeconds", 0))
            }
            if (p.has("normalizeVolume")) {
                prefsManager.setNormalizeVolume(p.optBoolean("normalizeVolume", false))
            }
            if (p.has("autoSyncOnLaunch")) {
                prefsManager.setAutoSyncOnLaunch(p.optBoolean("autoSyncOnLaunch", true))
            }
            if (p.has("mixWithOtherApps")) {
                prefsManager.setMixWithOtherApps(p.optBoolean("mixWithOtherApps", true))
            }
            p.optJSONObject("themeProfile")?.let { tpObj ->
                val restoredProfile = runCatching {
                    ThemeProfileBackup.fromJson(tpObj.toString(), currentWallpaperPath = null)
                }.getOrNull()
                if (restoredProfile != null) {
                    prefsManager.saveThemeProfile(restoredProfile)
                }
            }
        }

        var foldersRestored = 0
        root.optJSONArray("linkedFolders")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val uriStr = obj.optString("uriString")
                if (uriStr.isBlank()) continue
                dao.upsertLinkedFolder(
                    LinkedFolderEntity(
                        uriString = uriStr,
                        label = obj.optString("label", "Carpeta local"),
                        lastScannedAt = obj.optLong("lastScannedAt", 0L),
                        mediaCount = obj.optInt("mediaCount", 0)
                    )
                )
                foldersRestored++
            }
        }

        var tracksUpdated = 0
        root.optJSONArray("tracks")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val uriStr = obj.optString("uriString")
                val fileName = obj.optString("fileName")
                val existing = (if (uriStr.isNotBlank()) dao.getTrackByUri(uriStr) else null)
                    ?: (if (fileName.isNotBlank()) dao.getTrackByFileName(fileName) else null)
                if (existing != null) {
                    val locked = obj.optBoolean("categoryLocked", existing.categoryLocked)
                    val catStr = obj.optString("mediaCategory", existing.mediaCategory)
                        .ifBlank { existing.mediaCategory }
                    val merged = existing.copy(
                        isFavorite = obj.optBoolean("isFavorite", existing.isFavorite),
                        mediaCategory = if (locked) catStr else existing.mediaCategory,
                        categoryLocked = locked,
                        isPodcast = if (locked) catStr == MediaCategory.PODCAST.id else existing.isPodcast,
                        lastPositionMs = maxOf(obj.optLong("lastPositionMs", 0L), existing.lastPositionMs),
                        lastPlayedAt = maxOf(obj.optLong("lastPlayedAt", 0L), existing.lastPlayedAt),
                        playCount = maxOf(obj.optInt("playCount", 0), existing.playCount),
                        notes = obj.optString("notes", "").ifBlank { existing.notes },
                        lrcContent = obj.optString("lrcContent", "").ifBlank { existing.lrcContent }
                    )
                    dao.updateTrack(merged)
                    tracksUpdated++
                }
            }
        }

        var playlistsRestored = 0
        root.optJSONArray("playlists")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val name = obj.optString("name").trim()
                if (name.isBlank()) continue
                val existingPl = dao.getPlaylistByName(name)
                val backupCover = obj.optString("coverPath", "").takeIf {
                    it.isNotBlank() && java.io.File(it).exists()
                }
                val plId = existingPl?.id ?: dao.insertPlaylist(
                    PlaylistEntity(
                        name = name,
                        description = obj.optString("description", ""),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        coverPath = backupCover
                    )
                )
                val items = obj.optJSONArray("items")
                if (items != null) {
                    for (j in 0 until items.length()) {
                        val refObj = items.optJSONObject(j) ?: continue
                        val refUri = refObj.optString("uriString")
                        val refFile = refObj.optString("fileName")
                        val matchedTrack = (if (refUri.isNotBlank()) dao.getTrackByUri(refUri) else null)
                            ?: (if (refFile.isNotBlank()) dao.getTrackByFileName(refFile) else null)
                        if (matchedTrack != null) {
                            dao.insertPlaylistRef(
                                PlaylistTrackCrossRef(
                                    playlistId = plId,
                                    trackId = matchedTrack.id,
                                    sortOrder = refObj.optInt("sortOrder", j)
                                )
                            )
                        }
                    }
                }
                playlistsRestored++
            }
        }

        BackupImportReport(
            tracksUpdated = tracksUpdated,
            playlistsRestored = playlistsRestored,
            foldersRestored = foldersRestored
        )
    }
}
