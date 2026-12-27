package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.EqPreset
import com.example.data.LinkedFolderEntity
import com.example.data.LocalMediaImporter
import com.example.data.LocalifyBackupManager
import com.example.data.LocalifyDatabase
import com.example.data.LocalifyRepository
import com.example.data.MediaCategory
import com.example.data.MediaItemEntity
import com.example.data.PlaylistModel
import com.example.data.PreferencesManager
import com.example.data.RepeatMode
import com.example.data.ThemeProfileBackup
import com.example.data.UserPrefs
import com.example.player.LocalifyPlayerEngine
import com.example.player.PlaybackState
import android.util.Log
import com.example.ai.AiActionBadge
import com.example.ai.AiActionType
import com.example.ai.AiChatMessage
import com.example.ai.AiPlannedAction
import com.example.ai.AiUiState
import com.example.ai.LocalifyAiRepository
import com.example.ai.LocalifyLibrarySnapshot
import com.example.ui.theme.AccentTheme
import com.example.ui.theme.ThemeProfile
import com.example.ui.theme.UiMod
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MainTab {
    HOME, SEARCH, LIBRARY, PODCASTS
}

enum class HomeFilter(val label: String) {
    ALL("Todo"),
    VIDEOS_PODCASTS("Videos / Pódcasts"),
    MUSIC("Música"),
    IN_PROGRESS("En curso")
}

enum class SearchFilter(val label: String) {
    ALL("Todo"),
    VIDEO("Video"),
    PODCAST("Pódcast"),
    AUDIO("Música"),
    FAVORITES("Favoritos"),
    NOTES("Con notas")
}

enum class LibraryFilter(val label: String) {
    ALL("Todo"),
    PLAYLISTS("Playlists"),
    FAVORITES("Favoritos"),
    HISTORY("Historial"),
    MUSIC("Música")
}

enum class UsbExportSource(val label: String) {
    ALL("Toda la biblioteca"),
    FAVORITES("Favoritos"),
    VIDEOS("Videos / Pódcasts")
}

data class LocalifyUiState(
    val currentTab: MainTab = MainTab.HOME,
    val homeFilter: HomeFilter = HomeFilter.ALL,
    val allTracks: List<MediaItemEntity> = emptyList(),
    val favorites: List<MediaItemEntity> = emptyList(),
    val videosAndPodcasts: List<MediaItemEntity> = emptyList(),
    val recentPlayed: List<MediaItemEntity> = emptyList(),
    val playlists: List<PlaylistModel> = emptyList(),
    val dynamicPlaylists: List<PlaylistModel> = emptyList(),
    val linkedFolders: List<LinkedFolderEntity> = emptyList(),
    val prefs: UserPrefs = UserPrefs(),
    val searchQuery: String = "",
    val searchFilter: SearchFilter = SearchFilter.ALL,
    val libraryFilter: LibraryFilter = LibraryFilter.ALL,
    val selectedPlaylistId: Long? = null,
    val isImporting: Boolean = false,
    val isPlayerExpanded: Boolean = false,
    val isFullscreenVideo: Boolean = false,
    val showUsbExportSheet: Boolean = false,
    val showBackupSheet: Boolean = false,
    val showCreatePlaylistDialog: Boolean = false,
    val showThemeStudio: Boolean = false,
    val trackForPlaylistPicker: MediaItemEntity? = null,
    val trackForCoverSheet: MediaItemEntity? = null,
    val playlistForEdit: PlaylistModel? = null,
    val pendingNewPlaylistCoverPath: String? = null,
    val showAiSheet: Boolean = false
) {
    val hasDemoTracks: Boolean get() = allTracks.any { it.isDemo }
    val allPlaylistsCombined: List<PlaylistModel> get() = dynamicPlaylists + playlists
    val selectedPlaylist: PlaylistModel?
        get() = allPlaylistsCombined.firstOrNull { it.entity.id == selectedPlaylistId }
    val inProgressTracks: List<MediaItemEntity>
        get() = allTracks
            .filter {
                it.shouldResumeProgress &&
                    it.lastPositionMs > 1500L &&
                    (it.durationMs <= 0L || it.lastPositionMs < it.durationMs - 2000L)
            }
            .sortedByDescending { it.lastPlayedAt }
    val musicTracks: List<MediaItemEntity>
        get() = allTracks.filter { it.isMusicCategory }
    val videoOnlyTracks: List<MediaItemEntity>
        get() = allTracks.filter { it.isVideoCategory }
    val podcastOnlyTracks: List<MediaItemEntity>
        get() = allTracks.filter { it.isPodcastCategory }
}

class LocalifyViewModel(application: Application) : AndroidViewModel(application) {

    private val db = LocalifyDatabase.getInstance(application)
    private val prefsManager = PreferencesManager(application)
    private val repository = LocalifyRepository(
        context = application,
        dao = db.localifyDao(),
        importer = LocalMediaImporter(application)
    )
    private val backupManager = LocalifyBackupManager(
        dao = db.localifyDao(),
        prefsManager = prefsManager
    )

