package com.example

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.configureAppCheck
import com.example.data.SupportedMedia
import com.example.ui.LocalifyViewModel
import com.example.ui.MainTab
import com.example.ui.components.CompactBottomNavBar
import com.example.ui.components.FloatingMiniPlayer
import com.example.ui.components.LocalifyWallpaperBackdrop
import com.example.ui.screens.CreatePlaylistDialog
import com.example.ui.screens.EditPlaylistDialog
import com.example.ui.screens.ExpandedPlayerSheet
import com.example.ui.screens.FoldersAndBackupSheet
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.LocalifyAiSheet
import com.example.ui.screens.PlaylistPickerDialog
import com.example.ui.screens.PodcastsVideoScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.ThemeStudioSheet
import com.example.ui.screens.TrackCoverDialog
import com.example.ui.screens.UsbExportSheet
import com.example.ui.theme.LocalifyTheme
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

private sealed interface PendingImageTarget {
    data object Wallpaper : PendingImageTarget
    data object NewPlaylistCover : PendingImageTarget
    data class EditPlaylistCover(val playlistId: Long) : PendingImageTarget
    data class TrackCover(val trackId: Long) : PendingImageTarget
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure Firebase App Check with launch intent before any UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            val vm: LocalifyViewModel = viewModel()
            val uiState by vm.uiState.collectAsStateWithLifecycle()
            val isLight = uiState.prefs.themeProfile.isLightMode

            LaunchedEffect(isLight) {
                if (isLight) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        ),
                        navigationBarStyle = SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    )
                }
            }

            LocalifyTheme(
                accentTheme = uiState.prefs.accentTheme,
                themeProfile = uiState.prefs.themeProfile
            ) {
                LocalifyApp(vm = vm)
            }
        }
    }
}

