package com.example.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.EqPreset
import com.example.data.FormatUtils
import com.example.data.LrcParser
import com.example.data.MediaItemEntity
import com.example.data.RepeatMode
import com.example.player.PlaybackState
import com.example.ui.components.CoverArtwork
import com.example.ui.components.LocalifyWallpaperBackdrop
import com.example.ui.theme.LocalLocalifyExtras
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.sin

private enum class PlayerToolSheet {
    NONE, QUEUE, EQ, SPEED, SLEEP
}

@kotlin.OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExpandedPlayerSheet(
    exoPlayer: ExoPlayer,
    playbackState: PlaybackState,
    isFullscreen: Boolean,
    onSetFullscreen: (Boolean) -> Unit,
    onCollapse: () -> Unit,
    onPlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: (MediaItemEntity) -> Unit,
    onToggleLoopCurrent: () -> Unit,
    onAddToPlaylist: (MediaItemEntity) -> Unit,
    onSetAudioOnly: (Boolean) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSetEqPreset: (EqPreset) -> Unit,
    onSetCrossfadeSeconds: (Int) -> Unit,
    onSetNormalizeVolume: (Boolean) -> Unit,
    onSetMixWithOtherApps: (Boolean) -> Unit,
    onSetSleepTimer: (Int) -> Unit,
    onSaveNotes: (Long, String) -> Unit,
    onImportLrcClick: () -> Unit,
    onRetryPlayback: () -> Unit,
    onPlayQueueItem: (MediaItemEntity) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onEditTrackCover: (MediaItemEntity) -> Unit = {}
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val track = playbackState.currentTrack ?: return
    val extras = LocalLocalifyExtras.current
    val canShowVideo = track.isVideo || playbackState.hasVideoStream

    // Keep orientation locked to landscape only during fullscreen video (guarded for foldables/tablets)
    DisposableEffect(isFullscreen, canShowVideo, playbackState.isVideoAudioOnly) {
        runCatching {
            if (isFullscreen && canShowVideo && !playbackState.isVideoAudioOnly) {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
        onDispose {
            runCatching {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    var seekFeedback by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(seekFeedback) {
        if (seekFeedback != null) {
            delay(650L)
            seekFeedback = null
        }
    }

    if (isFullscreen && canShowVideo && !playbackState.isVideoAudioOnly) {
        BackHandler { onSetFullscreen(false) }
        FullscreenVideoOverlay(
            exoPlayer = exoPlayer,
            track = track,
            playbackState = playbackState,
            seekFeedback = seekFeedback,
            onDoubleTapSeek = { deltaMs ->
                onSeekBy(deltaMs)
                seekFeedback = if (deltaMs < 0) "-10 s" else "+10 s"
            },
            onPlayPause = onPlayPause,
            onSeekTo = onSeekTo,
            onCycleSpeed = {
                val speeds = listOf(0.8f, 1.0f, 1.2f, 1.5f, 1.8f, 2.0f)
                val nextIdx = (speeds.indexOfFirst { abs(it - playbackState.speed) < 0.05f } + 1) % speeds.size
                onSetSpeed(speeds[nextIdx])
            },
            onSwitchAudioOnly = {
                onSetAudioOnly(true)
                onSetFullscreen(false)
            },
            onExitFullscreen = { onSetFullscreen(false) }
        )
        return
    }

    BackHandler { onCollapse() }

    var isSeeking by remember { mutableStateOf(false) }
    var seekFraction by remember { mutableFloatStateOf(0f) }
    var activeTool by remember { mutableStateOf(PlayerToolSheet.NONE) }
    var editingNotes by remember { mutableStateOf(false) }
    var notesDraft by remember(track.id) { mutableStateOf(track.notes) }
    var showSyncedLyrics by remember(track.id) { mutableStateOf(track.lrcContent.isNotBlank()) }
    val lrcLines = remember(track.lrcContent) { LrcParser.parse(track.lrcContent) }

    LaunchedEffect(track.lrcContent) {
        if (track.lrcContent.isNotBlank()) {
            showSyncedLyrics = true
        }
    }

    LaunchedEffect(track.notes) {
        if (!editingNotes) {
            notesDraft = track.notes
        }
    }

    val duration = playbackState.durationMs.coerceAtLeast(1L)
    val displayPos = if (isSeeking) {
        (seekFraction * duration).toLong()
    } else {
        playbackState.positionMs.coerceIn(0L, duration)
    }
    val sliderVal = if (isSeeking) {
        seekFraction
    } else {
        (displayPos.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("expanded_player_screen")
    ) {
        // BUGFIX #4: Always render a solid opaque resolved base layer + optional blurred wallpaper
        // behind the entire player so underlying screens never bleed through.
        LocalifyWallpaperBackdrop(
            modifier = Modifier.fillMaxSize(),
            forExpandedPlayer = true
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Compact Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onCollapse,
                    modifier = Modifier.testTag("player_collapse_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.player_collapse),
                        modifier = Modifier.size(30.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = when {
                            canShowVideo && track.isMusicCategory -> "VIDEO MUSICAL · ${track.extension.uppercase()}"
                            canShowVideo -> "VIDEO LOCAL · ${track.extension.uppercase()}"
                            else -> "AUDIO LOCAL · ${track.extension.uppercase()}"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                    Text(
                        text = track.folderName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = { onAddToPlaylist(track) },
                    modifier = Modifier.testTag("player_add_playlist_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.PlaylistAdd,
                        contentDescription = stringResource(R.string.cd_add_playlist)
                    )
                }
            }

            // Video / Solo Audio Mode Switcher (for all video-backed items including music videos)
            if (canShowVideo) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, extras.glassBorderColor)
                ) {
                    Row(modifier = Modifier.padding(3.dp)) {
                        ModeTogglePill(
                            label = stringResource(R.string.player_mode_video),
                            icon = Icons.Default.Videocam,
                            selected = !playbackState.isVideoAudioOnly,
                            onClick = { onSetAudioOnly(false) },
                            tag = "toggle_mode_video"
                        )
                        ModeTogglePill(
                            label = stringResource(R.string.player_mode_audio),
                            icon = Icons.Default.Headphones,
                            selected = playbackState.isVideoAudioOnly,
                            onClick = { onSetAudioOnly(true) },
                            tag = "toggle_mode_audio"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Central Hybrid Stage: Video with double-tap seek OR Cover + lightweight visualizer
            if (canShowVideo && !playbackState.isVideoAudioOnly) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.Black,
                    border = BorderStroke(1.dp, extras.glassBorderColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 10f)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onDoubleTap = { offset ->
                                        val isLeft = offset.x < size.width / 2f
                                        val delta = if (isLeft) -10_000L else 10_000L
                                        onSeekBy(delta)
                                        seekFeedback = if (isLeft) "-10 s" else "+10 s"
                                    }
                                )
                            }
                    ) {
                        VideoPlayerSurface(
                            exoPlayer = exoPlayer,
                            modifier = Modifier.fillMaxSize()
                        )

                        SeekFeedbackBadge(
                            label = seekFeedback,
                            modifier = Modifier.align(Alignment.Center)
                        )

                        Surface(
                            onClick = { onSetFullscreen(true) },
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.62f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                                .testTag("player_fullscreen_button")
                        ) {
                            Box(
                                modifier = Modifier.size(48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Fullscreen,
                                    contentDescription = stringResource(R.string.player_fullscreen),
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.player_double_tap_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.72f)
                        .aspectRatio(1f)
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = { offset ->
                                    val isLeft = offset.x < size.width / 2f
                                    val delta = if (isLeft) -10_000L else 10_000L
                                    onSeekBy(delta)
                                    seekFeedback = if (isLeft) "-10 s" else "+10 s"
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    CoverArtwork(
                        track = track,
                        modifier = Modifier.fillMaxSize(),
                        shape = RoundedCornerShape(22.dp),
                        maxSizePx = 480
                    )

                    SeekFeedbackBadge(
                        label = seekFeedback,
                        modifier = Modifier.align(Alignment.Center)
                    )

                    // Low-power minimalist visualizer overlay when playing
                    MinimalAudioVisualizer(
                        isPlaying = playbackState.isPlaying,
                        primaryColor = MaterialTheme.colorScheme.primary,
                        secondaryColor = extras.secondaryAccent,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 14.dp)
                            .width(96.dp)
                            .height(24.dp)
                    )

                    if (canShowVideo && playbackState.isVideoAudioOnly) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.72f),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, extras.glassBorderColor),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.Headphones,
                                    contentDescription = null,
                                    tint = extras.secondaryAccent,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = stringResource(R.string.player_audio_only_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Quick custom cover / frame extraction trigger
                    Surface(
                        onClick = { onEditTrackCover(track) },
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.56f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .testTag("player_edit_cover_button")
                    ) {
                        Box(
                            modifier = Modifier.size(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Image,
                                contentDescription = "Cambiar portada",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            if (playbackState.isRecovering) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = extras.glassGlowColor,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Reconectando desde el último segundo…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (playbackState.errorMessage != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = playbackState.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onRetryPlayback,
                            modifier = Modifier.testTag("player_retry_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reintentar")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Track Info + Loop Current ("Bucle hasta cambiar") + Favorite
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${track.artist} · ${track.album}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onToggleLoopCurrent,
                    modifier = Modifier.testTag("player_loop_current_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Loop,
                        contentDescription = "Repetir hasta cambiar de canción",
                        tint = if (playbackState.loopCurrentUntilChange) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(26.dp)
                    )
                }
                IconButton(
                    onClick = { onToggleFavorite(track) },
                    modifier = Modifier.testTag("player_favorite_button")
                ) {
                    Icon(
                        imageVector = if (track.isFavorite) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = stringResource(R.string.cd_favorite_toggle),
                        tint = if (track.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            if (playbackState.loopCurrentUntilChange) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = CircleShape,
                    color = extras.glassGlowColor,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .align(Alignment.Start)
                        .testTag("player_loop_active_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            Icons.Default.Loop,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Repitiendo hasta cambiar de canción · cola intacta",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Progress Slider
            Slider(
                value = sliderVal,
                onValueChange = {
                    isSeeking = true
                    seekFraction = it
                },
                onValueChangeFinished = {
                    val target = (seekFraction * duration).toLong()
                    isSeeking = false
                    onSeekTo(target)
                },
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("player_seek_slider")
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = FormatUtils.formatDuration(displayPos),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = FormatUtils.formatDuration(playbackState.durationMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Main Transport Row with -10s / +10s built in for mobile ergonomics
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onPrevious,
                    modifier = Modifier.testTag("player_prev_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = stringResource(R.string.previous),
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(32.dp)
                    )
                }

                IconButton(
                    onClick = {
                        onSeekBy(-10_000L)
                        seekFeedback = "-10 s"
                    },
                    modifier = Modifier.testTag("player_replay10_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Replay10,
                        contentDescription = "-10 segundos",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Surface(
                    onClick = onPlayPause,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(64.dp)
                        .testTag("player_play_pause_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (playbackState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = stringResource(if (playbackState.isPlaying) R.string.pause else R.string.play),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }

                IconButton(
                    onClick = {
                        onSeekBy(10_000L)
                        seekFeedback = "+10 s"
                    },
                    modifier = Modifier.testTag("player_forward10_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Forward10,
                        contentDescription = "+10 segundos",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(28.dp)
                    )
                }

                IconButton(
                    onClick = onNext,
                    modifier = Modifier.testTag("player_next_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = stringResource(R.string.next),
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            // Secondary Shuffle & Repeat row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleShuffle,
                    modifier = Modifier.testTag("player_shuffle_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Shuffle,
                        contentDescription = stringResource(R.string.shuffle),
                        tint = if (playbackState.shuffleEnabled) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                if (canShowVideo && !playbackState.isVideoAudioOnly) {
                    TextButton(onClick = { onSetFullscreen(true) }) {
                        Icon(Icons.Default.Fullscreen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.player_fullscreen))
                    }
                }
                IconButton(
                    onClick = onCycleRepeat,
                    modifier = Modifier.testTag("player_repeat_button")
                ) {
                    Icon(
                        imageVector = if (playbackState.repeatMode == RepeatMode.ONE) Icons.Default.RepeatOne
                        else Icons.Default.Repeat,
                        contentDescription = stringResource(R.string.repeat),
                        tint = if (playbackState.repeatMode != RepeatMode.OFF) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Utility Toolbar: Speed / Sleep / EQ / Queue
            Surface(
                shape = RoundedCornerShape(extras.cardCornerDp),
                color = extras.glassCardColor,
                border = BorderStroke(1.dp, extras.glassBorderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    PlayerToolButton(
                        icon = Icons.Default.Speed,
                        label = FormatUtils.formatSpeed(playbackState.speed),
                        active = playbackState.speed != 1.0f,
                        onClick = { activeTool = PlayerToolSheet.SPEED },
                        tag = "player_speed_tool"
                    )
                    PlayerToolButton(
                        icon = Icons.Default.Timer,
                        label = if (playbackState.sleepTimerRemainingSec > 0) {
                            "${(playbackState.sleepTimerRemainingSec + 59) / 60}m"
                        } else "Timer",
                        active = playbackState.sleepTimerRemainingSec > 0,
                        onClick = { activeTool = PlayerToolSheet.SLEEP },
                        tag = "player_sleep_tool"
                    )
                    PlayerToolButton(
                        icon = Icons.Default.Equalizer,
                        label = playbackState.eqPreset.label,
                        active = playbackState.eqPreset != EqPreset.FLAT,
                        onClick = { activeTool = PlayerToolSheet.EQ },
                        tag = "player_eq_tool"
                    )
                    PlayerToolButton(
                        icon = Icons.AutoMirrored.Filled.QueueMusic,
                        label = "Cola (${playbackState.queue.size})",
                        active = false,
                        onClick = { activeTool = PlayerToolSheet.QUEUE },
                        tag = "player_queue_tool"
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Local Synchronized Lyrics (.lrc) / Notes Card
            Surface(
                shape = RoundedCornerShape(extras.cardCornerDp),
                color = extras.glassCardColor,
                border = BorderStroke(1.dp, extras.glassBorderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("player_notes_card")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = showSyncedLyrics,
                            onClick = {
                                showSyncedLyrics = true
                                editingNotes = false
                            },
                            leadingIcon = {
                                Icon(Icons.Default.Lyrics, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Letra .lrc", maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("player_tab_lrc")
                        )
                        FilterChip(
                            selected = !showSyncedLyrics,
                            onClick = { showSyncedLyrics = false },
                            leadingIcon = {
                                Icon(Icons.Default.Notes, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Notas", maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("player_tab_notes")
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        if (showSyncedLyrics) {
                            TextButton(
                                onClick = onImportLrcClick,
                                modifier = Modifier.testTag("player_import_lrc_button")
                            ) {
                                Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(".lrc", color = MaterialTheme.colorScheme.primary)
                            }
                        } else {
                            TextButton(
                                onClick = {
                                    if (editingNotes) {
                                        onSaveNotes(track.id, notesDraft)
                                        editingNotes = false
                                    } else {
                                        editingNotes = true
                                    }
                                },
                                modifier = Modifier.testTag("player_edit_save_notes_button")
                            ) {
                                Text(
                                    text = if (editingNotes) stringResource(R.string.save) else "Editar",
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    if (showSyncedLyrics) {
                        if (lrcLines.isEmpty()) {
                            Text(
                                text = "Sin letra sincronizada. Si hay un archivo .lrc con el mismo nombre en tu carpeta se carga solo, o toca «.lrc» para importarlo.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            val activeIdx = remember(lrcLines, displayPos) {
                                LrcParser.activeLineIndex(lrcLines, displayPos)
                            }
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                lrcLines.forEachIndexed { idx, line ->
                                    val isActive = idx == activeIdx
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                if (isActive) extras.glassGlowColor else Color.Transparent
                                            )
                                            .clickable { onSeekTo(line.timeMs) }
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = FormatUtils.formatDuration(line.timeMs),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isActive) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                            modifier = Modifier.width(40.dp)
                                        )
                                        Text(
                                            text = line.text,
                                            style = if (isActive) MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                                            else MaterialTheme.typography.bodySmall,
                                            color = if (isActive) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        if (editingNotes) {
                            OutlinedTextField(
                                value = notesDraft,
                                onValueChange = { notesDraft = it },
                                placeholder = { Text(stringResource(R.string.player_notes_hint)) },
                                minLines = 3,
                                maxLines = 8,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = extras.glassBorderColor
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("player_notes_input")
                            )
                        } else {
                            Text(
                                text = track.notes.ifBlank { stringResource(R.string.player_notes_hint) },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (track.notes.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    // Tool Bottom Sheets
    if (activeTool != PlayerToolSheet.NONE) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activeTool = PlayerToolSheet.NONE },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            when (activeTool) {
                PlayerToolSheet.SPEED -> {
                    val speeds = listOf(0.8f, 1.0f, 1.2f, 1.5f, 1.8f, 2.0f)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                    ) {
                        Text(stringResource(R.string.player_speed), style = MaterialTheme.typography.titleLarge)
                        Spacer(modifier = Modifier.height(12.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            speeds.forEach { sp ->
                                val selected = abs(playbackState.speed - sp) < 0.05f
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        onSetSpeed(sp)
                                        activeTool = PlayerToolSheet.NONE
                                    },
                                    label = { Text(FormatUtils.formatSpeed(sp)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                    }
                }

                PlayerToolSheet.SLEEP -> {
                    val options = listOf(0, 10, 15, 30, 45, 60)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                    ) {
                        Text(stringResource(R.string.player_sleep_timer), style = MaterialTheme.typography.titleLarge)
                        if (playbackState.sleepTimerRemainingSec > 0) {
                            val m = playbackState.sleepTimerRemainingSec / 60
                            val s = playbackState.sleepTimerRemainingSec % 60
                            Text(
                                text = stringResource(R.string.player_sleep_active, "%d:%02d".format(m, s)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            options.forEach { min ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        onSetSleepTimer(min)
                                        activeTool = PlayerToolSheet.NONE
                                    },
                                    label = {
                                        Text(
                                            if (min == 0) stringResource(R.string.player_sleep_off)
                                            else stringResource(R.string.player_sleep_minutes, min)
                                        )
                                    }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                    }
                }

                PlayerToolSheet.EQ -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                    ) {
                        Text("Audio Pro y Ecualizador", style = MaterialTheme.typography.titleLarge)
                        Spacer(modifier = Modifier.height(12.dp))
                        EqVisualizerBars(
                            offsets = playbackState.eqPreset.bandOffsetsMb,
                            barColor = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(76.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EqPreset.entries.forEach { preset ->
                                val selected = playbackState.eqPreset == preset
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSetEqPreset(preset) },
                                    label = { Text(preset.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                )
                            }
                        }
                        if (!playbackState.eqHardwareAvailable) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.player_eq_unavailable),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(color = extras.glassBorderColor.copy(alpha = 0.45f))
                        Spacer(modifier = Modifier.height(12.dp))

                        // Volume Normalization toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Normalizar volumen",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (playbackState.normalizerAvailable) {
                                        "Iguala el nivel suave de pistas bajas (+3.2 dB)"
                                    } else {
                                        "No disponible en este dispositivo"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = playbackState.normalizeVolume,
                                onCheckedChange = onSetNormalizeVolume,
                                enabled = playbackState.normalizerAvailable,
                                modifier = Modifier.testTag("eq_normalize_switch")
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Keep playing with games / other apps (ignore Android Audio Focus loss)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Mezclar con juegos y apps",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "No se silencia ni pausa con Roblox u otros audios hasta que pauses",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = playbackState.mixWithOtherApps,
                                onCheckedChange = onSetMixWithOtherApps,
                                modifier = Modifier.testTag("eq_mix_audio_switch")
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Configurable Crossfade (0–10 s)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Crossfade entre pistas",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (playbackState.crossfadeSeconds == 0) "Apagado"
                                else "${playbackState.crossfadeSeconds} s",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = playbackState.crossfadeSeconds.toFloat(),
                            onValueChange = { onSetCrossfadeSeconds(it.toInt().coerceIn(0, 10)) },
                            valueRange = 0f..10f,
                            steps = 9,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("eq_crossfade_slider")
                        )

                        Spacer(modifier = Modifier.height(18.dp))
                    }
                }

                PlayerToolSheet.QUEUE -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "${stringResource(R.string.player_queue)} (${playbackState.queue.size})",
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        if (playbackState.queue.isEmpty()) {
                            Text(
                                text = stringResource(R.string.player_queue_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(320.dp),
                                contentPadding = PaddingValues(bottom = 16.dp)
                            ) {
                                itemsIndexed(
                                    items = playbackState.queue,
                                    key = { idx, item -> "q_${idx}_${item.id}" }
                                ) { idx, item ->
                                    val isCurrent = idx == playbackState.queueIndex
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (isCurrent) extras.glassGlowColor else Color.Transparent)
                                            .clickable { onPlayQueueItem(item) }
                                            .padding(horizontal = 6.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CoverArtwork(
                                            track = item,
                                            modifier = Modifier.size(40.dp),
                                            shape = RoundedCornerShape(6.dp),
                                            maxSizePx = 128
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = if (isCurrent) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${if (item.isVideo) "VIDEO" else "AUDIO"} · ${item.artist}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(
                                            onClick = { onMoveQueueItem(idx, idx - 1) },
                                            enabled = idx > 0
                                        ) {
                                            Icon(Icons.Default.ArrowUpward, contentDescription = stringResource(R.string.cd_move_up), modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = { onMoveQueueItem(idx, idx + 1) },
                                            enabled = idx < playbackState.queue.lastIndex
                                        ) {
                                            Icon(Icons.Default.ArrowDownward, contentDescription = stringResource(R.string.cd_move_down), modifier = Modifier.size(18.dp))
                                        }
                                        if (!isCurrent) {
                                            IconButton(onClick = { onRemoveQueueItem(idx) }) {
                                                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.cd_remove_from_queue), modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                PlayerToolSheet.NONE -> Unit
            }
        }
    }
}

@Composable
private fun FullscreenVideoOverlay(
    exoPlayer: ExoPlayer,
    track: MediaItemEntity,
    playbackState: PlaybackState,
    seekFeedback: String?,
    onDoubleTapSeek: (Long) -> Unit,
    onPlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onCycleSpeed: () -> Unit,
    onSwitchAudioOnly: () -> Unit,
    onExitFullscreen: () -> Unit
) {
    var controlsVisible by remember { mutableStateOf(true) }
    val duration = playbackState.durationMs.coerceAtLeast(1L)
    val sliderVal = (playbackState.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { controlsVisible = !controlsVisible },
                    onDoubleTap = { offset ->
                        val isLeft = offset.x < size.width / 2f
                        onDoubleTapSeek(if (isLeft) -10_000L else 10_000L)
                    }
                )
            }
            .testTag("fullscreen_video_container")
    ) {
        VideoPlayerSurface(
            exoPlayer = exoPlayer,
            modifier = Modifier.fillMaxSize()
        )

        SeekFeedbackBadge(
            label = seekFeedback,
            modifier = Modifier.align(Alignment.Center)
        )

        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.42f))
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                // Top bar
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onExitFullscreen) {
                        Icon(
                            Icons.Default.FullscreenExit,
                            contentDescription = stringResource(R.string.player_exit_fullscreen),
                            tint = Color.White
                        )
                    }
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onCycleSpeed) {
                        Text(FormatUtils.formatSpeed(playbackState.speed), color = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = onSwitchAudioOnly) {
                        Icon(
                            Icons.Default.Headphones,
                            contentDescription = stringResource(R.string.player_mode_audio),
                            tint = Color.White
                        )
                    }
                }

                // Center Play/Pause + ±10s
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onDoubleTapSeek(-10_000L) }) {
                        Icon(Icons.Default.Replay10, contentDescription = "-10s", tint = Color.White, modifier = Modifier.size(34.dp))
                    }
                    Surface(
                        onClick = onPlayPause,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                if (playbackState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = stringResource(if (playbackState.isPlaying) R.string.pause else R.string.play),
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }
                    IconButton(onClick = { onDoubleTapSeek(10_000L) }) {
                        Icon(Icons.Default.Forward10, contentDescription = "+10s", tint = Color.White, modifier = Modifier.size(34.dp))
                    }
                }

                // Bottom seek bar
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                ) {
                    Slider(
                        value = sliderVal,
                        onValueChange = { onSeekTo((it * duration).toLong()) },
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = Color.White.copy(alpha = 0.28f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(FormatUtils.formatDuration(playbackState.positionMs), color = Color.White, style = MaterialTheme.typography.labelSmall)
                        Text(FormatUtils.formatDuration(playbackState.durationMs), color = Color.White, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun SeekFeedbackBadge(
    label: String?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = label != null,
        enter = fadeIn(tween(120)),
        exit = fadeOut(tween(240)),
        modifier = modifier
    ) {
        Surface(
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.75f))
        ) {
            Text(
                text = label.orEmpty(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}

/**
 * Low-power minimalist 7-bar neon visualizer. Animates only while audio is actively playing.
 */
@Composable
private fun MinimalAudioVisualizer(
    isPlaying: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier
) {
    val phase = if (isPlaying) {
        val infiniteTransition = rememberInfiniteTransition(label = "eqPulse")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 6.283185f,
            animationSpec = infiniteRepeatable(
                animation = tween(1800, easing = LinearEasing),
                repeatMode = AnimRepeatMode.Restart
            ),
            label = "eqPhase"
        ).value
    } else {
        0f
    }

    Canvas(modifier = modifier) {
        val bars = 7
        val slotW = size.width / bars
        val barW = (slotW * 0.48f).coerceAtLeast(6f)
        for (i in 0 until bars) {
            val norm = if (isPlaying) {
                (0.28f + 0.68f * abs(sin(phase + i * 0.72f))).coerceIn(0.2f, 1f)
            } else {
                0.22f + (i % 2) * 0.10f
            }
            val barH = size.height * norm
            val left = i * slotW + (slotW - barW) / 2f
            drawRoundRect(
                color = if (i % 2 == 0) primaryColor else secondaryColor,
                topLeft = Offset(left, size.height - barH),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(6f, 6f)
            )
        }
    }
}

@Composable
private fun ModeTogglePill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        modifier = Modifier
            .height(48.dp)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PlayerToolButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    val tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1
        )
    }
}

@Composable
private fun EqVisualizerBars(
    offsets: List<Short>,
    barColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val count = offsets.size.coerceAtLeast(1)
        val slotWidth = size.width / count
        val barWidth = (slotWidth * 0.42f).coerceAtLeast(12f)
        offsets.forEachIndexed { idx, mb ->
            val norm = ((mb.toFloat() + 500f) / 1000f).coerceIn(0.15f, 1f)
            val left = idx * slotWidth + (slotWidth - barWidth) / 2f
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(left, 0f),
                size = Size(barWidth, size.height),
                cornerRadius = CornerRadius(12f, 12f)
            )
            val barH = size.height * norm
            drawRoundRect(
                color = barColor,
                topLeft = Offset(left, size.height - barH),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(12f, 12f)
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoPlayerSurface(
    exoPlayer: ExoPlayer,
    modifier: Modifier = Modifier
) {
    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                keepScreenOn = true
                runCatching { player = exoPlayer }
            }
        },
        update = { view ->
            view.keepScreenOn = true
            if (view.player !== exoPlayer) {
                runCatching { view.player = exoPlayer }
            }
        },
        onRelease = { view ->
            view.keepScreenOn = false
            runCatching { view.player = null }
        },
        modifier = modifier
    )
}