    val playerEngine = LocalifyPlayerEngine(
        context = application,
        scope = viewModelScope,
        onSavePosition = { trackId, posMs ->
            viewModelScope.launch { repository.savePosition(trackId, posMs) }
        },
        onTrackStarted = { trackId ->
            viewModelScope.launch {
                repository.markPlayed(trackId)
                prefsManager.setLastTrackId(trackId)
            }
        }
    )

    val playbackState: StateFlow<PlaybackState> = playerEngine.state

    private val _currentTab = MutableStateFlow(MainTab.HOME)
    private val _homeFilter = MutableStateFlow(HomeFilter.ALL)
    private val _searchQuery = MutableStateFlow("")
    private val _searchFilter = MutableStateFlow(SearchFilter.ALL)
    private val _libraryFilter = MutableStateFlow(LibraryFilter.ALL)
    private val _selectedPlaylistId = MutableStateFlow<Long?>(null)
    private val _isImporting = MutableStateFlow(false)
    private val _isPlayerExpanded = MutableStateFlow(false)
    private val _isFullscreenVideo = MutableStateFlow(false)
    private val _showUsbExportSheet = MutableStateFlow(false)
    private val _showBackupSheet = MutableStateFlow(false)
    private val _showCreatePlaylistDialog = MutableStateFlow(false)
    private val _showThemeStudio = MutableStateFlow(false)
    private val _trackForPlaylistPicker = MutableStateFlow<MediaItemEntity?>(null)
    private val _trackForCoverSheet = MutableStateFlow<MediaItemEntity?>(null)
    private val _playlistForEdit = MutableStateFlow<PlaylistModel?>(null)
    private val _pendingNewPlaylistCoverPath = MutableStateFlow<String?>(null)
    private val _showAiSheet = MutableStateFlow(false)

    private val aiRepository = LocalifyAiRepository()
    private var nextAiMessageId = 1L
    private val _aiMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val aiMessages: StateFlow<List<AiChatMessage>> = _aiMessages.asStateFlow()

    private val _aiUiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiUiState: StateFlow<AiUiState> = _aiUiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val baseDataFlow = combine(
        repository.allTracks,
        repository.favorites,
        repository.videosAndPodcasts,
        repository.recentPlayed,
        repository.playlistsWithTracks
    ) { all, fav, vidPod, recent, playlists ->
        BaseData(all, fav, vidPod, recent, playlists)
    }

    private val navFilterFlow = combine(
        _currentTab,
        _homeFilter,
        _searchQuery,
        _searchFilter,
        _libraryFilter
    ) { tab, homeFilter, query, sFilter, lFilter ->
        NavFilterState(tab, homeFilter, query, sFilter, lFilter)
    }

    private val modalFlowA = combine(
        _isImporting,
        _isPlayerExpanded,
        _isFullscreenVideo,
        _selectedPlaylistId,
        _trackForPlaylistPicker
    ) { importing, expanded, fullscreen, plId, pickerTrack ->
        ModalStateA(importing, expanded, fullscreen, plId, pickerTrack)
    }

    private val modalFlowB = combine(
        _showUsbExportSheet,
        _showBackupSheet,
        _showCreatePlaylistDialog,
        repository.linkedFolders,
        repository.dynamicPlaylists
    ) { usbSheet, backupSheet, createPl, folders, dynPl ->
        ModalStateB(usbSheet, backupSheet, createPl, folders, dynPl)
    }

    private val modalFlowC = combine(
        _showThemeStudio,
        _trackForCoverSheet,
        _playlistForEdit,
        _pendingNewPlaylistCoverPath,
        _showAiSheet
    ) { themeStudio, coverTrack, editPl, pendingNewPlCover, showAi ->
        ModalStateC(themeStudio, coverTrack, editPl, pendingNewPlCover, showAi)
    }

    private val baseCombinedFlow = combine(
        baseDataFlow,
        prefsManager.prefsFlow,
        navFilterFlow,
        modalFlowA,
        modalFlowB
    ) { data, prefs, nav, mA, mB ->
        LocalifyUiState(
            currentTab = nav.tab,
            homeFilter = nav.homeFilter,
            allTracks = data.all,
            favorites = data.fav,
            videosAndPodcasts = data.vidPod,
            recentPlayed = data.recent,
            playlists = data.playlists,
            dynamicPlaylists = mB.dynamicPlaylists,
            linkedFolders = mB.linkedFolders,
            prefs = prefs,
            searchQuery = nav.query,
            searchFilter = nav.searchFilter,
            libraryFilter = nav.libraryFilter,
            selectedPlaylistId = mA.selectedPlaylistId,
            isImporting = mA.importing,
            isPlayerExpanded = mA.expanded,
            isFullscreenVideo = mA.fullscreen,
            showUsbExportSheet = mB.usbSheet,
            showBackupSheet = mB.backupSheet,
            showCreatePlaylistDialog = mB.createPl,
            trackForPlaylistPicker = mA.pickerTrack
        )
    }