@Composable
private fun LocalifyApp(vm: LocalifyViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val playbackState by vm.playbackState.collectAsStateWithLifecycle()
    val aiMessages by vm.aiMessages.collectAsStateWithLifecycle()
    val aiUiState by vm.aiUiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingExportContent by remember { mutableStateOf("") }
    var pendingImageTarget by remember { mutableStateOf<PendingImageTarget?>(null) }

    // Zero-permission Android Photo Picker for gallery covers & global wallpaper
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val target = pendingImageTarget
        pendingImageTarget = null
        if (uri != null && target != null) {
            when (target) {
                PendingImageTarget.Wallpaper -> vm.setWallpaperFromUri(uri)
                PendingImageTarget.NewPlaylistCover -> vm.setPendingNewPlaylistCoverFromUri(uri)
                is PendingImageTarget.EditPlaylistCover -> vm.setPlaylistCoverFromUri(target.playlistId, uri)
                is PendingImageTarget.TrackCover -> vm.setTrackCoverFromUri(target.trackId, uri)
            }
        }
    }

    fun launchPhotoPicker(target: PendingImageTarget) {
        pendingImageTarget = target
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    // SAF zero-permission launchers
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        vm.importFiles(uris)
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        vm.importFolder(treeUri)
    }

    val saveM3u8Launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/x-mpegurl")
    ) { uri ->
        if (uri != null && pendingExportContent.isNotEmpty()) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(pendingExportContent.toByteArray(Charsets.UTF_8))
                }
                vm.emitMessage("Lista .m3u8 exportada correctamente")
            }.onFailure {
                vm.emitMessage("No se pudo guardar el archivo")
            }
        }
    }

    val saveTxtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null && pendingExportContent.isNotEmpty()) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(pendingExportContent.toByteArray(Charsets.UTF_8))
                }
                vm.emitMessage("Resumen .txt exportado correctamente")
            }.onFailure {
                vm.emitMessage("No se pudo guardar el resumen")
            }
        }
    }

    val saveJsonBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null && pendingExportContent.isNotEmpty()) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(pendingExportContent.toByteArray(Charsets.UTF_8))
                }
                vm.emitMessage("Respaldo JSON guardado correctamente")
            }.onFailure {
                vm.emitMessage("No se pudo guardar el respaldo JSON")
            }
        }
    }

    var notificationAsked by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* playback proceeds regardless of notification decision */ }

    fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationAsked) {
            notificationAsked = true
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val openLrcLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val trackId = playbackState.currentTrack?.id
        if (uri != null && trackId != null) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
                if (!text.isNullOrBlank()) {
                    vm.saveLrcContent(trackId, text)
                } else {
                    vm.emitMessage("El archivo .lrc está vacío")
                }
            }.onFailure {
                vm.emitMessage("No se pudo leer el archivo .lrc")
            }
        }
    }

    val openM3uLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                var displayName = "Playlist importada"
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val rawName = c.getString(0).orEmpty()
                        if (rawName.isNotBlank()) {
                            displayName = rawName.substringBeforeLast('.').ifBlank { displayName }
                        }
                    }
                }
                val text = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
                if (!text.isNullOrBlank()) {
                    vm.importM3uPlaylist(displayName, text)
                } else {
                    vm.emitMessage("El archivo .m3u está vacío")
                }
            }.onFailure {
                vm.emitMessage("No se pudo importar el archivo .m3u")
            }
        }
    }

    val openJsonBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val jsonText = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                    it.readText()
                }
                if (!jsonText.isNullOrBlank()) {
                    vm.restoreBackupJson(jsonText)
                } else {
                    vm.emitMessage("El archivo JSON está vacío")
                }
            }.onFailure {
                vm.emitMessage("No se pudo leer el archivo JSON")
            }
        }
    }

    val saveThemeJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null && pendingExportContent.isNotEmpty()) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(pendingExportContent.toByteArray(Charsets.UTF_8))
                }
                vm.emitMessage("Perfil de tema JSON exportado")
            }.onFailure {
                vm.emitMessage("No se pudo exportar el tema JSON")
            }
        }
    }

    val openThemeJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val jsonText = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
                if (!jsonText.isNullOrBlank()) {
                    vm.importThemeProfileJson(jsonText)
                } else {
                    vm.emitMessage("El archivo JSON está vacío")
                }
            }.onFailure {
                vm.emitMessage("No se pudo leer el perfil de tema JSON")
            }
        }
    }

    LaunchedEffect(Unit) {
        vm.messages.collectLatest { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val hasMiniPlayer = playbackState.currentTrack != null

    Box(modifier = Modifier.fillMaxSize()) {
        // Solid resolved base color + optional global wallpaper & scrim
        LocalifyWallpaperBackdrop(
            modifier = Modifier.fillMaxSize(),
            forExpandedPlayer = false
        )

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = if (hasMiniPlayer) 68.dp else 4.dp)
                )
            },
            bottomBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    AnimatedVisibility(
                        visible = hasMiniPlayer && !uiState.isPlayerExpanded,
                        enter = fadeIn() + slideInVertically { it / 2 },
                        exit = fadeOut() + slideOutVertically { it / 2 }
                    ) {
                        Column {
                            FloatingMiniPlayer(
                                playbackState = playbackState,
                                onExpand = { vm.setPlayerExpanded(true) },
                                onWatchVideo = { vm.watchCurrentTrackVideo() },
                                onPlayPause = { vm.playerEngine.togglePlayPause() },
                                onToggleFavorite = {
                                    playbackState.currentTrack?.let { vm.toggleFavorite(it) }
                                },
                                onNext = { vm.playerEngine.skipNext() }
                            )
                            Box(modifier = Modifier.height(6.dp))
                        }
                    }
                    CompactBottomNavBar(
                        currentTab = uiState.currentTab,
                        onSelectTab = { vm.selectTab(it) }
                    )
                }
            }
        ) { innerPadding ->
            val contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding(),
                bottom = innerPadding.calculateBottomPadding()
            )

            Box(modifier = Modifier.fillMaxSize()) {
                when (uiState.currentTab) {
                    MainTab.HOME -> HomeScreen(
                        uiState = uiState,
                        playbackState = playbackState,
                        bottomPadding = contentPadding,
                        onToggleTheme = { vm.setShowThemeStudio(true) },
                        onSelectHomeFilter = { vm.setHomeFilter(it) },
                        onImportFiles = { filePickerLauncher.launch(SupportedMedia.PICKER_MIME_TYPES) },
                        onImportFolder = { folderPickerLauncher.launch(null) },
                        onReindexFolders = { vm.reindexLinkedFolders() },
                        onOpenBackupSheet = { vm.setShowBackupSheet(true) },
                        onLoadDemoAudio = { vm.loadDemoAudio() },
                        onPlayTrack = { track, queue, audioOnly ->
                            requestNotificationPermissionIfNeeded()
                            vm.playTrack(track, queue, resumeFromSaved = true, openExpanded = false, startAudioOnly = audioOnly)
                        },
                        onToggleFavorite = { vm.toggleFavorite(it) },
                        onAddToQueue = { vm.addToQueue(it) },
                        onAddToPlaylist = { vm.openPlaylistPicker(it) },
                        onSetCategory = { track, cat -> vm.setTrackCategory(track, cat) },
                        onDeleteTrack = { vm.deleteTrack(it) },
                        onOpenUsbExport = { vm.setShowUsbExportSheet(true) },
                        onChangeCover = { vm.openTrackCoverSheet(it) },
                        onOpenAiAssistant = { vm.setShowAiSheet(true) }
                    )

                    MainTab.SEARCH -> SearchScreen(
                        uiState = uiState,
                        playbackState = playbackState,
                        bottomPadding = contentPadding,
                        onQueryChange = { vm.setSearchQuery(it) },
                        onFilterChange = { vm.setSearchFilter(it) },
                        onPlayTrack = { track, queue ->
                            requestNotificationPermissionIfNeeded()
                            vm.playTrack(track, queue)
                        },
                        onToggleFavorite = { vm.toggleFavorite(it) },
                        onAddToQueue = { vm.addToQueue(it) },
                        onAddToPlaylist = { vm.openPlaylistPicker(it) },
                        onSetCategory = { track, cat -> vm.setTrackCategory(track, cat) },
                        onDeleteTrack = { vm.deleteTrack(it) },
                        onChangeCover = { vm.openTrackCoverSheet(it) }
                    )

                    MainTab.LIBRARY -> LibraryScreen(
                        uiState = uiState,
                        playbackState = playbackState,
                        bottomPadding = contentPadding,
                        onSelectFilter = { vm.setLibraryFilter(it) },
                        onOpenPlaylist = { vm.openPlaylist(it) },
                        onCreatePlaylistClick = { vm.setShowCreatePlaylistDialog(true) },
                        onDeletePlaylist = { vm.deletePlaylist(it) },
                        onRemoveFromPlaylist = { plId, trackId -> vm.removeTrackFromPlaylist(plId, trackId) },
                        onImportFolder = { folderPickerLauncher.launch(null) },
                        onImportM3u = { openM3uLauncher.launch(arrayOf("audio/x-mpegurl", "application/vnd.apple.mpegurl", "text/plain", "*/*")) },
                        onReindexFolders = { vm.reindexLinkedFolders() },
                        onOpenBackupSheet = { vm.setShowBackupSheet(true) },
                        onOpenUsbExport = { vm.setShowUsbExportSheet(true) },
                        onClearDemoAudio = { vm.clearDemoAudio() },
                        onPlayTrack = { track, queue ->
                            requestNotificationPermissionIfNeeded()
                            vm.playTrack(track, queue)
                        },
                        onToggleFavorite = { vm.toggleFavorite(it) },
                        onAddToQueue = { vm.addToQueue(it) },
                        onAddToPlaylist = { vm.openPlaylistPicker(it) },
                        onSetCategory = { track, cat -> vm.setTrackCategory(track, cat) },
                        onDeleteTrack = { vm.deleteTrack(it) },
                        onOpenThemeStudio = { vm.setShowThemeStudio(true) },
                        onEditPlaylist = { vm.openEditPlaylist(it) },
                        onChangeCover = { vm.openTrackCoverSheet(it) },
                        onOpenAiAssistant = { vm.setShowAiSheet(true) }
                    )

                    MainTab.PODCASTS -> PodcastsVideoScreen(
                        uiState = uiState,
                        playbackState = playbackState,
                        bottomPadding = contentPadding,
                        onImportFolder = { folderPickerLauncher.launch(null) },
                        onPlayWithMode = { track, queue, audioOnly ->
                            requestNotificationPermissionIfNeeded()
                            vm.playTrack(
                                track = track,
                                queue = queue,
                                resumeFromSaved = true,
                                openExpanded = true,
                                startAudioOnly = audioOnly
                            )
                        },
                        onToggleFavorite = { vm.toggleFavorite(it) },
                        onAddToQueue = { vm.addToQueue(it) },
                        onAddToPlaylist = { vm.openPlaylistPicker(it) },
                        onSetCategory = { track, cat -> vm.setTrackCategory(track, cat) },
                        onDeleteTrack = { vm.deleteTrack(it) },
                        onChangeCover = { vm.openTrackCoverSheet(it) }
                    )
                }

                if (uiState.isImporting) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .align(Alignment.TopCenter),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = Color.Transparent
                    )
                }
            }
        }

        // Full-Screen Hybrid Expanded Player Overlay
        AnimatedVisibility(
            visible = uiState.isPlayerExpanded && playbackState.currentTrack != null,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
        ) {
            ExpandedPlayerSheet(
                exoPlayer = vm.playerEngine.exoPlayer,
                playbackState = playbackState,
                isFullscreen = uiState.isFullscreenVideo,
                onSetFullscreen = { vm.setFullscreenVideo(it) },
                onCollapse = { vm.setPlayerExpanded(false) },
                onPlayPause = { vm.playerEngine.togglePlayPause() },
                onSeekTo = { vm.playerEngine.seekTo(it) },
                onSeekBy = { vm.playerEngine.seekBy(it) },
                onPrevious = { vm.playerEngine.skipPrevious() },
                onNext = { vm.playerEngine.skipNext() },
                onToggleShuffle = { vm.toggleShuffle() },
                onCycleRepeat = { vm.cycleRepeatMode() },
                onToggleFavorite = { vm.toggleFavorite(it) },
                onToggleLoopCurrent = { vm.toggleLoopCurrentUntilChange() },
                onAddToPlaylist = { vm.openPlaylistPicker(it) },
                onSetAudioOnly = { vm.playerEngine.setVideoAudioOnly(it) },
                onSetSpeed = { vm.setPlaybackSpeed(it) },
                onSetEqPreset = { vm.setEqPreset(it) },
                onSetCrossfadeSeconds = { vm.setCrossfadeSeconds(it) },
                onSetNormalizeVolume = { vm.setNormalizeVolume(it) },
                onSetMixWithOtherApps = { vm.setMixWithOtherApps(it) },
                onSetSleepTimer = { vm.playerEngine.setSleepTimerMinutes(it) },
                onSaveNotes = { id, notes -> vm.saveNotes(id, notes) },
                onImportLrcClick = { openLrcLauncher.launch(arrayOf("text/plain", "application/octet-stream", "*/*")) },
                onRetryPlayback = { vm.playerEngine.retryCurrentTrack() },
                onPlayQueueItem = { item ->
                    vm.playerEngine.playTrack(item, playbackState.queue, resumeFromSaved = false)
                },
                onMoveQueueItem = { from, to -> vm.playerEngine.moveQueueItem(from, to) },
                onRemoveQueueItem = { idx -> vm.playerEngine.removeFromQueue(idx) },
                onEditTrackCover = { vm.openTrackCoverSheet(it) }
            )
        }

        // Full-Screen Localify AI Assistant Overlay
        AnimatedVisibility(
            visible = uiState.showAiSheet,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
        ) {
            LocalifyAiSheet(
                messages = aiMessages,
                aiUiState = aiUiState,
                trackCount = uiState.allTracks.size,
                playlistCount = uiState.playlists.size,
                favoritesCount = uiState.favorites.size,
                onSendPrompt = { vm.sendAiPrompt(it) },
                onRetry = { vm.retryLastAiPrompt() },
                onClearChat = { vm.clearAiChat() },
                onOpenPlaylist = { vm.openPlaylistFromAi(it) },
                onDismiss = { vm.setShowAiSheet(false) }
            )
        }

        // Linked Folders & JSON Backup Sheet
        if (uiState.showBackupSheet) {
            FoldersAndBackupSheet(
                linkedFolders = uiState.linkedFolders,
                autoSyncOnLaunch = uiState.prefs.autoSyncOnLaunch,
                onToggleAutoSync = { vm.setAutoSyncOnLaunch(it) },
                onDismiss = { vm.setShowBackupSheet(false) },
                onAddFolder = {
                    vm.setShowBackupSheet(false)
                    folderPickerLauncher.launch(null)
                },
                onReindexAll = {
                    vm.setShowBackupSheet(false)
                    vm.reindexLinkedFolders()
                },
                onDeleteFolder = { vm.deleteLinkedFolder(it) },
                onExportJson = {
                    scope.launch {
                        pendingExportContent = vm.generateBackupJson()
                        saveJsonBackupLauncher.launch("localify_respaldo.json")
                    }
                },
                onImportJson = {
                    openJsonBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                }
            )
        }

        // USB / Folder Export Sheet
        if (uiState.showUsbExportSheet) {
            UsbExportSheet(
                uiState = uiState,
                onDismiss = { vm.setShowUsbExportSheet(false) },
                onCopySummary = { text ->
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Localify Lista USB", text))
                    vm.emitMessage("Resumen copiado al portapapeles")
                },
                onShareSummary = { text ->
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Localify · Lista para USB / Carpeta")
                        putExtra(Intent.EXTRA_TEXT, text)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(sendIntent, "Compartir lista"))
                    }.onFailure {
                        vm.emitMessage("No se encontró una app para compartir")
                    }
                },
                onSaveM3u8 = { filename, content ->
                    pendingExportContent = content
                    saveM3u8Launcher.launch(filename)
                },
                onSaveTxt = { filename, content ->
                    pendingExportContent = content
                    saveTxtLauncher.launch(filename)
                },
                onImportM3u = {
                    openM3uLauncher.launch(arrayOf("audio/x-mpegurl", "application/vnd.apple.mpegurl", "text/plain", "*/*"))
                }
            )
        }

        if (uiState.showThemeStudio) {
            ThemeStudioSheet(
                profile = uiState.prefs.themeProfile,
                onSelectMod = { vm.setUiMod(it) },
                onToggleLightMode = { vm.setLightMode(it) },
                onUpdateProfile = { vm.updateThemeProfile(it) },
                onPickWallpaper = { launchPhotoPicker(PendingImageTarget.Wallpaper) },
                onClearWallpaper = { vm.clearWallpaper() },
                onExportThemeJson = {
                    pendingExportContent = vm.exportThemeProfileJson()
                    saveThemeJsonLauncher.launch("localify_tema.json")
                },
                onImportThemeJson = {
                    openThemeJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                },
                onResetDefault = { vm.resetThemeProfile() },
                onDismiss = { vm.setShowThemeStudio(false) }
            )
        }

        if (uiState.showCreatePlaylistDialog) {
            CreatePlaylistDialog(
                coverPath = uiState.pendingNewPlaylistCoverPath,
                onPickCover = { launchPhotoPicker(PendingImageTarget.NewPlaylistCover) },
                onClearCover = { vm.clearPendingNewPlaylistCover() },
                onDismiss = { vm.setShowCreatePlaylistDialog(false) },
                onCreate = { name, desc -> vm.createPlaylist(name, desc) }
            )
        }

        uiState.playlistForEdit?.let { pl ->
            EditPlaylistDialog(
                playlist = pl,
                onPickCover = { launchPhotoPicker(PendingImageTarget.EditPlaylistCover(pl.entity.id)) },
                onClearCover = { vm.clearPlaylistCover(pl.entity.id) },
                onDismiss = { vm.openEditPlaylist(null) },
                onSave = { name, desc, coverPath -> vm.updatePlaylist(pl.entity.id, name, desc, coverPath) }
            )
        }

        uiState.trackForCoverSheet?.let { track ->
            TrackCoverDialog(
                track = track,
                onPickGallery = { launchPhotoPicker(PendingImageTarget.TrackCover(track.id)) },
                onExtractFrame = { vm.extractTrackFrameCover(track) },
                onClearCover = { vm.clearTrackCover(track.id) },
                onDismiss = { vm.openTrackCoverSheet(null) }
            )
        }

        uiState.trackForPlaylistPicker?.let { track ->
            PlaylistPickerDialog(
                track = track,
                playlists = uiState.playlists,
                onDismiss = { vm.openPlaylistPicker(null) },
                onSelectPlaylist = { plId -> vm.addTrackToPlaylist(plId, track) },
                onCreateNew = { vm.setShowCreatePlaylistDialog(true) }
            )
        }
    }
}
