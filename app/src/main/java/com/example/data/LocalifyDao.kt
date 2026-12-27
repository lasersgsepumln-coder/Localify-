package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalifyDao {

    @Query("SELECT * FROM media_items ORDER BY dateAdded DESC")
    fun observeAllTracks(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items")
    suspend fun getAllTracksOnce(): List<MediaItemEntity>

    @Query("SELECT * FROM media_items WHERE isFavorite = 1 ORDER BY title COLLATE NOCASE ASC")
    fun observeFavorites(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE mediaCategory IN ('VIDEO', 'PODCAST') ORDER BY lastPlayedAt DESC, dateAdded DESC")
    fun observeVideosAndPodcasts(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE lastPlayedAt > 0 ORDER BY lastPlayedAt DESC LIMIT 30")
    fun observeRecentPlayed(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE id = :id LIMIT 1")
    suspend fun getTrackById(id: Long): MediaItemEntity?

    @Query("SELECT * FROM media_items WHERE uriString = :uri LIMIT 1")
    suspend fun getTrackByUri(uri: String): MediaItemEntity?

    @Query("SELECT * FROM media_items WHERE fileName = :fileName LIMIT 1")
    suspend fun getTrackByFileName(fileName: String): MediaItemEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTrack(item: MediaItemEntity): Long

    @Update
    suspend fun updateTrack(item: MediaItemEntity)

    @Query(
        """
        UPDATE media_items 
        SET coverPath = COALESCE(:coverPath, coverPath),
            durationMs = CASE WHEN durationMs = 0 THEN :durationMs ELSE durationMs END,
            lrcContent = CASE WHEN lrcContent = '' THEN :lrcContent ELSE lrcContent END
        WHERE id = :id
        """
    )
    suspend fun updateMissingMetadata(id: Long, coverPath: String?, durationMs: Long, lrcContent: String)

    @Query("UPDATE media_items SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("UPDATE media_items SET lastPositionMs = :positionMs WHERE id = :id")
    suspend fun updatePosition(id: Long, positionMs: Long)

    @Query("UPDATE media_items SET lastPlayedAt = :timestamp, playCount = playCount + 1 WHERE id = :id")
    suspend fun markPlayed(id: Long, timestamp: Long)

    @Query("UPDATE media_items SET notes = :notes WHERE id = :id")
    suspend fun updateNotes(id: Long, notes: String)

    @Query("UPDATE media_items SET lrcContent = :lrcContent WHERE id = :id")
    suspend fun updateLrcContent(id: Long, lrcContent: String)

    @Query("UPDATE media_items SET mediaCategory = :category, isPodcast = :isPodcast, categoryLocked = 1 WHERE id = :id")
    suspend fun setCategoryLocked(id: Long, category: String, isPodcast: Boolean)

    @Query("UPDATE media_items SET coverPath = :coverPath WHERE id = :id")
    suspend fun updateTrackCover(id: Long, coverPath: String?)

    @Query("DELETE FROM media_items WHERE id = :id")
    suspend fun deleteTrackById(id: Long)

    @Query("DELETE FROM media_items WHERE isDemo = 1")
    suspend fun deleteAllDemoTracks()

    // Playlists
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists")
    suspend fun getAllPlaylistsOnce(): List<PlaylistEntity>

    @Query("SELECT * FROM playlist_tracks ORDER BY sortOrder ASC")
    fun observeAllPlaylistRefs(): Flow<List<PlaylistTrackCrossRef>>

    @Query("SELECT * FROM playlist_tracks ORDER BY sortOrder ASC")
    suspend fun getAllPlaylistRefsOnce(): List<PlaylistTrackCrossRef>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name, description = :description, coverPath = :coverPath WHERE id = :id")
    suspend fun updatePlaylistDetails(id: Long, name: String, description: String, coverPath: String?)

    @Query("UPDATE playlists SET coverPath = :coverPath WHERE id = :id")
    suspend fun updatePlaylistCover(id: Long, coverPath: String?)

    @Query("SELECT * FROM playlists WHERE name = :name LIMIT 1")
    suspend fun getPlaylistByName(name: String): PlaylistEntity?

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylistById(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistRef(ref: PlaylistTrackCrossRef)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: Long)

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun getMaxSortOrder(playlistId: Long): Int

    // Linked Folders
    @Query("SELECT * FROM linked_folders ORDER BY lastScannedAt DESC")
    fun observeLinkedFolders(): Flow<List<LinkedFolderEntity>>

    @Query("SELECT * FROM linked_folders")
    suspend fun getLinkedFoldersOnce(): List<LinkedFolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLinkedFolder(folder: LinkedFolderEntity): Long

    @Query("DELETE FROM linked_folders WHERE id = :folderId")
    suspend fun deleteLinkedFolder(folderId: Long)

    @Query("UPDATE linked_folders SET lastScannedAt = :timestamp, mediaCount = :count WHERE id = :folderId")
    suspend fun updateFolderScanStats(folderId: Long, timestamp: Long, count: Int)
}