    val uiState: StateFlow<LocalifyUiState> = combine(
        baseCombinedFlow,
        modalFlowC
    ) { baseState, mC ->
        baseState.copy(
            showThemeStudio = mC.themeStudio,
            trackForCoverSheet = mC.coverTrack,
            playlistForEdit = mC.editPl,
            pendingNewPlaylistCoverPath = mC.pendingNewPlCover,
            showAiSheet = mC.showAi
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = LocalifyUiState()
    )

    init {
        viewModelScope.launch {
            val savedPrefs = prefsManager.prefsFlow.first()
            playerEngine.setSpeed(savedPrefs.playbackSpeed)
            playerEngine.setEqPreset(savedPrefs.eqPreset)
            playerEngine.setShuffle(savedPrefs.shuffleEnabled)
            playerEngine.setRepeatMode(savedPrefs.repeatMode)
            playerEngine.setCrossfadeSeconds(savedPrefs.crossfadeSeconds)
            playerEngine.setNormalizeVolume(savedPrefs.normalizeVolume)
            playerEngine.setMixWithOtherApps(savedPrefs.mixWithOtherApps)

            // Part 2.B.3: Silent Auto-sync on launch for linked folders
            if (savedPrefs.autoSyncOnLaunch) {
                launch {
                    val result = repository.reindexAllLinkedFolders()
                    if (result.importedCount > 0) {
                        _messages.emit("Auto-sync: +${result.importedCount} archivos nuevos")
                    }
                }
            }

            repository.allTracks.collect { tracks ->
                playerEngine.syncTrackMetadata(tracks)
                if (playerEngine.state.value.currentTrack == null && savedPrefs.lastTrackId > 0L) {
                    tracks.firstOrNull { it.id == savedPrefs.lastTrackId }?.let { last ->
                        playerEngine.restoreLastTrack(last)
                    }
                }
            }
        }
    }

    fun selectTab(tab: MainTab) {
        _currentTab.value = tab
        if (tab != MainTab.LIBRARY) {
            _selectedPlaylistId.value = null
        }
    }

    fun setHomeFilter(filter: HomeFilter) { _homeFilter.value = filter }
    fun setSearchQuery(query: String) { _searchQuery.value = query }
    fun setSearchFilter(filter: SearchFilter) { _searchFilter.value = filter }
    fun setLibraryFilter(filter: LibraryFilter) {
        _libraryFilter.value = filter
        _selectedPlaylistId.value = null
    }
    fun openPlaylist(playlistId: Long?) { _selectedPlaylistId.value = playlistId }
    fun setPlayerExpanded(expanded: Boolean) {
        _isPlayerExpanded.value = expanded
        if (!expanded) _isFullscreenVideo.value = false
    }
    fun setFullscreenVideo(fullscreen: Boolean) { _isFullscreenVideo.value = fullscreen }
    fun setShowUsbExportSheet(show: Boolean) { _showUsbExportSheet.value = show }
    fun setShowBackupSheet(show: Boolean) { _showBackupSheet.value = show }
    fun setShowCreatePlaylistDialog(show: Boolean) {
        _showCreatePlaylistDialog.value = show
        if (!show) _pendingNewPlaylistCoverPath.value = null
    }
    fun setShowThemeStudio(show: Boolean) { _showThemeStudio.value = show }
    fun setShowAiSheet(show: Boolean) { _showAiSheet.value = show }
    fun openPlaylistPicker(track: MediaItemEntity?) { _trackForPlaylistPicker.value = track }
    fun openTrackCoverSheet(track: MediaItemEntity?) { _trackForCoverSheet.value = track }
    fun openEditPlaylist(playlist: PlaylistModel?) { _playlistForEdit.value = playlist }
    fun clearPendingNewPlaylistCover() { _pendingNewPlaylistCoverPath.value = null }

    // --- Localify AI Assistant (Firebase AI Logic) ---
    fun clearAiChat() {
        aiRepository.clearHistory()
        _aiMessages.value = emptyList()
        _aiUiState.value = AiUiState.Idle
    }

    fun openPlaylistFromAi(playlistId: Long) {
        _showAiSheet.value = false
        _currentTab.value = MainTab.LIBRARY
        _libraryFilter.value = LibraryFilter.PLAYLISTS
        _selectedPlaylistId.value = playlistId
    }

    fun retryLastAiPrompt() {
        val currentError = _aiUiState.value as? AiUiState.Error ?: return
        sendAiPromptInternal(currentError.failedPrompt, appendUserBubble = false)
    }

    fun sendAiPrompt(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() || _aiUiState.value is AiUiState.Loading) return
        sendAiPromptInternal(prompt, appendUserBubble = true)
    }

