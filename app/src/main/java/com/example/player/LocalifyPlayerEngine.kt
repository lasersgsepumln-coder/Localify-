package com.example.player

import android.content.ComponentName
import android.content.Context
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.EqPreset
import com.example.data.MediaItemEntity
import com.example.data.RepeatMode
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class PlaybackState(
    val currentTrack: MediaItemEntity? = null,
    val queue: List<MediaItemEntity> = emptyList(),
    val queueIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val speed: Float = 1.0f,
    val eqPreset: EqPreset = EqPreset.FLAT,
    val eqHardwareAvailable: Boolean = true,
    val normalizeVolume: Boolean = false,
    val normalizerAvailable: Boolean = true,
    val crossfadeSeconds: Int = 0,
    val mixWithOtherApps: Boolean = true,
    val isVideoAudioOnly: Boolean = false,
    val hasVideoStream: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val loopCurrentUntilChange: Boolean = false,
    val sleepTimerRemainingSec: Int = 0,
    val isRecovering: Boolean = false,
    val errorMessage: String? = null
)

class LocalifyPlayerEngine(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onSavePosition: (trackId: Long, positionMs: Long) -> Unit,
    private val onTrackStarted: (trackId: Long) -> Unit
) {
    val exoPlayer: ExoPlayer = PlaybackSessionHolder.getOrCreatePlayer(context)

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var equalizer: Equalizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var attachedAudioSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var recoveryJob: Job? = null
    private var fadeInJob: Job? = null
    private var ticksSinceSave = 0
    private var retryAttempts = 0
    private var lastPositionBeforeStall = 0L
    private var stallTicks = 0
    private var crossfadeTriggeredForTrackId: Long = -1L

    private companion object {
        const val MAX_AUTO_RETRIES = 2
        const val STALL_THRESHOLD_TICKS = 14 // ~6.3 seconds stuck buffering
    }

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) {
                retryAttempts = 0
                stallTicks = 0
                _state.update { it.copy(isRecovering = false, errorMessage = null) }
                ensureServiceRunning()
                startProgressLoop()
            } else {
                saveCurrentPositionNow()
                stopProgressLoop()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> {
                    _state.update { it.copy(isBuffering = true) }
                }
                Player.STATE_READY -> {
                    val realDur = exoPlayer.duration.takeIf { it > 0L }
                        ?: _state.value.currentTrack?.durationMs ?: 0L
                    _state.update {
                        it.copy(
                            isBuffering = false,
                            isRecovering = false,
                            durationMs = realDur,
                            errorMessage = null
                        )
                    }
                    ensureAudioEffectsAttached()
                }
                Player.STATE_ENDED -> {
                    _state.update { it.copy(isBuffering = false) }
                    _state.value.currentTrack?.let { onSavePosition(it.id, 0L) }
                    handleTrackEnded()
                }
                Player.STATE_IDLE -> {
                    _state.update { it.copy(isBuffering = false) }
                }
            }
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            ensureAudioEffectsAttached(audioSessionId)
        }

        override fun onTracksChanged(tracks: Tracks) {
            val detectedVideo = runCatching {
                tracks.groups.any { group ->
                    group.type == C.TRACK_TYPE_VIDEO && group.length > 0
                }
            }.getOrDefault(false)
            if (detectedVideo && !_state.value.hasVideoStream) {
                _state.update { it.copy(hasVideoStream = true) }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            // Bug 1 fix: Attempt silent recovery from saved position before surfacing an error
            val current = _state.value.currentTrack ?: return
            if (retryAttempts < MAX_AUTO_RETRIES) {
                val resumePos = runCatching { exoPlayer.currentPosition }.getOrDefault(0L)
                    .takeIf { it > 0L } ?: _state.value.positionMs
                scheduleAutoRecovery(current, resumePos)
            } else {
                _state.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        isRecovering = false,
                        errorMessage = "Microcorte o archivo inaccesible. Toca Reintentar o reindexa la carpeta."
                    )
                }
            }
        }
    }

    init {
        exoPlayer.addListener(listener)
        ensureServiceRunning()
    }

    /**
     * Connects to LocalifyPlaybackService via Media3 SessionToken/MediaController so
     * MediaSessionService promotes itself to foreground safely only when playback starts,
     * eliminating ForegroundServiceDidNotStartInTimeException crashes.
     */
    private fun ensureServiceRunning() {
        if (controllerFuture != null) return
        runCatching {
            val appCtx = context.applicationContext
            val token = SessionToken(appCtx, ComponentName(appCtx, LocalifyPlaybackService::class.java))
            val future = MediaController.Builder(appCtx, token).buildAsync()
            controllerFuture = future
            future.addListener(
                {
                    // Check for async connection failure cleanly without throwing
                    runCatching { future.get() }.onFailure { controllerFuture = null }
                },
                ContextCompat.getMainExecutor(appCtx)
            )
        }.onFailure {
            controllerFuture = null
        }
    }

    private fun buildMediaItem(track: MediaItemEntity): MediaItem {
        val metaBuilder = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album)
        track.coverPath?.let { path ->
            val f = File(path)
            if (f.exists()) {
                metaBuilder.setArtworkUri(Uri.fromFile(f))
            }
        }
        return MediaItem.Builder()
            .setMediaId(track.id.toString())
            .setUri(Uri.parse(track.uriString))
            .setMediaMetadata(metaBuilder.build())
            .build()
    }

    private fun scheduleAutoRecovery(track: MediaItemEntity, resumePosMs: Long) {
        retryAttempts++
        recoveryJob?.cancel()
        _state.update { it.copy(isRecovering = true, errorMessage = null) }
        recoveryJob = scope.launch {
            delay(500L * retryAttempts)
            runCatching {
                exoPlayer.stop()
                exoPlayer.setMediaItem(buildMediaItem(track))
                exoPlayer.prepare()
                if (resumePosMs > 0L) {
                    exoPlayer.seekTo(resumePosMs)
                }
                exoPlayer.playbackParameters = PlaybackParameters(_state.value.speed)
                exoPlayer.volume = 1f
                exoPlayer.playWhenReady = true
            }
        }
    }

    fun retryCurrentTrack() {
        val track = _state.value.currentTrack ?: return
        retryAttempts = 0
        val resumeMs = _state.value.positionMs.coerceAtLeast(track.lastPositionMs)
        scheduleAutoRecovery(track, resumeMs)
    }

    fun restoreLastTrack(track: MediaItemEntity) {
        if (_state.value.currentTrack != null) return
        val resumeMs = if (track.shouldResumeProgress) {
            track.lastPositionMs.coerceIn(0L, (track.durationMs - 1500L).coerceAtLeast(0L))
        } else {
            0L
        }
        _state.update {
            it.copy(
                currentTrack = track,
                queue = listOf(track),
                queueIndex = 0,
                positionMs = resumeMs,
                durationMs = track.durationMs,
                isPlaying = false,
                hasVideoStream = track.isVideo,
                isVideoAudioOnly = !track.isVideo
            )
        }
        runCatching {
            exoPlayer.setMediaItem(buildMediaItem(track))
            exoPlayer.prepare()
            if (resumeMs > 0L) {
                exoPlayer.seekTo(resumeMs)
            }
            exoPlayer.playbackParameters = PlaybackParameters(_state.value.speed)
            exoPlayer.playWhenReady = false
        }
    }

    fun syncTrackMetadata(updatedTracks: List<MediaItemEntity>) {
        val byId = updatedTracks.associateBy { it.id }
        var shouldStopPlayer = false
        _state.update { st ->
            val updatedCurrent = st.currentTrack?.let { byId[it.id] }
            val updatedQueue = st.queue.mapNotNull { byId[it.id] }
            val newIndex = if (updatedCurrent != null) {
                updatedQueue.indexOfFirst { it.id == updatedCurrent.id }
            } else -1
            if (updatedCurrent == null && st.currentTrack != null) {
                shouldStopPlayer = true
                PlaybackState(
                    speed = st.speed,
                    eqPreset = st.eqPreset,
                    eqHardwareAvailable = st.eqHardwareAvailable,
                    normalizeVolume = st.normalizeVolume,
                    normalizerAvailable = st.normalizerAvailable,
                    crossfadeSeconds = st.crossfadeSeconds,
                    mixWithOtherApps = st.mixWithOtherApps,
                    shuffleEnabled = st.shuffleEnabled,
                    repeatMode = st.repeatMode
                )
            } else {
                st.copy(
                    currentTrack = updatedCurrent,
                    queue = updatedQueue,
                    queueIndex = newIndex
                )
            }
        }
        if (shouldStopPlayer) {
            runCatching { exoPlayer.stop() }
        }
    }

    fun playTrack(
        track: MediaItemEntity,
        newQueue: List<MediaItemEntity> = _state.value.queue.ifEmpty { listOf(track) },
        resumeFromSaved: Boolean = true,
        startAudioOnly: Boolean = false,
        applyFadeIn: Boolean = false
    ) {
        saveCurrentPositionNow()
        retryAttempts = 0
        stallTicks = 0
        crossfadeTriggeredForTrackId = -1L
        recoveryJob?.cancel()
        fadeInJob?.cancel()

        val effectiveQueue = if (newQueue.any { it.id == track.id }) newQueue else listOf(track) + newQueue
        val idx = effectiveQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        // Part 2.C.5: Resume progress automatically for podcasts, videos, or >=10 min files
        val startPos = if (
            resumeFromSaved &&
            track.shouldResumeProgress &&
            track.lastPositionMs > 2000L &&
            track.lastPositionMs < (track.durationMs - 2500L)
        ) {
            track.lastPositionMs
        } else {
            0L
        }

        val prevTrackId = _state.value.currentTrack?.id
        val isSwitchingSong = prevTrackId != null && prevTrackId != track.id
        // Loop-until-change stays active ONLY while repeating the same song; switching cancels it cleanly
        val keepLoopCurrent = _state.value.loopCurrentUntilChange && !isSwitchingSong

        _state.update {
            it.copy(
                currentTrack = track,
                queue = effectiveQueue,
                queueIndex = idx,
                positionMs = startPos,
                durationMs = track.durationMs,
                hasVideoStream = track.isVideo,
                isVideoAudioOnly = startAudioOnly,
                loopCurrentUntilChange = keepLoopCurrent,
                isRecovering = false,
                errorMessage = null
            )
        }

        runCatching {
            ensureServiceRunning()
            exoPlayer.stop()
            exoPlayer.setMediaItem(buildMediaItem(track))
            exoPlayer.prepare()
            if (startPos > 0L) {
                exoPlayer.seekTo(startPos)
            }
            exoPlayer.playbackParameters = PlaybackParameters(_state.value.speed)
            val cfSec = _state.value.crossfadeSeconds
            if (applyFadeIn && cfSec > 0) {
                exoPlayer.volume = 0.08f
                runVolumeFadeIn(cfSec)
            } else {
                exoPlayer.volume = 1f
            }
            exoPlayer.playWhenReady = true
            onTrackStarted(track.id)
        }.onFailure {
            _state.update {
                it.copy(
                    isPlaying = false,
                    errorMessage = "No se pudo abrir el archivo local. Vuelve a importarlo."
                )
            }
        }
    }

    private fun runVolumeFadeIn(crossfadeSeconds: Int) {
        fadeInJob?.cancel()
        fadeInJob = scope.launch {
            val steps = 16
            val totalMs = (crossfadeSeconds * 1000L).coerceIn(800L, 6000L)
            val stepDelay = totalMs / steps
            for (i in 1..steps) {
                exoPlayer.volume = (i.toFloat() / steps.toFloat()).coerceIn(0.05f, 1f)
                delay(stepDelay)
            }
            exoPlayer.volume = 1f
        }
    }

    fun togglePlayPause() {
        val current = _state.value.currentTrack ?: return
        val pState = runCatching { exoPlayer.playbackState }.getOrDefault(Player.STATE_IDLE)
        if (pState == Player.STATE_IDLE || pState == Player.STATE_ENDED) {
            playTrack(current, _state.value.queue, resumeFromSaved = false, startAudioOnly = _state.value.isVideoAudioOnly)
            return
        }
        val playingNow = runCatching { exoPlayer.isPlaying }.getOrDefault(false)
        if (playingNow) {
            runCatching { exoPlayer.pause() }
        } else {
            ensureServiceRunning()
            runCatching { exoPlayer.play() }
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(0L))
        runCatching { exoPlayer.seekTo(clamped) }
        _state.update { it.copy(positionMs = clamped) }
        _state.value.currentTrack?.let { onSavePosition(it.id, clamped) }
    }

    fun seekBy(deltaMs: Long) {
        val target = (_state.value.positionMs + deltaMs).coerceIn(0L, _state.value.durationMs.coerceAtLeast(0L))
        seekTo(target)
    }

    fun skipNext(applyFadeIn: Boolean = false) {
        val st = _state.value
        if (st.queue.isEmpty()) return
        val nextIdx = if (st.shuffleEnabled && st.queue.size > 1) {
            val candidates = st.queue.indices.filter { it != st.queueIndex }
            candidates.random()
        } else if (st.queueIndex + 1 < st.queue.size) {
            st.queueIndex + 1
        } else if (st.repeatMode == RepeatMode.ALL) {
            0
        } else {
            return
        }
        val nextTrack = st.queue[nextIdx]
        _state.update { it.copy(loopCurrentUntilChange = false) }
        playTrack(
            track = nextTrack,
            newQueue = st.queue,
            resumeFromSaved = false,
            startAudioOnly = st.isVideoAudioOnly,
            applyFadeIn = applyFadeIn
        )
    }

    fun skipPrevious() {
        val st = _state.value
        if (st.positionMs > 4000L) {
            seekTo(0L)
            return
        }
        if (st.queue.isEmpty()) return
        val prevIdx = if (st.queueIndex - 1 >= 0) {
            st.queueIndex - 1
        } else if (st.repeatMode == RepeatMode.ALL) {
            st.queue.lastIndex
        } else {
            0
        }
        val prevTrack = st.queue[prevIdx]
        _state.update { it.copy(loopCurrentUntilChange = false) }
        playTrack(prevTrack, st.queue, resumeFromSaved = false, startAudioOnly = st.isVideoAudioOnly)
    }

    private fun handleTrackEnded() {
        val st = _state.value
        when {
            (st.loopCurrentUntilChange || st.repeatMode == RepeatMode.ONE) && st.currentTrack != null -> {
                playTrack(st.currentTrack, st.queue, resumeFromSaved = false, startAudioOnly = st.isVideoAudioOnly)
            }
            st.shuffleEnabled && st.queue.size > 1 -> skipNext(applyFadeIn = st.crossfadeSeconds > 0)
            st.queueIndex + 1 < st.queue.size -> skipNext(applyFadeIn = st.crossfadeSeconds > 0)
            st.repeatMode == RepeatMode.ALL && st.queue.isNotEmpty() -> {
                playTrack(
                    st.queue.first(),
                    st.queue,
                    resumeFromSaved = false,
                    startAudioOnly = st.isVideoAudioOnly,
                    applyFadeIn = st.crossfadeSeconds > 0
                )
            }
            else -> {
                runCatching { exoPlayer.volume = 1f }
                _state.update { it.copy(isPlaying = false, positionMs = 0L) }
            }
        }
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.8f, 2.0f)
        runCatching { exoPlayer.playbackParameters = PlaybackParameters(clamped) }
        _state.update { it.copy(speed = clamped) }
    }

    fun setCrossfadeSeconds(seconds: Int) {
        _state.update { it.copy(crossfadeSeconds = seconds.coerceIn(0, 10)) }
    }

    fun setNormalizeVolume(enabled: Boolean) {
        _state.update { it.copy(normalizeVolume = enabled) }
        applyLoudnessEnhancer(enabled)
    }

    fun setMixWithOtherApps(enabled: Boolean) {
        _state.update { it.copy(mixWithOtherApps = enabled) }
        runCatching {
            exoPlayer.setAudioAttributes(
                PlaybackSessionHolder.defaultAudioAttributes,
                !enabled
            )
            // Restore full volume immediately if focus ducking had lowered it
            if (enabled) exoPlayer.volume = 1f
        }
    }

    fun setShuffle(enabled: Boolean) {
        _state.update { it.copy(shuffleEnabled = enabled) }
    }

    fun setRepeatMode(mode: RepeatMode) {
        _state.update { it.copy(repeatMode = mode) }
    }

    fun setLoopCurrentUntilChange(enabled: Boolean) {
        _state.update { it.copy(loopCurrentUntilChange = enabled) }
    }

    fun setVideoAudioOnly(audioOnly: Boolean) {
        _state.update { it.copy(isVideoAudioOnly = audioOnly) }
    }

    fun addToQueue(track: MediaItemEntity) {
        _state.update { st ->
            if (st.currentTrack == null) st else st.copy(queue = st.queue + track)
        }
    }

    fun removeFromQueue(index: Int) {
        _state.update { st ->
            if (index !in st.queue.indices || index == st.queueIndex) return@update st
            val updated = st.queue.toMutableList().apply { removeAt(index) }
            val newCurrentIdx = if (index < st.queueIndex) st.queueIndex - 1 else st.queueIndex
            st.copy(queue = updated, queueIndex = newCurrentIdx)
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        _state.update { st ->
            if (fromIndex !in st.queue.indices || toIndex !in st.queue.indices || fromIndex == toIndex) {
                return@update st
            }
            val list = st.queue.toMutableList()
            val item = list.removeAt(fromIndex)
            list.add(toIndex, item)
            val newCurrentIdx = list.indexOfFirst { it.id == st.currentTrack?.id }
            st.copy(queue = list, queueIndex = newCurrentIdx)
        }
    }

    fun setEqPreset(preset: EqPreset) {
        _state.update { it.copy(eqPreset = preset) }
        applyEqualizerBands(preset)
    }

    fun setSleepTimerMinutes(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            _state.update { it.copy(sleepTimerRemainingSec = 0) }
            return
        }
        val totalSeconds = minutes * 60
        _state.update { it.copy(sleepTimerRemainingSec = totalSeconds) }
        sleepTimerJob = scope.launch {
            var remaining = totalSeconds
            while (remaining > 0 && isActive) {
                delay(1000L)
                remaining--
                _state.update { it.copy(sleepTimerRemainingSec = remaining) }
            }
            if (remaining <= 0) {
                exoPlayer.pause()
                saveCurrentPositionNow()
            }
        }
    }

    private fun ensureAudioEffectsAttached(sessionIdOverride: Int = exoPlayer.audioSessionId) {
        val sessionId = sessionIdOverride
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId == 0) return
        if (attachedAudioSessionId != sessionId) {
            runCatching { equalizer?.release() }
            runCatching { loudnessEnhancer?.release() }
            equalizer = null
            loudnessEnhancer = null
            attachedAudioSessionId = sessionId
        }
        if (equalizer == null) {
            try {
                equalizer = Equalizer(0, sessionId).apply { enabled = true }
                _state.update { it.copy(eqHardwareAvailable = true) }
            } catch (_: Exception) {
                _state.update { it.copy(eqHardwareAvailable = false) }
            }
        }
        if (loudnessEnhancer == null) {
            try {
                loudnessEnhancer = LoudnessEnhancer(sessionId)
                _state.update { it.copy(normalizerAvailable = true) }
            } catch (_: Exception) {
                _state.update { it.copy(normalizerAvailable = false) }
            }
        }
        applyEqualizerBands(_state.value.eqPreset)
        applyLoudnessEnhancer(_state.value.normalizeVolume)
    }

    private fun applyEqualizerBands(preset: EqPreset) {
        val eq = equalizer ?: return
        runCatching {
            val bands = eq.numberOfBands.toInt()
            val range = eq.bandLevelRange
            val minMb = range[0].toInt()
            val maxMb = range[1].toInt()
            val offsets = preset.bandOffsetsMb
            for (b in 0 until bands) {
                val mappedIdx = ((b.toFloat() / bands.coerceAtLeast(1)) * offsets.size)
                    .toInt()
                    .coerceIn(0, offsets.lastIndex)
                val target = offsets[mappedIdx].toInt().coerceIn(minMb, maxMb).toShort()
                eq.setBandLevel(b.toShort(), target)
            }
        }
    }

    private fun applyLoudnessEnhancer(enabled: Boolean) {
        val le = loudnessEnhancer ?: return
        runCatching {
            le.enabled = enabled
            // Gentle +3.2 dB leveling gain for quieter Seal/NewPipe downloads
            le.setTargetGain(if (enabled) 320 else 0)
        }
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val pos = runCatching { exoPlayer.currentPosition.coerceAtLeast(0L) }
                    .getOrDefault(_state.value.positionMs)
                val dur = runCatching { exoPlayer.duration.takeIf { it > 0L } }.getOrNull()
                    ?: _state.value.durationMs
                val st = _state.value
                _state.update { it.copy(positionMs = pos, durationMs = dur) }

                // Bug 1 fix: stall detection & silent recovery if playback hangs buffering
                val pState = runCatching { exoPlayer.playbackState }.getOrDefault(Player.STATE_IDLE)
                if (pState == Player.STATE_BUFFERING && pos == lastPositionBeforeStall) {
                    stallTicks++
                    if (stallTicks >= STALL_THRESHOLD_TICKS && retryAttempts < MAX_AUTO_RETRIES) {
                        stallTicks = 0
                        st.currentTrack?.let { scheduleAutoRecovery(it, pos) }
                    }
                } else {
                    stallTicks = 0
                    lastPositionBeforeStall = pos
                }

                // Part 2.C.6: Smooth Crossfade near track end (0–10s configurable)
                // Skipped for videos (including music videos) and when loopCurrentUntilChange is ON
                val cfMs = st.crossfadeSeconds * 1000L
                val curTrack = st.currentTrack
                val hasNext = st.queue.size > 1 && (st.queueIndex + 1 < st.queue.size || st.repeatMode == RepeatMode.ALL || st.shuffleEnabled)
                if (
                    cfMs > 0L &&
                    hasNext &&
                    curTrack != null &&
                    !curTrack.isVideo &&
                    !st.hasVideoStream &&
                    !st.loopCurrentUntilChange &&
                    dur > cfMs + 4000L &&
                    st.repeatMode != RepeatMode.ONE
                ) {
                    val remainingMs = (dur - pos).coerceAtLeast(0L)
                    if (remainingMs <= cfMs) {
                        val vol = (remainingMs.toFloat() / cfMs.toFloat()).coerceIn(0.06f, 1f)
                        runCatching { exoPlayer.volume = vol }
                        if (remainingMs <= 450L && crossfadeTriggeredForTrackId != curTrack.id) {
                            crossfadeTriggeredForTrackId = curTrack.id
                            onSavePosition(curTrack.id, 0L)
                            skipNext(applyFadeIn = true)
                        }
                    } else if (fadeInJob?.isActive != true) {
                        runCatching {
                            if (exoPlayer.volume < 0.99f) exoPlayer.volume = 1f
                        }
                    }
                }

                ticksSinceSave++
                if (ticksSinceSave >= 5) {
                    ticksSinceSave = 0
                    curTrack?.let { onSavePosition(it.id, pos) }
                }
                delay(450L)
            }
        }
    }

    private fun stopProgressLoop() {
        progressJob?.cancel()
    }

    private fun saveCurrentPositionNow() {
        val track = _state.value.currentTrack ?: return
        val pos = runCatching { exoPlayer.currentPosition }.getOrDefault(_state.value.positionMs)
        onSavePosition(track.id, pos.coerceAtLeast(0L))
    }

    fun releaseUiHooks() {
        saveCurrentPositionNow()
        progressJob?.cancel()
        sleepTimerJob?.cancel()
        recoveryJob?.cancel()
        fadeInJob?.cancel()
        runCatching { exoPlayer.removeListener(listener) }
        runCatching {
            controllerFuture?.let { MediaController.releaseFuture(it) }
        }
        controllerFuture = null
    }
}
