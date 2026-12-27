package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Podcasts
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.FormatUtils
import com.example.data.MediaCategory
import com.example.data.MediaItemEntity
import com.example.data.PlaylistModel
import com.example.player.PlaybackState
import com.example.ui.MainTab
import com.example.ui.theme.AccentTheme
import com.example.ui.theme.LocalLocalifyExtras
import java.io.File

/**
 * Resolved opaque backdrop for both the main scaffold and ExpandedPlayerSheet.
 * Always draws an opaque `extras.baseColor` floor first so underlying screens
 * can never bleed through (fixes the transparent player bug).
 */
@Composable
fun LocalifyWallpaperBackdrop(
    modifier: Modifier = Modifier,
    forExpandedPlayer: Boolean = false
) {
    val extras = LocalLocalifyExtras.current
    val context = LocalContext.current
    val profile = extras.themeProfile
    val wallpaperFile = remember(profile.wallpaperPath) {
        profile.wallpaperPath?.let { File(it) }?.takeIf { it.exists() }
    }
    val effectiveBlur = if (wallpaperFile != null) {
        when {
            forExpandedPlayer && extras.isGlassMode -> profile.wallpaperBlurDp.coerceAtLeast(10f)
            forExpandedPlayer -> profile.wallpaperBlurDp
            else -> (profile.wallpaperBlurDp * 0.45f)
        }
    } else 0f

    val scrimAlpha = if (wallpaperFile != null) {
        val baseScrim = profile.wallpaperScrimAlpha.coerceIn(0.15f, 0.92f)
        if (forExpandedPlayer) baseScrim.coerceAtLeast(0.55f) else baseScrim
    } else 1f

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(extras.baseColor)
    ) {
        if (wallpaperFile != null) {
            val imageModifier = if (effectiveBlur > 0.5f && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                Modifier
                    .fillMaxSize()
                    .blur(effectiveBlur.dp)
            } else {
                Modifier.fillMaxSize()
            }
            AsyncImage(
                model = remember(wallpaperFile.absolutePath) {
                    ImageRequest.Builder(context)
                        .data(wallpaperFile)
                        .size(1280)
                        .crossfade(false)
                        .allowHardware(false)
                        .build()
                },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = imageModifier
            )
            // Protective tint scrim using the user's resolved base color (replaces default black)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(extras.baseColor.copy(alpha = scrimAlpha))
            )
        }

        // Subtle themed vertical glow matching active Mod (Neón / Noche / Material You / Glass)
        val topGlowAlpha = when {
            forExpandedPlayer && extras.isGlassMode -> 0.45f
            forExpandedPlayer -> 0.38f
            wallpaperFile != null -> 0.22f
            else -> 0.42f
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            extras.glassGlowColor.copy(alpha = topGlowAlpha),
                            extras.secondaryGlowColor.copy(alpha = topGlowAlpha * 0.35f),
                            Color.Transparent
                        ),
                        endY = if (forExpandedPlayer) 1100f else 720f
                    )
                )
        )
    }
}

