package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class MediaCategory(val id: String, val label: String) {
    MUSIC("MUSIC", "Música"),
    VIDEO("VIDEO", "Video"),
    PODCAST("PODCAST", "Pódcast");

    companion object {
        fun fromId(id: String?): MediaCategory =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: MUSIC
    }
}

@Entity(
    tableName = "media_items",
    indices = [Index(value = ["uriString"], unique = true)]
)
data class MediaItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uriString: String,
    val title: String,
    val artist: String,
    val album: String,
    val folderName: String,
    val fileName: String,
    val extension: String,
    val mimeType: String,
    val isVideo: Boolean,
    val isPodcast: Boolean,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val coverPath: String? = null,
    val isFavorite: Boolean = false,
    val lastPositionMs: Long = 0L,
    val lastPlayedAt: Long = 0L,
    val playCount: Int = 0,
    val notes: String = "",
    val dateAdded: Long = System.currentTimeMillis(),
    val isDemo: Boolean = false,
    val mediaCategory: String = MediaCategory.MUSIC.id,
    val categoryLocked: Boolean = false,
    val lrcContent: String = ""
) {
    val category: MediaCategory
        get() = MediaCategory.fromId(mediaCategory)

    val isVideoCategory: Boolean
        get() = category == MediaCategory.VIDEO

    val isPodcastCategory: Boolean
        get() = category == MediaCategory.PODCAST

    val isMusicCategory: Boolean
        get() = category == MediaCategory.MUSIC

    val shouldResumeProgress: Boolean
        get() = isPodcastCategory || isVideoCategory || durationMs >= 10 * 60 * 1000L
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val coverPath: String? = null
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = MediaItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["trackId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("playlistId"), Index("trackId")]
)
data class PlaylistTrackCrossRef(
    val playlistId: Long,
    val trackId: Long,
    val sortOrder: Int
)

@Entity(
    tableName = "linked_folders",
    indices = [Index(value = ["uriString"], unique = true)]
)
data class LinkedFolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uriString: String,
    val label: String,
    val lastScannedAt: Long = System.currentTimeMillis(),
    val mediaCount: Int = 0
)

data class PlaylistModel(
    val entity: PlaylistEntity,
    val tracks: List<MediaItemEntity>,
    val isDynamic: Boolean = false
) {
    val totalDurationMs: Long get() = tracks.sumOf { it.durationMs }
    val totalSizeBytes: Long get() = tracks.sumOf { it.fileSizeBytes }
}
