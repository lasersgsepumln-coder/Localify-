package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.outlined.Podcasts
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MediaCategory
import com.example.data.MediaItemEntity
import com.example.player.PlaybackState
import com.example.ui.LocalifyUiState
import com.example.ui.components.VisualMediaCard

@Composable
fun PodcastsVideoScreen(
    uiState: LocalifyUiState,
    playbackState: PlaybackState,
    bottomPadding: PaddingValues,
    onImportFolder: () -> Unit,
    onPlayWithMode: (MediaItemEntity, List<MediaItemEntity>, Boolean) -> Unit,
    onToggleFavorite: (MediaItemEntity) -> Unit,
    onAddToQueue: (MediaItemEntity) -> Unit,
    onAddToPlaylist: (MediaItemEntity) -> Unit,
    onSetCategory: (MediaItemEntity, MediaCategory) -> Unit,
    onDeleteTrack: (MediaItemEntity) -> Unit,
    modifier: Modifier = Modifier,
    onChangeCover: (MediaItemEntity) -> Unit = {}
) {
    val items = uiState.videosAndPodcasts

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
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Text(
                    text = stringResource(R.string.podcasts_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${uiState.videoOnlyTracks.size} videos · ${uiState.podcastOnlyTracks.size} pódcasts (clasificación inteligente)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (items.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp, vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Podcasts,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.podcasts_empty_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.podcasts_empty_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Button(
                        onClick = onImportFolder,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("podcasts_import_button")
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.import_folder))
                    }
                }
            }
        } else {
            items(items, key = { "pod_${it.id}" }) { item ->
                val isCurrent = playbackState.currentTrack?.id == item.id
                VisualMediaCard(
                    track = item,
                    isCurrent = isCurrent,
                    positionMs = if (isCurrent) playbackState.positionMs else item.lastPositionMs,
                    durationMs = if (isCurrent) playbackState.durationMs else item.durationMs,
                    onPlayVideo = { onPlayWithMode(item, items, false) },
                    onPlayAudioOnly = { onPlayWithMode(item, items, true) },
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
}