@Composable
fun PlaylistArtwork(
    playlist: PlaylistModel,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(10.dp),
    maxSizePx: Int = 320
) {
    val context = LocalContext.current
    val extras = LocalLocalifyExtras.current
    val customFile = remember(playlist.entity.coverPath) {
        playlist.entity.coverPath?.let { File(it) }?.takeIf { it.exists() }
    }

    if (customFile != null) {
        Box(
            modifier = modifier
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            AsyncImage(
                model = remember(customFile.absolutePath, maxSizePx) {
                    ImageRequest.Builder(context)
                        .data(customFile)
                        .size(maxSizePx)
                        .crossfade(false)
                        .allowHardware(false)
                        .build()
                },
                contentDescription = playlist.entity.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    } else if (playlist.tracks.isNotEmpty()) {
        CoverArtwork(
            track = playlist.tracks.first(),
            modifier = modifier,
            shape = shape,
            maxSizePx = maxSizePx
        )
    } else {
        Box(
            modifier = modifier
                .clip(shape)
                .background(extras.glassGlowColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (playlist.isDynamic) Icons.Default.AutoAwesome else Icons.AutoMirrored.Filled.QueueMusic,
                contentDescription = null,
                tint = if (playlist.isDynamic) extras.secondaryAccent else MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
fun CoverArtwork(
    track: MediaItemEntity?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(10.dp),
    maxSizePx: Int = 320
) {
    val context = LocalContext.current
    val fallbackRes = if (track?.isVideoCategory == true || track?.isPodcastCategory == true) {
        R.drawable.img_default_podcast_cover_1798085061953
    } else {
        R.drawable.img_default_music_cover_1798085062028
    }
    val coverFile = remember(track?.coverPath) {
        track?.coverPath?.let { File(it) }?.takeIf { it.exists() }
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center
    ) {
        if (coverFile != null) {
            val request = remember(coverFile.absolutePath, maxSizePx) {
                ImageRequest.Builder(context)
                    .data(coverFile)
                    .size(maxSizePx)
                    .crossfade(false)
                    .allowHardware(false)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = stringResource(R.string.cd_cover_art, track?.title ?: ""),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                error = painterResource(fallbackRes),
                placeholder = painterResource(fallbackRes)
            )
        } else {
            Image(
                painter = painterResource(fallbackRes),
                contentDescription = stringResource(R.string.cd_cover_art, track?.title ?: "Localify"),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun AccentThemeChip(
    accentTheme: AccentTheme,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalLocalifyExtras.current
    Surface(
        onClick = onToggle,
        shape = CircleShape,
        color = extras.glassGlowColor,
        border = BorderStroke(1.dp, extras.glassBorderColor),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag("theme_toggle_chip")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
            Icon(
                imageVector = Icons.Default.Palette,
                contentDescription = stringResource(R.string.cd_theme_toggle),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = extras.themeProfile.uiMod.label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
fun VisualMediaCard(
    track: MediaItemEntity,
    isCurrent: Boolean,
    positionMs: Long,
    durationMs: Long,
    onPlayVideo: () -> Unit,
    onPlayAudioOnly: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onSetCategory: (MediaCategory) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onChangeCover: (() -> Unit)? = null
) {
    val extras = LocalLocalifyExtras.current
    var menuExpanded by remember { mutableStateOf(false) }
    val effDuration = durationMs.coerceAtLeast(track.durationMs)
    val progress = if (effDuration > 0L && positionMs > 1500L) {
        (positionMs.toFloat() / effDuration.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val typeBadge = track.category.label.uppercase()
    val badgeColor = when (track.category) {
        MediaCategory.VIDEO -> MaterialTheme.colorScheme.primary
        MediaCategory.PODCAST -> extras.secondaryAccent
        MediaCategory.MUSIC -> Color.White
    }

    Surface(
        shape = RoundedCornerShape(extras.cardCornerDp),
        color = extras.glassCardColor,
        border = BorderStroke(
            width = 1.dp,
            color = if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
            else extras.glassBorderColor
        ),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onPlayVideo)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
            ) {
                CoverArtwork(
                    track = track,
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(topStart = extras.cardCornerDp, topEnd = extras.cardCornerDp),
                    maxSizePx = 480
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.25f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.72f)
                                )
                            )
                        )
                )

                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.68f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.65f))
                    ) {
                        Text(
                            text = "$typeBadge · ${track.extension.uppercase()}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            maxLines = 1
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            imageVector = if (track.isFavorite) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = stringResource(R.string.cd_favorite_toggle),
                            tint = if (track.isFavorite) MaterialTheme.colorScheme.primary else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = stringResource(R.string.cd_more_options),
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        TrackOverflowMenu(
                            expanded = menuExpanded,
                            currentCategory = track.category,
                            onDismiss = { menuExpanded = false },
                            onAddToQueue = onAddToQueue,
                            onAddToPlaylist = onAddToPlaylist,
                            onChangeCover = onChangeCover,
                            onSetCategory = onSetCategory,
                            onRemove = onDelete,
                            removeLabel = null
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (positionMs > 1500L) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.podcasts_resume_at, FormatUtils.formatDuration(positionMs)),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                maxLines = 1
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    Surface(
                        color = Color.Black.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = FormatUtils.formatDuration(effDuration),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            maxLines = 1
                        )
                    }
                }

                if (progress > 0f) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(3.5.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = Color.White.copy(alpha = 0.25f)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.5.sp),
                        color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${track.artist} · ${track.folderName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                if (track.isVideo) {
                    Surface(
                        onClick = onPlayAudioOnly,
                        shape = CircleShape,
                        color = extras.secondaryGlowColor,
                        border = BorderStroke(1.dp, extras.secondaryAccent.copy(alpha = 0.4f)),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Box(
                            modifier = Modifier.size(38.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Headphones,
                                contentDescription = stringResource(R.string.player_mode_audio),
                                tint = extras.secondaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Surface(
                    onClick = onPlayVideo,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Box(
                        modifier = Modifier.size(38.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (track.isVideo) Icons.Default.Videocam else Icons.Default.PlayArrow,
                            contentDescription = stringResource(R.string.play),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CompactTrackRow(
    track: MediaItemEntity,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onSetCategory: (MediaCategory) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    removeLabel: String? = null,
    onChangeCover: (() -> Unit)? = null
) {
    val extras = LocalLocalifyExtras.current
    var menuExpanded by remember { mutableStateOf(false) }
    val titleColor by animateColorAsState(
        targetValue = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        label = "trackTitleColor"
    )
    val badgeColor = when (track.category) {
        MediaCategory.VIDEO -> MaterialTheme.colorScheme.primary
        MediaCategory.PODCAST -> extras.secondaryAccent
        MediaCategory.MUSIC -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val progress = if (
        track.shouldResumeProgress &&
        track.durationMs > 0L &&
        track.lastPositionMs > 1500L &&
        track.lastPositionMs < track.durationMs - 2000L
    ) {
        (track.lastPositionMs.toFloat() / track.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (isCurrent) extras.glassGlowColor.copy(alpha = 0.45f)
                else Color.Transparent
            )
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(contentAlignment = Alignment.Center) {
                CoverArtwork(
                    track = track,
                    modifier = Modifier.size(50.dp),
                    shape = RoundedCornerShape(9.dp),
                    maxSizePx = 192
                )
                if (isCurrent && isPlaying) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(Color.Black.copy(alpha = 0.48f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    val badge = when {
                        track.isDemo -> "DEMO"
                        track.category == MediaCategory.VIDEO -> "VIDEO"
                        track.category == MediaCategory.PODCAST -> "POD"
                        track.isVideo -> "MV"
                        else -> track.extension.uppercase()
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (track.isVideo) {
                                Icon(
                                    imageVector = Icons.Default.Videocam,
                                    contentDescription = "Tiene video",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(10.dp)
                                )
                            }
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (track.isVideo) MaterialTheme.colorScheme.primary else badgeColor,
                                maxLines = 1
                            )
                        }
                    }
                    Text(
                        text = "${track.artist} · ${FormatUtils.formatDuration(track.durationMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.testTag("track_fav_${track.id}")
            ) {
                Icon(
                    imageVector = if (track.isFavorite) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = stringResource(R.string.cd_favorite_toggle),
                    tint = if (track.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("track_more_${track.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.cd_more_options),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                TrackOverflowMenu(
                    expanded = menuExpanded,
                    currentCategory = track.category,
                    onDismiss = { menuExpanded = false },
                    onAddToQueue = onAddToQueue,
                    onAddToPlaylist = onAddToPlaylist,
                    onChangeCover = onChangeCover,
                    onSetCategory = onSetCategory,
                    onRemove = onRemove,
                    removeLabel = removeLabel
                )
            }
        }
        if (progress > 0f) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .padding(horizontal = 12.dp)
                    .clip(CircleShape),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
            )
        }
    }
}

@Composable
private fun TrackOverflowMenu(
    expanded: Boolean,
    currentCategory: MediaCategory,
    onDismiss: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onChangeCover: (() -> Unit)?,
    onSetCategory: (MediaCategory) -> Unit,
    onRemove: () -> Unit,
    removeLabel: String?
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        DropdownMenuItem(
            text = { Text("Agregar a cola") },
            leadingIcon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null) },
            onClick = {
                onDismiss()
                onAddToQueue()
            }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.library_add_to_playlist)) },
            leadingIcon = { Icon(Icons.Outlined.PlaylistAdd, contentDescription = null) },
            onClick = {
                onDismiss()
                onAddToPlaylist()
            }
        )
        if (onChangeCover != null) {
            DropdownMenuItem(
                text = { Text("Cambiar portada") },
                leadingIcon = { Icon(Icons.Outlined.Image, contentDescription = null) },
                onClick = {
                    onDismiss()
                    onChangeCover()
                }
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        // Bug 2 fix: Manual persistent reclassification
        DropdownMenuItem(
            text = { Text("Mover a Música") },
            leadingIcon = {
                Icon(
                    if (currentCategory == MediaCategory.MUSIC) Icons.Default.Check else Icons.Outlined.MusicNote,
                    contentDescription = null,
                    tint = if (currentCategory == MediaCategory.MUSIC) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
            },
            onClick = {
                onDismiss()
                onSetCategory(MediaCategory.MUSIC)
            }
        )
        DropdownMenuItem(
            text = { Text("Mover a Video") },
            leadingIcon = {
                Icon(
                    if (currentCategory == MediaCategory.VIDEO) Icons.Default.Check else Icons.Outlined.Videocam,
                    contentDescription = null,
                    tint = if (currentCategory == MediaCategory.VIDEO) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
            },
            onClick = {
                onDismiss()
                onSetCategory(MediaCategory.VIDEO)
            }
        )
        DropdownMenuItem(
            text = { Text("Mover a Pódcast") },
            leadingIcon = {
                Icon(
                    if (currentCategory == MediaCategory.PODCAST) Icons.Default.Check else Icons.Outlined.Podcasts,
                    contentDescription = null,
                    tint = if (currentCategory == MediaCategory.PODCAST) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
            },
            onClick = {
                onDismiss()
                onSetCategory(MediaCategory.PODCAST)
            }
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        DropdownMenuItem(
            text = {
                Text(
                    removeLabel ?: stringResource(R.string.library_remove_track),
                    color = MaterialTheme.colorScheme.error
                )
            },
            leadingIcon = {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            onClick = {
                onDismiss()
                onRemove()
            }
        )
    }
}

@Composable
fun FloatingMiniPlayer(
    playbackState: PlaybackState,
    onExpand: () -> Unit,
    onWatchVideo: () -> Unit,
    onPlayPause: () -> Unit,
    onToggleFavorite: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val track = playbackState.currentTrack ?: return
    val extras = LocalLocalifyExtras.current
    val canShowVideo = track.isVideo || playbackState.hasVideoStream
    val progress = if (playbackState.durationMs > 0L) {
        (playbackState.positionMs.toFloat() / playbackState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .testTag("mini_player_card"),
        shape = RoundedCornerShape(extras.cardCornerDp),
        color = extras.miniPlayerBg,
        border = BorderStroke(1.dp, extras.glassBorderColor),
        tonalElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onExpand)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 4.dp, top = 7.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CoverArtwork(
                    track = track,
                    modifier = Modifier.size(42.dp),
                    shape = RoundedCornerShape(8.dp),
                    maxSizePx = 144
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            playbackState.isRecovering -> "Reconectando…"
                            playbackState.loopCurrentUntilChange -> "Bucle · ${track.artist}"
                            canShowVideo && !playbackState.isVideoAudioOnly -> "VIDEO · ${track.artist}"
                            canShowVideo && playbackState.isVideoAudioOnly -> "Solo audio · ${track.artist}"
                            else -> track.artist
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (playbackState.isPlaying || playbackState.isRecovering || playbackState.loopCurrentUntilChange) {
                            MaterialTheme.colorScheme.primary
                        } else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (canShowVideo) {
                    IconButton(
                        onClick = onWatchVideo,
                        modifier = Modifier.testTag("mini_player_video_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Videocam,
                            contentDescription = "Ver video musical",
                            tint = if (!playbackState.isVideoAudioOnly) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.testTag("mini_player_fav_button")
                ) {
                    Icon(
                        imageVector = if (track.isFavorite) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = stringResource(R.string.cd_favorite_toggle),
                        tint = if (track.isFavorite) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = onPlayPause,
                    modifier = Modifier.testTag("mini_player_play_pause_button")
                ) {
                    Icon(
                        imageVector = if (playbackState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = stringResource(if (playbackState.isPlaying) R.string.pause else R.string.play),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .padding(horizontal = 10.dp)
                    .clip(CircleShape),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
            )
            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}

@Composable
fun CompactBottomNavBar(
    currentTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalLocalifyExtras.current
    val items = listOf(
        Triple(MainTab.HOME, stringResource(R.string.nav_home), Icons.Default.Home to Icons.Outlined.Home),
        Triple(MainTab.SEARCH, stringResource(R.string.nav_search), Icons.Default.Search to Icons.Outlined.Search),
        Triple(MainTab.LIBRARY, stringResource(R.string.nav_library), Icons.Default.LibraryMusic to Icons.Outlined.LibraryMusic),
        Triple(MainTab.PODCASTS, stringResource(R.string.nav_podcasts), Icons.Default.Podcasts to Icons.Outlined.Podcasts)
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        extras.navBarBg.copy(alpha = 0.90f),
                        extras.navBarBg
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (tab, label, icons) ->
                val selected = currentTab == tab
                val tint by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "navTint"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelectTab(tab) }
                        )
                        .padding(vertical = 6.dp)
                        .testTag("nav_tab_${tab.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (selected) icons.first else icons.second,
                        contentDescription = label,
                        tint = tint,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = tint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