    private fun sendAiPromptInternal(prompt: String, appendUserBubble: Boolean) {
        if (appendUserBubble) {
            _aiMessages.value = _aiMessages.value + AiChatMessage(
                id = nextAiMessageId++,
                isUser = true,
                text = prompt
            )
        }
        _aiUiState.value = AiUiState.Loading("Pensando…")

        viewModelScope.launch {
            try {
                val stateSnap = uiState.value
                val playSnap = playbackState.value
                val snapshot = LocalifyLibrarySnapshot(
                    tracks = stateSnap.allTracks,
                    playlists = stateSnap.playlists,
                    currentTrackId = playSnap.currentTrack?.id,
                    isPlaying = playSnap.isPlaying,
                    linkedFolderCount = stateSnap.linkedFolders.size,
                    activeMod = stateSnap.prefs.themeProfile.uiMod,
                    isLightMode = stateSnap.prefs.themeProfile.isLightMode,
                    mixWithOtherApps = stateSnap.prefs.mixWithOtherApps,
                    loopCurrentTrack = playSnap.loopCurrentUntilChange
                )

                val response = aiRepository.sendMessage(prompt, snapshot)
                val badges = executeAiActions(response.actions, stateSnap)

                _aiMessages.value = _aiMessages.value + AiChatMessage(
                    id = nextAiMessageId++,
                    isUser = false,
                    text = response.reply,
                    actions = badges
                )
                _aiUiState.value = AiUiState.Idle
            } catch (e: TimeoutCancellationException) {
                Log.e("LocalifyAI", "AI request timed out", e)
                _aiUiState.value = AiUiState.Error(
                    message = "La solicitud tardó demasiado en responder. Revisa tu conexión e inténtalo de nuevo.",
                    failedPrompt = prompt
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("LocalifyAI", "AI request failed", e)
                _aiUiState.value = AiUiState.Error(
                    message = e.localizedMessage ?: "Error al comunicarse con Localify AI.",
                    failedPrompt = prompt
                )
            }
        }
    }

    private suspend fun executeAiActions(
        actions: List<AiPlannedAction>,
        snapshot: LocalifyUiState
    ): List<AiActionBadge> {
        if (actions.isEmpty()) return emptyList()
        val badges = mutableListOf<AiActionBadge>()
        val tracksById = snapshot.allTracks.associateBy { it.id }
        val playlistsById = snapshot.playlists.associateBy { it.entity.id }.toMutableMap()

        for (action in actions) {
            when (action.type) {
                AiActionType.CREATE_PLAYLIST -> {
                    val name = action.playlistName?.takeIf { it.isNotBlank() } ?: "Nueva Playlist IA"
                    val desc = action.description.orEmpty()
                    val newId = repository.createPlaylist(name, desc, null)
                    val validTracks = action.trackIds.mapNotNull { tracksById[it] }.distinctBy { it.id }
                    validTracks.forEach { track ->
                        repository.addTrackToPlaylist(newId, track.id)
                    }
                    playlistsById[newId] = PlaylistModel(
                        entity = com.example.data.PlaylistEntity(
                            id = newId,
                            name = name,
                            description = desc
                        ),
                        tracks = validTracks,
                        isDynamic = false
                    )
                    val label = if (validTracks.isNotEmpty()) {
                        "Playlist «$name» creada · ${validTracks.size} pistas añadidas"
                    } else {
                        "Playlist «$name» creada"
                    }
                    badges.add(AiActionBadge(label = label, playlistId = newId, isSuccess = true))
                }

                AiActionType.ADD_TO_PLAYLIST -> {
                    val target = action.playlistId?.let { playlistsById[it] }
                        ?: action.playlistName?.let { targetName ->
                            playlistsById.values.firstOrNull {
                                it.entity.name.equals(targetName, ignoreCase = true)
                            }
                        }
                    if (target == null) {
                        val requestedName = action.playlistName ?: "seleccionada"
                        badges.add(AiActionBadge(label = "No se encontró la playlist «$requestedName»", isSuccess = false))
                    } else {
                        val validTracks = action.trackIds.mapNotNull { tracksById[it] }.distinctBy { it.id }
                        if (validTracks.isEmpty()) {
                            badges.add(AiActionBadge(label = "No hubo pistas válidas para añadir", isSuccess = false))
                        } else {
                            validTracks.forEach { track ->
                                repository.addTrackToPlaylist(target.entity.id, track.id)
                            }
                            badges.add(
                                AiActionBadge(
                                    label = "${validTracks.size} pistas añadidas a «${target.entity.name}»",
                                    playlistId = target.entity.id,
                                    isSuccess = true
                                )
                            )
                        }
                    }
                }

                AiActionType.REMOVE_FROM_PLAYLIST -> {
                    val target = action.playlistId?.let { playlistsById[it] }
                        ?: action.playlistName?.let { targetName ->
                            playlistsById.values.firstOrNull {
                                it.entity.name.equals(targetName, ignoreCase = true)
                            }
                        }
                    if (target != null && action.trackIds.isNotEmpty()) {
                        action.trackIds.forEach { tId ->
                            repository.removeTrackFromPlaylist(target.entity.id, tId)
                        }
                        badges.add(
                            AiActionBadge(
                                label = "${action.trackIds.size} pistas quitadas de «${target.entity.name}»",
                                playlistId = target.entity.id,
                                isSuccess = true
                            )
                        )
                    }
                }

                AiActionType.PLAY_TRACK -> {
                    val track = action.trackId?.let { tracksById[it] }
                    if (track != null) {
                        val queue = snapshot.allTracks.ifEmpty { listOf(track) }
                        playTrack(
                            track = track,
                            queue = queue,
                            resumeFromSaved = true,
                            openExpanded = false,
                            startAudioOnly = action.audioOnly == true
                        )
                        badges.add(AiActionBadge(label = "Reproduciendo «${track.title}»", isSuccess = true))
                    }
                }

                AiActionType.ADD_TO_QUEUE -> {
                    val validTracks = action.trackIds.mapNotNull { tracksById[it] }.distinctBy { it.id }
                    if (validTracks.isNotEmpty()) {
                        validTracks.forEach { addToQueue(it) }
                        badges.add(AiActionBadge(label = "${validTracks.size} pistas añadidas a la cola", isSuccess = true))
                    }
                }

                AiActionType.SET_CATEGORY -> {
                    val track = action.trackId?.let { tracksById[it] }
                    val cat = action.category
                    if (track != null && cat != null) {
                        repository.setTrackCategoryLocked(track.id, cat)
                        badges.add(AiActionBadge(label = "«${track.title}» movido a ${cat.label}", isSuccess = true))
                    }
                }

                AiActionType.TOGGLE_FAVORITE -> {
                    val track = action.trackId?.let { tracksById[it] }
                    if (track != null) {
                        repository.toggleFavorite(track)
                        val msg = if (!track.isFavorite) "Añadido a favoritos: «${track.title}»" else "Quitado de favoritos: «${track.title}»"
                        badges.add(AiActionBadge(label = msg, isSuccess = true))
                    }
                }

                AiActionType.SET_UI_MOD -> {
                    val mod = action.uiMod
                    if (mod != null) {
                        setUiMod(mod)
                        badges.add(AiActionBadge(label = "Mod ${mod.label} activado", isSuccess = true))
                    }
                }

                AiActionType.SET_LIGHT_MODE -> {
                    val enabled = action.lightMode
                    if (enabled != null) {
                        setLightMode(enabled)
                        badges.add(
                            AiActionBadge(
                                label = if (enabled) "Modo Claro activado" else "Modo Oscuro activado",
                                isSuccess = true
                            )
                        )
                    }
                }

                AiActionType.OPEN_PLAYLIST -> {
                    val target = action.playlistId?.let { playlistsById[it] }
                    if (target != null) {
                        badges.add(
                            AiActionBadge(
                                label = "Abrir «${target.entity.name}»",
                                playlistId = target.entity.id,
                                isSuccess = true
                            )
                        )
                    }
                }

                AiActionType.NONE -> Unit
            }
        }
        return badges
    }

    fun toggleAccentTheme() {
        val current = uiState.value.prefs.accentTheme
        val next = if (current == AccentTheme.CLASSIC_GREEN) {
            AccentTheme.LILAC_GLASS
        } else {
            AccentTheme.CLASSIC_GREEN
        }
        viewModelScope.launch {
            prefsManager.setAccentTheme(next)
            _messages.emit("Acento: ${next.label}")
        }
    }

    // --- Personalización Absoluta ---
    fun updateThemeProfile(profile: ThemeProfile) {
        viewModelScope.launch {
            prefsManager.saveThemeProfile(profile)
        }
    }

    fun setUiMod(mod: UiMod) {
        val current = uiState.value.prefs.themeProfile
        val updated = when (mod) {
            UiMod.NEON -> current.copy(uiMod = mod, isLightMode = false, customBaseEnabled = false)
            UiMod.NIGHT -> current.copy(uiMod = mod, isLightMode = false, customAccentEnabled = false, customBaseEnabled = false)
            UiMod.MATERIAL_YOU -> current.copy(uiMod = mod, customBaseEnabled = false)
            UiMod.GLASS -> current.copy(uiMod = mod)
        }
        viewModelScope.launch {
            prefsManager.saveThemeProfile(updated)
            _messages.emit("Mod activo: ${mod.label}")
        }
    }

    fun setLightMode(enabled: Boolean) {
        val current = uiState.value.prefs.themeProfile
        viewModelScope.launch {
            prefsManager.saveThemeProfile(current.copy(isLightMode = enabled))
        }
    }

    fun resetThemeProfile() {
        viewModelScope.launch {
            prefsManager.resetThemeProfile()
            _messages.emit("Personalización restablecida por defecto")
        }
    }

    fun setWallpaperFromUri(uri: Uri) {
        viewModelScope.launch {
            _isImporting.value = true
            val path = repository.saveCustomImageFromUri(
                uri = uri,
                keyPrefix = "wallpaper",
                maxDimPx = 1280,
                jpegQuality = 85
            )
            _isImporting.value = false
            if (path != null) {
                val current = uiState.value.prefs.themeProfile
                prefsManager.saveThemeProfile(current.copy(wallpaperPath = path))
                _messages.emit("Fondo de pantalla actualizado")
            } else {
                _messages.emit("No se pudo cargar la imagen seleccionada")
            }
        }
    }

    fun clearWallpaper() {
        viewModelScope.launch {
            val current = uiState.value.prefs.themeProfile
            prefsManager.saveThemeProfile(current.copy(wallpaperPath = null))
            _messages.emit("Fondo de pantalla quitado")
        }
    }

    fun exportThemeProfileJson(): String =
        ThemeProfileBackup.toJson(uiState.value.prefs.themeProfile)

    fun importThemeProfileJson(rawJson: String) {
        viewModelScope.launch {
            runCatching {
                val currentWall = uiState.value.prefs.themeProfile.wallpaperPath
                val imported = ThemeProfileBackup.fromJson(rawJson, currentWallpaperPath = currentWall)
                prefsManager.saveThemeProfile(imported)
                _messages.emit("Perfil de tema «${imported.uiMod.label}» aplicado")
            }.onFailure {
                _messages.emit("El JSON de tema no es válido")
            }
        }
    }

    // --- Custom Covers (Tracks & Playlists) ---
    fun setTrackCoverFromUri(trackId: Long, uri: Uri) {
        viewModelScope.launch {
            _isImporting.value = true
            val path = repository.saveCustomImageFromUri(uri, "track_$trackId", maxDimPx = 720)
            _isImporting.value = false
            if (path != null) {
                repository.updateTrackCover(trackId, path)
                _trackForCoverSheet.value = _trackForCoverSheet.value?.takeIf { it.id != trackId }
                _messages.emit("Portada personalizada guardada")
            } else {
                _messages.emit("No se pudo guardar la portada")
            }
        }
    }

    fun extractTrackFrameCover(track: MediaItemEntity) {
        viewModelScope.launch {
            _isImporting.value = true
            val posHint = playbackState.value.takeIf { it.currentTrack?.id == track.id && it.positionMs > 1500L }?.positionMs
            val path = repository.extractAndSaveTrackFrame(track, posHint)
            _isImporting.value = false
            if (path != null) {
                _trackForCoverSheet.value = null
                _messages.emit("Frame extraído como portada")
            } else {
                _messages.emit("No se pudo extraer un frame de este archivo")
            }
        }
    }

    fun clearTrackCover(trackId: Long) {
        viewModelScope.launch {
            repository.clearTrackCover(trackId)
            _trackForCoverSheet.value = null
            _messages.emit("Portada personalizada quitada")
        }
    }

    fun setPendingNewPlaylistCoverFromUri(uri: Uri) {
        viewModelScope.launch {
            val path = repository.saveCustomImageFromUri(uri, "pl_new", maxDimPx = 720)
            if (path != null) {
                _pendingNewPlaylistCoverPath.value = path
            } else {
                _messages.emit("No se pudo cargar la portada")
            }
        }
    }

    fun setPlaylistCoverFromUri(playlistId: Long, uri: Uri) {
        viewModelScope.launch {
            val path = repository.saveCustomImageFromUri(uri, "pl_$playlistId", maxDimPx = 720)
            if (path != null) {
                repository.updatePlaylistCover(playlistId, path)
                _playlistForEdit.value = _playlistForEdit.value?.let { cur ->
                    if (cur.entity.id == playlistId) cur.copy(entity = cur.entity.copy(coverPath = path)) else cur
                }
                _messages.emit("Portada de playlist actualizada")
            } else {
                _messages.emit("No se pudo actualizar la portada")
            }
        }
    }

    fun clearPlaylistCover(playlistId: Long) {
        viewModelScope.launch {
            repository.updatePlaylistCover(playlistId, null)
            _playlistForEdit.value = _playlistForEdit.value?.let { cur ->
                if (cur.entity.id == playlistId) cur.copy(entity = cur.entity.copy(coverPath = null)) else cur
            }
            _messages.emit("Portada de playlist quitada")
        }
    }

    fun importFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isImporting.value = true
            val result = repository.importFiles(uris)
            _isImporting.value = false
            val msg = when {
                result.importedCount > 0 ->
                    "${result.importedCount} añadidos" + if (result.updatedThumbCount > 0) " · ${result.updatedThumbCount} actualizados" else ""
                result.updatedThumbCount > 0 ->
                    "${result.updatedThumbCount} metadatos/letras actualizados"
                else ->
                    "Sin archivos nuevos (incompletos o duplicados omitidos)"
            }
            _messages.emit(msg)
        }
    }

    fun importFolder(treeUri: Uri?) {
        if (treeUri == null) return
        viewModelScope.launch {
            _isImporting.value = true
            val result = repository.importFolder(treeUri)
            _isImporting.value = false
            val label = result.folderLabel?.let { " de «$it»" } ?: ""
            val msg = when {
                result.importedCount > 0 -> "${result.importedCount} importados$label (carpeta vinculada)"
                result.updatedThumbCount > 0 -> "Carpeta vinculada · ${result.updatedThumbCount} actualizados"
                else -> "Carpeta vinculada · sin archivos nuevos"
            }
            _messages.emit(msg)
        }
    }

    fun reindexLinkedFolders() {
        viewModelScope.launch {
            if (uiState.value.linkedFolders.isEmpty()) {
                _messages.emit("Vincula primero una carpeta de música o Seal")
                return@launch
            }
            _isImporting.value = true
            val result = repository.reindexAllLinkedFolders()
            _isImporting.value = false
            val msg = when {
                result.importedCount > 0 -> "+${result.importedCount} nuevos detectados en ${result.folderLabel}"
                result.updatedThumbCount > 0 -> "Al día · ${result.updatedThumbCount} miniaturas/letras añadidas"
                else -> "Todo al día (${result.folderLabel})"
            }
            _messages.emit(msg)
        }
    }

    fun deleteLinkedFolder(folderId: Long) {
        viewModelScope.launch {
            repository.deleteLinkedFolder(folderId)
            _messages.emit("Carpeta desvinculada (pistas conservadas)")
        }
    }

    fun importM3uPlaylist(name: String, rawContent: String) {
        viewModelScope.launch {
            val (matched, missing) = repository.importM3uPlaylist(name, rawContent)
            val msg = if (matched > 0) {
                "Playlist .m3u importada: $matched pistas" + if (missing > 0) " ($missing sin localizar)" else ""
            } else {
                "No se encontraron coincidencias locales para el archivo .m3u"
            }
            _messages.emit(msg)
        }
    }

    suspend fun generateBackupJson(): String = backupManager.buildBackupJson(uiState.value.prefs)

    fun restoreBackupJson(rawJson: String) {
        viewModelScope.launch {
            _isImporting.value = true
            runCatching {
                val report = backupManager.restoreBackupJson(rawJson)
                _messages.emit(
                    "Respaldo cargado: ${report.tracksUpdated} progreso · ${report.playlistsRestored} playlists"
                )
            }.onFailure {
                _messages.emit("JSON inválido o dañado")
            }
            _isImporting.value = false
        }
    }

    fun loadDemoAudio() {
        viewModelScope.launch {
            _isImporting.value = true
            val added = repository.loadDemoAudio()
            _isImporting.value = false
            _messages.emit(
                if (added > 0) "$added pistas demo WAV generadas localmente"
                else "Las pistas demo locales ya están cargadas"
            )
        }
    }

    fun clearDemoAudio() {
        viewModelScope.launch {
            repository.clearDemoAudio()
            _messages.emit("Demos locales eliminadas")
        }
    }

    fun playTrack(
        track: MediaItemEntity,
        queue: List<MediaItemEntity> = uiState.value.allTracks,
        resumeFromSaved: Boolean = true,
        openExpanded: Boolean = false,
        startAudioOnly: Boolean = false
    ) {
        playerEngine.playTrack(
            track = track,
            newQueue = queue.ifEmpty { listOf(track) },
            resumeFromSaved = resumeFromSaved,
            startAudioOnly = startAudioOnly
        )
        if (openExpanded || (track.isVideo && !startAudioOnly)) {
            _isPlayerExpanded.value = true
        }
    }

    fun watchCurrentTrackVideo() {
        playerEngine.setVideoAudioOnly(false)
        _isPlayerExpanded.value = true
    }

    fun toggleLoopCurrentUntilChange() {
        val next = !playbackState.value.loopCurrentUntilChange
        playerEngine.setLoopCurrentUntilChange(next)
        viewModelScope.launch {
            _messages.emit(
                if (next) "Bucle activo hasta cambiar de canción (cola intacta)"
                else "Bucle de pista desactivado"
            )
        }
    }

    fun toggleFavorite(track: MediaItemEntity) {
        viewModelScope.launch { repository.toggleFavorite(track) }
    }

    fun saveNotes(trackId: Long, notes: String) {
        viewModelScope.launch {
            repository.saveNotes(trackId, notes)
            _messages.emit("Notas guardadas localmente")
        }
    }

    fun saveLrcContent(trackId: Long, lrcContent: String) {
        viewModelScope.launch {
            repository.saveLrcContent(trackId, lrcContent)
            _messages.emit("Letra .lrc sincronizada")
        }
    }

    fun setTrackCategory(track: MediaItemEntity, category: MediaCategory) {
        viewModelScope.launch {
            repository.setTrackCategoryLocked(track.id, category)
            _messages.emit("Movido a ${category.label} (fijo)")
        }
    }

    fun deleteTrack(track: MediaItemEntity) {
        viewModelScope.launch {
            repository.deleteTrack(track.id)
            _messages.emit("Quitado de la biblioteca local")
        }
    }

    fun createPlaylist(name: String, description: String, coverPath: String? = null) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.createPlaylist(name, description, coverPath ?: _pendingNewPlaylistCoverPath.value)
            _pendingNewPlaylistCoverPath.value = null
            _showCreatePlaylistDialog.value = false
            _messages.emit("Playlist «$name» creada")
        }
    }

    fun updatePlaylist(id: Long, name: String, description: String, coverPath: String?) {
        if (id < 0L || name.isBlank()) return
        viewModelScope.launch {
            repository.updatePlaylist(id, name, description, coverPath)
            _playlistForEdit.value = null
            _messages.emit("Playlist «$name» actualizada")
        }
    }

    fun deletePlaylist(playlistId: Long) {
        if (playlistId < 0L) return // Protect dynamic playlists
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
            if (_selectedPlaylistId.value == playlistId) _selectedPlaylistId.value = null
            _messages.emit("Playlist eliminada")
        }
    }

    fun addTrackToPlaylist(playlistId: Long, track: MediaItemEntity) {
        if (playlistId < 0L) return
        viewModelScope.launch {
            repository.addTrackToPlaylist(playlistId, track.id)
            _trackForPlaylistPicker.value = null
            _messages.emit("Añadido a la playlist")
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, trackId: Long) {
        if (playlistId < 0L) return
        viewModelScope.launch { repository.removeTrackFromPlaylist(playlistId, trackId) }
    }

    fun addToQueue(track: MediaItemEntity) {
        if (playbackState.value.currentTrack == null) {
            playTrack(track, listOf(track))
        } else {
            playerEngine.addToQueue(track)
            viewModelScope.launch { _messages.emit("Añadido a la cola") }
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        playerEngine.setSpeed(speed)
        viewModelScope.launch { prefsManager.setPlaybackSpeed(speed) }
    }

    fun setEqPreset(preset: EqPreset) {
        playerEngine.setEqPreset(preset)
        viewModelScope.launch { prefsManager.setEqPreset(preset) }
    }

    fun setCrossfadeSeconds(seconds: Int) {
        playerEngine.setCrossfadeSeconds(seconds)
        viewModelScope.launch { prefsManager.setCrossfadeSeconds(seconds) }
    }

    fun setNormalizeVolume(enabled: Boolean) {
        playerEngine.setNormalizeVolume(enabled)
        viewModelScope.launch { prefsManager.setNormalizeVolume(enabled) }
    }

    fun setMixWithOtherApps(enabled: Boolean) {
        playerEngine.setMixWithOtherApps(enabled)
        viewModelScope.launch {
            prefsManager.setMixWithOtherApps(enabled)
            _messages.emit(
                if (enabled) "Seguirá sonando con juegos y otras apps"
                else "Pausa automática al abrir otro audio activada"
            )
        }
    }

    fun setAutoSyncOnLaunch(enabled: Boolean) {
        viewModelScope.launch { prefsManager.setAutoSyncOnLaunch(enabled) }
    }

    fun toggleShuffle() {
        val next = !playbackState.value.shuffleEnabled
        playerEngine.setShuffle(next)
        viewModelScope.launch { prefsManager.setShuffleEnabled(next) }
    }

    fun cycleRepeatMode() {
        val next = when (playbackState.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        playerEngine.setRepeatMode(next)
        viewModelScope.launch { prefsManager.setRepeatMode(next) }
    }

    fun emitMessage(text: String) {
        viewModelScope.launch { _messages.emit(text) }
    }

    override fun onCleared() {
        playerEngine.releaseUiHooks()
        super.onCleared()
    }

    private data class BaseData(
        val all: List<MediaItemEntity>,
        val fav: List<MediaItemEntity>,
        val vidPod: List<MediaItemEntity>,
        val recent: List<MediaItemEntity>,
        val playlists: List<PlaylistModel>
    )

    private data class NavFilterState(
        val tab: MainTab,
        val homeFilter: HomeFilter,
        val query: String,
        val searchFilter: SearchFilter,
        val libraryFilter: LibraryFilter
    )

    private data class ModalStateA(
        val importing: Boolean,
        val expanded: Boolean,
        val fullscreen: Boolean,
        val selectedPlaylistId: Long?,
        val pickerTrack: MediaItemEntity?
    )

    private data class ModalStateB(
        val usbSheet: Boolean,
        val backupSheet: Boolean,
        val createPl: Boolean,
        val linkedFolders: List<LinkedFolderEntity>,
        val dynamicPlaylists: List<PlaylistModel>
    )

    private data class ModalStateC(
        val themeStudio: Boolean,
        val coverTrack: MediaItemEntity?,
        val editPl: PlaylistModel?,
        val pendingNewPlCover: String?,
        val showAi: Boolean
    )
}
