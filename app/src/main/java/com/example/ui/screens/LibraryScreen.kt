package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.FormatUtils
import com.example.data.MediaCategory
import com.example.data.MediaItemEntity
import com.example.data.PlaylistModel
import com.example.player.PlaybackState
import com.example.ui.LibraryFilter
import com.example.ui.LocalifyUiState
import com.example.ui.components.CompactTrackRow
import com.example.ui.components.PlaylistArtwork
import com.example.ui.theme.LocalLocalifyExtras

@Composable
fun LibraryScreen(
    uiState: LocalifyUiState,
    playbackState: PlaybackState,
    bottomPadding: PaddingValues,
    onSelectFilter: (LibraryFilter) -> Unit,
    onOpenPlaylist: (Long?) -> Unit,
    onCreatePlaylistClick: () -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onRemoveFromPlaylist: (Long, Long) -> Unit,
    onImportFolder: () -> Unit,
    onImportM3u: () -> Unit,
    onReindexFolders: () -> Unit,
    onOpenBackupSheet: () -> Unit,
    onOpenUsbExport: () -> Unit,
    onClearDemoAudio: () -> Unit,
    onPlayTrack: (MediaItemEntity, List<MediaItemEntity>) -> Unit,
    onToggleFavorite: (MediaItemEntity) -> Unit,
    onAddToQueue: (MediaItemEntity) -> Unit,
    onAddToPlaylist: (MediaItemEntity) -> Unit,
    onSetCategory: (MediaItemEntity, MediaCategory) -> Unit,
    onDeleteTrack: (MediaItemEntity) -> Unit,
    modifier: Modifier = Modifier,
    onOpenThemeStudio: () -> Unit = {},
    onEditPlaylist: (PlaylistModel) -> Unit = {},
    onChangeCover: (MediaItemEntity) -> Unit = {},
    onOpenAiAssistant: () -> Unit = {}
) {
    val selectedPlaylist = uiState.selectedPlaylist
    if (selectedPlaylist != null) {
        BackHandler { onOpenPlaylist(null) }
        PlaylistDetailContent(
            playlist = selectedPlaylist,
            playbackState = playbackState,
            bottomPadding = bottomPadding,
            onBack = { onOpenPlaylist(null) },
            onEditPlaylist = { onEditPlaylist(selectedPlaylist) },
            onDeletePlaylist = { onDeletePlaylist(selectedPlaylist.entity.id) },
            onOpenUsbExport = onOpenUsbExport,
            onPlayTrack = onPlayTrack,
            onToggleFavorite = onToggleFavorite,
            onAddToQueue = onAddToQueue,
            onAddToPlaylist = onAddToPlaylist,
            onSetCategory = onSetCategory,
            onRemoveTrackFromPlaylist = { trackId ->
                onRemoveFromPlaylist(selectedPlaylist.entity.id, trackId)
            },
            onDeleteTrack = onDeleteTrack,
            onChangeCover = onChangeCover,
            modifier = modifier
        )
        return
    }

    val extras = LocalLocalifyExtras.current

    val displayedTracks = when (uiState.libraryFilter) {
        LibraryFilter.ALL -> uiState.allTracks
        LibraryFilter.PLAYLISTS -> emptyList()
        LibraryFilter.FAVORITES -> uiState.favorites
        LibraryFilter.HISTORY -> uiState.recentPlayed
        LibraryFilter.MUSIC -> uiState.musicTracks
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .padding(top = bottomPadding.calculateTopPadding() + 8.dp)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.library_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            IconButton(
                onClick = onOpenAiAssistant,
                modifier = Modifier.testTag("library_ai_assistant_button")
            ) {
                Icon(
                    Icons.Default.AutoAwesome,
                    contentDescription = stringResource(R.string.cd_open_ai),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(
                onClick = onOpenThemeStudio,
                modifier = Modifier.testTag("library_theme_studio_button")
            ) {
                Icon(
                    Icons.Default.Palette,
                    contentDescription = "Personalización",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(
                onClick = onReindexFolders,
                modifier = Modifier.testTag("library_reindex_button")
            ) {
                Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.reindex_folders))
            }
            IconButton(
                onClick = onOpenBackupSheet,
                modifier = Modifier.testTag("library_backup_button")
            ) {
                Icon(Icons.Default.Backup, contentDescription = stringResource(R.string.backup_json))
            }
            IconButton(
                onClick = onOpenUsbExport,
                modifier = Modifier.testTag("library_usb_button")
            ) {
                Icon(Icons.Default.Usb, contentDescription = stringResource(R.string.library_usb_export))
            }
            IconButton(
                onClick = onCreatePlaylistClick,
                modifier = Modifier.testTag("library_new_playlist_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.library_new_playlist))
            }
        }

        // Filter Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(LibraryFilter.entries) { filter ->
                val selected = uiState.libraryFilter == filter
                FilterChip(
                    selected = selected,
                    onClick = { onSelectFilter(filter) },
                    label = { Text(filter.label, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    ),
                    border = if (selected) null else BorderStroke(1.dp, extras.glassBorderColor),
                    modifier = Modifier.testTag("library_filter_${filter.name.lowercase()}")
                )
            }
            item {
                FilterChip(
                    selected = false,
                    onClick = onImportM3u,
                    leadingIcon = {
                        Icon(
                            Icons.Default.FileUpload,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Importar .m3u", maxLines = 1) },
                    border = BorderStroke(1.dp, extras.secondaryAccent.copy(alpha = 0.6f)),
                    modifier = Modifier.testTag("library_import_m3u_chip")
                )
            }
            if (uiState.hasDemoTracks) {
                item {
                    FilterChip(
                        selected = false,
                        onClick = onClearDemoAudio,
                        leadingIcon = {
                            Icon(Icons.Outlined.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(stringResource(R.string.library_clear_demo), maxLines = 1) },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = 6.dp,
                bottom = bottomPadding.calculateBottomPadding() + 20.dp
            ),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Playlists Section (Dynamic + Manual in ALL and PLAYLISTS modes)
            if (uiState.libraryFilter == LibraryFilter.ALL || uiState.libraryFilter == LibraryFilter.PLAYLISTS) {
                if (uiState.dynamicPlaylists.isNotEmpty()) {
                    item {
                        Text(
                            text = "Listas automáticas",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                    items(uiState.dynamicPlaylists, key = { "dyn_${it.entity.id}" }) { playlist ->
                        PlaylistRowCard(
                            playlist = playlist,
                            onClick = { onOpenPlaylist(playlist.entity.id) },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 3.dp)
                        )
                    }
                }

                if (uiState.playlists.isNotEmpty()) {
                    item {
                        Text(
                            text = "Tus playlists",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                    items(uiState.playlists, key = { "pl_${it.entity.id}" }) { playlist ->
                        PlaylistRowCard(
                            playlist = playlist,
                            onClick = { onOpenPlaylist(playlist.entity.id) },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 3.dp)
                        )
                    }
                } else if (uiState.libraryFilter == LibraryFilter.PLAYLISTS) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.QueueMusic,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.library_empty_playlists),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = onCreatePlaylistClick,
                                shape = CircleShape
                            ) {
                                Text(stringResource(R.string.library_new_playlist))
                            }
                        }
                    }
                }
            }

            if (uiState.libraryFilter != LibraryFilter.PLAYLISTS) {
                if (displayedTracks.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 36.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = stringResource(R.string.library_empty_tracks),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    if (uiState.libraryFilter == LibraryFilter.ALL && (uiState.playlists.isNotEmpty() || uiState.dynamicPlaylists.isNotEmpty())) {
                        item {
                            Text(
                                text = "Archivos (${displayedTracks.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }
                    items(displayedTracks, key = { "lib_${it.id}" }) { track ->
                        CompactTrackRow(
                            track = track,
                            isCurrent = playbackState.currentTrack?.id == track.id,
                            isPlaying = playbackState.currentTrack?.id == track.id && playbackState.isPlaying,
                            onClick = { onPlayTrack(track, displayedTracks) },
                            onToggleFavorite = { onToggleFavorite(track) },
                            onAddToQueue = { onAddToQueue(track) },
                            onAddToPlaylist = { onAddToPlaylist(track) },
                            onSetCategory = { cat -> onSetCategory(track, cat) },
                            onRemove = { onDeleteTrack(track) },
                            modifier = Modifier.padding(horizontal = 4.dp),
                            onChangeCover = { onChangeCover(track) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistRowCard(
    playlist: PlaylistModel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalLocalifyExtras.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(extras.cardCornerDp),
        color = extras.glassCardColor,
        border = BorderStroke(1.dp, extras.glassBorderColor),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlaylistArtwork(
                playlist = playlist,
                modifier = Modifier.size(52.dp),
                shape = RoundedCornerShape((extras.cardCornerDp - 6.dp).coerceAtLeast(8.dp)),
                maxSizePx = 192
            )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = playlist.entity.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (playlist.isDynamic) {
                    Surface(
                        color = extras.secondaryAccent.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = "AUTO",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = extras.secondaryAccent,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }
            Text(
                text = "${playlist.tracks.size} pistas · ${FormatUtils.formatDuration(playlist.totalDurationMs)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
}

@Composable
private fun PlaylistDetailContent(
    playlist: PlaylistModel,
    playbackState: PlaybackState,
    bottomPadding: PaddingValues,
    onBack: () -> Unit,
    onEditPlaylist: () -> Unit,
    onDeletePlaylist: () -> Unit,
    onOpenUsbExport: () -> Unit,
    onPlayTrack: (MediaItemEntity, List<MediaItemEntity>) -> Unit,
    onToggleFavorite: (MediaItemEntity) -> Unit,
    onAddToQueue: (MediaItemEntity) -> Unit,
    onAddToPlaylist: (MediaItemEntity) -> Unit,
    onSetCategory: (MediaItemEntity, MediaCategory) -> Unit,
    onRemoveTrackFromPlaylist: (Long) -> Unit,
    onDeleteTrack: (MediaItemEntity) -> Unit,
    onChangeCover: (MediaItemEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalLocalifyExtras.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .padding(top = bottomPadding.calculateTopPadding() + 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
            }
            Text(
                text = playlist.entity.name,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (playlist.isDynamic) {
                Surface(
                    color = extras.secondaryAccent.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.padding(end = 12.dp)
                ) {
                    Text(
                        text = "AUTO",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = extras.secondaryAccent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            } else {
                IconButton(
                    onClick = onEditPlaylist,
                    modifier = Modifier.testTag("playlist_edit_button")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "Editar playlist", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onDeletePlaylist) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = stringResource(R.string.delete), tint = MaterialTheme.colorScheme.error)
                }
            }
        }

        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PlaylistArtwork(
                    playlist = playlist,
                    modifier = Modifier
                        .size(72.dp)
                        .clickable(enabled = !playlist.isDynamic) { onEditPlaylist() },
                    shape = RoundedCornerShape(14.dp),
                    maxSizePx = 280
                )
                Column(modifier = Modifier.weight(1f)) {
                    if (playlist.entity.description.isNotBlank()) {
                        Text(
                            text = playlist.entity.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                    Text(
                        text = "${playlist.tracks.size} pistas · ${FormatUtils.formatDuration(playlist.totalDurationMs)} · ${FormatUtils.formatFileSize(playlist.totalSizeBytes)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        playlist.tracks.firstOrNull()?.let { onPlayTrack(it, playlist.tracks) }
                    },
                    enabled = playlist.tracks.isNotEmpty(),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.play))
                }
                OutlinedButton(
                    onClick = onOpenUsbExport,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, extras.glassBorderColor)
                ) {
                    Icon(Icons.Default.Usb, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.library_usb_export))
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = 8.dp,
                bottom = bottomPadding.calculateBottomPadding() + 20.dp
            )
        ) {
            if (playlist.tracks.isEmpty()) {
                item {
                    Text(
                        text = "Usa el menú (⋮) de cualquier pista para agregarla a esta playlist.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp)
                    )
                }
            } else {
                items(playlist.tracks, key = { "pltrack_${it.id}" }) { track ->
                    CompactTrackRow(
                        track = track,
                        isCurrent = playbackState.currentTrack?.id == track.id,
                        isPlaying = playbackState.currentTrack?.id == track.id && playbackState.isPlaying,
                        onClick = { onPlayTrack(track, playlist.tracks) },
                        onToggleFavorite = { onToggleFavorite(track) },
                        onAddToQueue = { onAddToQueue(track) },
                        onAddToPlaylist = { onAddToPlaylist(track) },
                        onSetCategory = { cat -> onSetCategory(track, cat) },
                        onRemove = {
                            if (playlist.isDynamic) onDeleteTrack(track)
                            else onRemoveTrackFromPlaylist(track.id)
                        },
                        removeLabel = if (playlist.isDynamic) null else "Quitar de playlist",
                        modifier = Modifier.padding(horizontal = 4.dp),
                        onChangeCover = { onChangeCover(track) }
                    )
                }
            }
        }
    }
}
