package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.outlined.Lock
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MediaCategory
import com.example.data.MediaItemEntity
import com.example.player.PlaybackState
import com.example.ui.HomeFilter
import com.example.ui.LocalifyUiState
import com.example.ui.components.AccentThemeChip
import com.example.ui.components.CompactTrackRow
import com.example.ui.components.VisualMediaCard
import com.example.ui.theme.LocalLocalifyExtras

@Composable
fun HomeScreen(
    uiState: LocalifyUiState,
    playbackState: PlaybackState,
    bottomPadding: PaddingValues,
    onToggleTheme: () -> Unit,
    onSelectHomeFilter: (HomeFilter) -> Unit,
    onImportFiles: () -> Unit,
    onImportFolder: () -> Unit,
    onReindexFolders: () -> Unit,
    onOpenBackupSheet: () -> Unit,
    onLoadDemoAudio: () -> Unit,
    onPlayTrack: (MediaItemEntity, List<MediaItemEntity>, Boolean) -> Unit,
    onToggleFavorite: (MediaItemEntity) -> Unit,
    onAddToQueue: (MediaItemEntity) -> Unit,
    onAddToPlaylist: (MediaItemEntity) -> Unit,
    onSetCategory: (MediaItemEntity, MediaCategory) -> Unit,
    onDeleteTrack: (MediaItemEntity) -> Unit,
    onOpenUsbExport: () -> Unit,
    modifier: Modifier = Modifier,
    onChangeCover: (MediaItemEntity) -> Unit = {},
    onOpenAiAssistant: () -> Unit = {}
) {
    val extras = LocalLocalifyExtras.current
    val inProgress = remember(uiState.allTracks) { uiState.inProgressTracks }
    val videosAndPodcasts = remember(uiState.videosAndPodcasts) { uiState.videosAndPodcasts }
    val musicTracks = remember(uiState.allTracks) { uiState.musicTracks }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentPadding = PaddingValues(
            top = bottomPadding.calculateTopPadding() + 8.dp,
            bottom = bottomPadding.calculateBottomPadding() + 20.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Localify",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, extras.glassBorderColor)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = extras.secondaryAccent,
                                    modifier = Modifier.size(10.dp)
                                )
                                Text(
                                    text = stringResource(R.string.badge_offline),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    Text(
                        text = "${uiState.videoOnlyTracks.size} video · ${uiState.podcastOnlyTracks.size} pod · ${musicTracks.size} música",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))
                IconButton(
                    onClick = onOpenAiAssistant,
                    modifier = Modifier.testTag("home_ai_assistant_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = stringResource(R.string.cd_open_ai),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                AccentThemeChip(
                    accentTheme = uiState.prefs.accentTheme,
                    onToggle = onToggleTheme
                )
            }
        }

        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(HomeFilter.entries) { filter ->
                    val selected = uiState.homeFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectHomeFilter(filter) },
                        label = { Text(filter.label, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            containerColor = extras.glassCardColor
                        ),
                        border = if (selected) null else BorderStroke(1.dp, extras.glassBorderColor),
                        modifier = Modifier.testTag("home_filter_${filter.name.lowercase()}")
                    )
                }
            }
        }

        if (uiState.allTracks.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = extras.glassCardColor,
                    border = BorderStroke(1.dp, extras.glassBorderColor)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                        ) {
                            Image(
                                painter = painterResource(R.drawable.img_localify_hero_1798085062442),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color.Transparent,
                                                MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                                            )
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.home_empty_title),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.home_empty_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onImportFolder,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("home_import_folder_button"),
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Vincular carpeta (Seal / Música)")
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onImportFiles,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("home_import_files_button"),
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, extras.glassBorderColor)
                                ) {
                                    Icon(Icons.Default.AudioFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Archivos", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = onOpenBackupSheet,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("home_restore_backup_button"),
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, extras.glassBorderColor)
                                ) {
                                    Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("JSON", maxLines = 1)
                                }
                            }

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.GraphicEq,
                                        contentDescription = null,
                                        tint = extras.secondaryAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = stringResource(R.string.demo_helper_text),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = onLoadDemoAudio,
                                        modifier = Modifier.testTag("load_demo_audio_button")
                                    ) {
                                        Text(
                                            text = "Probar",
                                            color = extras.secondaryAccent,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        QuickPillAction(
                            icon = Icons.Default.AutoAwesome,
                            label = "IA",
                            accent = true,
                            onClick = onOpenAiAssistant,
                            tag = "home_quick_ai"
                        )
                    }
                    item {
                        QuickPillAction(
                            icon = Icons.Default.Refresh,
                            label = if (uiState.linkedFolders.isNotEmpty()) {
                                "Reindexar (${uiState.linkedFolders.size})"
                            } else "Reindexar",
                            accent = false,
                            onClick = onReindexFolders,
                            tag = "home_reindex_folders_button"
                        )
                    }
                    item {
                        QuickPillAction(
                            icon = Icons.Default.FolderOpen,
                            label = "Carpeta",
                            accent = false,
                            onClick = onImportFolder,
                            tag = "home_quick_import_folder"
                        )
                    }
                    item {
                        QuickPillAction(
                            icon = Icons.Default.AudioFile,
                            label = "Archivos",
                            accent = false,
                            onClick = onImportFiles,
                            tag = "home_quick_import_files"
                        )
                    }
                    item {
                        QuickPillAction(
                            icon = Icons.Default.Backup,
                            label = "JSON",
                            accent = false,
                            onClick = onOpenBackupSheet,
                            tag = "home_quick_backup"
                        )
                    }
                    item {
                        QuickPillAction(
                            icon = Icons.Default.Usb,
                            label = "USB",
                            accent = false,
                            onClick = onOpenUsbExport,
                            tag = "home_quick_usb"
                        )
                    }
                }
            }

            when (uiState.homeFilter) {
                HomeFilter.IN_PROGRESS -> {
                    if (inProgress.isEmpty()) {
                        item {
                            EmptyFilterHint("No hay videos ni pódcasts largos en curso. Empieza a reproducir y aquí aparecerán para reanudar.")
                        }
                    } else {
                        items(inProgress, key = { "prog_${it.id}" }) { item ->
                            val isCurrent = playbackState.currentTrack?.id == item.id
                            VisualMediaCard(
                                track = item,
                                isCurrent = isCurrent,
                                positionMs = if (isCurrent) playbackState.positionMs else item.lastPositionMs,
                                durationMs = if (isCurrent) playbackState.durationMs else item.durationMs,
                                onPlayVideo = { onPlayTrack(item, inProgress, false) },
                                onPlayAudioOnly = { onPlayTrack(item, inProgress, true) },
                                onToggleFavorite = { onToggleFavorite(item) },
                                onAddToQueue = { onAddToQueue(item) },
                                onAddToPlaylist = { onAddToPlaylist(item) },
                                onSetCategory = { cat -> onSetCategory(item, cat) },
                                onDelete = { onDeleteTrack(item) },
                                modifier = Modifier.padding(horizontal = 16.dp),
                                onChangeCover = { onChangeCover(item) }
                            )
                        }
                    }
                }

                HomeFilter.VIDEOS_PODCASTS -> {
                    if (videosAndPodcasts.isEmpty()) {
                        item {
                            EmptyFilterHint("Aún no hay videos ni pódcasts. Vincula tu carpeta de descargas o importa MP4/WEBM/MKV/MOV/OPUS.")
                        }
                    } else {
                        items(videosAndPodcasts, key = { "hvid_${it.id}" }) { item ->
                            val isCurrent = playbackState.currentTrack?.id == item.id
                            VisualMediaCard(
                                track = item,
                                isCurrent = isCurrent,
                                positionMs = if (isCurrent) playbackState.positionMs else item.lastPositionMs,
                                durationMs = if (isCurrent) playbackState.durationMs else item.durationMs,
                                onPlayVideo = { onPlayTrack(item, videosAndPodcasts, false) },
                                onPlayAudioOnly = { onPlayTrack(item, videosAndPodcasts, true) },
                                onToggleFavorite = { onToggleFavorite(item) },
                                onAddToQueue = { onAddToQueue(item) },
                                onAddToPlaylist = { onAddToPlaylist(item) },
                                onSetCategory = { cat -> onSetCategory(item, cat) },
                                onDelete = { onDeleteTrack(item) },
                                modifier = Modifier.padding(horizontal = 16.dp),
                                onChangeCover = { onChangeCover(item) }
                            )
                        }
                    }
                }

                HomeFilter.MUSIC -> {
                    if (musicTracks.isEmpty()) {
                        item {
                            EmptyFilterHint("No hay canciones en la sección de música. Importa MP3, M4A, FLAC, OGG, OPUS o WAV.")
                        }
                    } else {
                        item {
                            SectionHeader(
                                title = stringResource(R.string.home_music_section),
                                countLabel = "${musicTracks.size} pistas",
                                actionLabel = stringResource(R.string.home_play_all),
                                onAction = { onPlayTrack(musicTracks.first(), musicTracks, false) }
                            )
                        }
                        items(musicTracks, key = { "hmus_${it.id}" }) { track ->
                            CompactTrackRow(
                                track = track,
                                isCurrent = playbackState.currentTrack?.id == track.id,
                                isPlaying = playbackState.currentTrack?.id == track.id && playbackState.isPlaying,
                                onClick = { onPlayTrack(track, musicTracks, false) },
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

                HomeFilter.ALL -> {
                    if (inProgress.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = stringResource(R.string.home_continue_watching),
                                countLabel = "${inProgress.size}",
                                actionLabel = "Ver todo",
                                onAction = { onSelectHomeFilter(HomeFilter.IN_PROGRESS) }
                            )
                        }
                        item {
                            val topResume = inProgress.first()
                            val isCurrent = playbackState.currentTrack?.id == topResume.id
                            VisualMediaCard(
                                track = topResume,
                                isCurrent = isCurrent,
                                positionMs = if (isCurrent) playbackState.positionMs else topResume.lastPositionMs,
                                durationMs = if (isCurrent) playbackState.durationMs else topResume.durationMs,
                                onPlayVideo = { onPlayTrack(topResume, inProgress, false) },
                                onPlayAudioOnly = { onPlayTrack(topResume, inProgress, true) },
                                onToggleFavorite = { onToggleFavorite(topResume) },
                                onAddToQueue = { onAddToQueue(topResume) },
                                onAddToPlaylist = { onAddToPlaylist(topResume) },
                                onSetCategory = { cat -> onSetCategory(topResume, cat) },
                                onDelete = { onDeleteTrack(topResume) },
                                modifier = Modifier.padding(horizontal = 16.dp),
                                onChangeCover = { onChangeCover(topResume) }
                            )
                        }
                    }

                    if (videosAndPodcasts.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = stringResource(R.string.home_videos_section),
                                countLabel = "${videosAndPodcasts.size}",
                                actionLabel = "Ver todos",
                                onAction = { onSelectHomeFilter(HomeFilter.VIDEOS_PODCASTS) }
                            )
                        }
                        items(videosAndPodcasts.take(4), key = { "all_vid_${it.id}" }) { item ->
                            val isCurrent = playbackState.currentTrack?.id == item.id
                            VisualMediaCard(
                                track = item,
                                isCurrent = isCurrent,
                                positionMs = if (isCurrent) playbackState.positionMs else item.lastPositionMs,
                                durationMs = if (isCurrent) playbackState.durationMs else item.durationMs,
                                onPlayVideo = { onPlayTrack(item, uiState.allTracks, false) },
                                onPlayAudioOnly = { onPlayTrack(item, uiState.allTracks, true) },
                                onToggleFavorite = { onToggleFavorite(item) },
                                onAddToQueue = { onAddToQueue(item) },
                                onAddToPlaylist = { onAddToPlaylist(item) },
                                onSetCategory = { cat -> onSetCategory(item, cat) },
                                onDelete = { onDeleteTrack(item) },
                                modifier = Modifier.padding(horizontal = 16.dp),
                                onChangeCover = { onChangeCover(item) }
                            )
                        }
                    }

                    if (musicTracks.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = stringResource(R.string.home_music_section),
                                countLabel = "${musicTracks.size}",
                                actionLabel = stringResource(R.string.home_play_all),
                                onAction = { onPlayTrack(musicTracks.first(), musicTracks, false) }
                            )
                        }
                        items(musicTracks.take(10), key = { "all_mus_${it.id}" }) { track ->
                            CompactTrackRow(
                                track = track,
                                isCurrent = playbackState.currentTrack?.id == track.id,
                                isPlaying = playbackState.currentTrack?.id == track.id && playbackState.isPlaying,
                                onClick = { onPlayTrack(track, uiState.allTracks, false) },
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
}

@Composable
private fun SectionHeader(
    title: String,
    countLabel: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = CircleShape
            ) {
                Text(
                    text = countLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }
        TextButton(onClick = onAction) {
            Text(
                text = actionLabel,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun EmptyFilterHint(text: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = LocalLocalifyExtras.current.glassCardColor,
        border = BorderStroke(1.dp, LocalLocalifyExtras.current.glassBorderColor),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Composable
private fun QuickPillAction(
    icon: ImageVector,
    label: String,
    accent: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    val extras = LocalLocalifyExtras.current
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (accent) MaterialTheme.colorScheme.primary else extras.glassCardColor,
        border = if (accent) null else BorderStroke(1.dp, extras.glassBorderColor),
        modifier = Modifier
            .height(48.dp)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (accent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (accent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}
