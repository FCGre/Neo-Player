package com.example.viewmodel

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.R
import com.example.audio.AudioEngineBus
import com.example.audio.CyberPlaybackService
import com.example.audio.OutputDeviceProfiler
import com.example.audio.RealTimeFft
import com.example.data.KuroDeckPreferences
import com.example.data.LocalLibraryScanner
import com.example.data.LrcLyricsParser
import com.example.data.MediaStoreAudioLoader
import com.example.data.RealWaveformExtractor
import com.example.model.AudioOutputRoute
import com.example.model.AudioTelemetry
import com.example.model.AudioTrack
import com.example.model.AutoEqProfile
import com.example.model.DspConfig
import com.example.model.EqPreset
import com.example.model.LyricLine
import com.example.model.NeoThemeMode
import com.example.model.ParametricBand
import com.example.model.TrackBookmark
import com.example.model.TrackPlayStat
import com.example.model.TrackTagOverride
import com.example.model.UserPlaylist
import com.example.ui.theme.DynamicPaletteExtractor
import com.example.ui.theme.ExtractedNeonColors
import com.example.widget.NeoPlayerWidgetProvider
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Immutable UI state with precomputed [currentTrack] and [queueTracks] so Compose
 * reads are strictly O(1) with zero HashMap or List allocations during recomposition.
 */
@Immutable
data class KuroDeckUiState(
    val tracks: List<AudioTrack> = emptyList(),
    val queueTrackIds: List<String> = emptyList(),
    val queueTracks: List<AudioTrack> = emptyList(),
    val playlists: List<UserPlaylist> = emptyList(),
    val currentTrackId: String? = null,
    val currentTrack: AudioTrack? = null,
    val trackChangeDirection: Int = 1,
    val isPlaying: Boolean = false,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_ALL,
    val isScanning: Boolean = false,
    val hasStoragePermission: Boolean = false,
    val statusBanner: String? = null,
    val themeMode: NeoThemeMode = NeoThemeMode.REPLACED_EMBER,
    val dynamicPalette: ExtractedNeonColors? = null,
    val activeOutputRoute: AudioOutputRoute = AudioOutputRoute.SPEAKER,
    val activeLyrics: List<LyricLine> = emptyList(),
    val hapticsEnabled: Boolean = true,
    val hapticStrength: com.example.ui.components.HapticStrength = com.example.ui.components.HapticStrength.MEDIUM,
    val crtScanlinesEnabled: Boolean = true,
    val keepScreenOn: Boolean = false,
    val pauseOnHeadsetDisconnect: Boolean = true,
    val autoResumeOnHeadsetConnect: Boolean = false,
    val resumeLastPosition: Boolean = true,
    val hardwareOffloadEnabled: Boolean = true,
    val lossyHeadroomGuard: Boolean = true,
    val visualizerPeakHold: Boolean = true,
    val visualizerSensitivity: Float = 1.0f,
    val hideShortClips: Boolean = false,
    val seekStepSeconds: Int = 10,
    val loopPointAMs: Long? = null,
    val loopPointBMs: Long? = null,
    val bookmarks: List<TrackBookmark> = emptyList(),
    val playStats: Map<String, TrackPlayStat> = emptyMap(),
    val tagOverrides: Map<String, TrackTagOverride> = emptyMap()
)

@OptIn(ExperimentalCoroutinesApi::class)
class KuroDeckViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = KuroDeckPreferences(application)
    private val deviceProfiler = OutputDeviceProfiler(application)
    private val dspManager = DspProfileManager(prefs, viewModelScope)
    private val sleepTimer = SleepTimerController(viewModelScope)
    private val queueWindow = PlaybackQueueWindowManager()

    private val _uiState = MutableStateFlow(
        KuroDeckUiState(
            isScanning = true,
            hasStoragePermission = checkAudioPermission(application),
            activeOutputRoute = deviceProfiler.currentRoute.value
        )
    )
    val uiState: StateFlow<KuroDeckUiState> = _uiState.asStateFlow()

    // Isolated high-frequency and independent flows (never trigger full-screen state copies)
    private val _playbackPositionMs = MutableStateFlow(0L)
    val playbackPositionMs: StateFlow<Long> = _playbackPositionMs.asStateFlow()

    val sleepTimerRemainingMs: StateFlow<Long?> = sleepTimer.remainingMs
    val sleepTimerTotalMin: StateFlow<Int?> = sleepTimer.selectedMinutes
    val dspConfig: StateFlow<DspConfig> = AudioEngineBus.dspConfig
    val telemetry: StateFlow<AudioTelemetry> = AudioEngineBus.telemetry
    val hardwareProfile: StateFlow<com.example.util.HardwareProfileState> = com.example.util.HardwareProfile.state

    // Event-driven playback signal so the position polling loop fully suspends (0% CPU) when paused
    private val playbackRunningSignal = MutableStateFlow(false)

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private val idleDecayFft = RealTimeFft()
    private var lastPersistedPositionMs: Long = 0L
    private var lastPositionSaveMs: Long = 0L
    private var lastStatsFlushMs: Long = 0L
    private var accumulatedListenMs: Long = 0L
    private var currentTrackPlayCountedId: String? = null
    private var paletteJob: Job? = null
    private var lyricsJob: Job? = null
    private var waveformJob: Job? = null
    private var losslessInspectJob: Job? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            playbackRunningSignal.value = isPlaying
            _uiState.update { it.copy(isPlaying = isPlaying) }
            if (!isPlaying) {
                val pos = mediaController?.currentPosition?.coerceAtLeast(0L) ?: return
                lastPersistedPositionMs = pos
                viewModelScope.launch { prefs.saveLastPositionMs(pos) }
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val id = mediaItem?.mediaId ?: return
            currentTrackPlayCountedId = null
            accumulatedListenMs = 0L
            AudioEngineBus.crossfadeGain = 1.0f
            viewModelScope.launch { prefs.saveLastTrackId(id) }
            val currentState = _uiState.value
            val track = currentState.tracks.firstOrNull { it.id == id }
            if (track != null) {
                AudioEngineBus.publishCodecInfo(
                    codecLabel = track.formatLabel,
                    sampleRateHz = track.sampleRateHz,
                    channels = track.channels,
                    replayGainDb = track.replayGainDb
                )
                refreshActiveTrackAssets(track)
            }
            _uiState.update { state ->
                state.copy(
                    currentTrackId = id,
                    currentTrack = track ?: state.tracks.firstOrNull(),
                    durationMs = mediaController?.duration?.takeIf { it > 0L } ?: (track?.durationMs ?: 0L),
                    loopPointAMs = null,
                    loopPointBMs = null
                )
            }
            queueWindow.maybeSlideWindow(mediaController, _uiState.value.queueTracks, id)
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _uiState.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _uiState.update { it.copy(repeatMode = repeatMode) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val dur = mediaController?.duration?.takeIf { it > 0L }
            if (dur != null && dur != _uiState.value.durationMs) {
                _uiState.update { it.copy(durationMs = dur) }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            _uiState.update {
                it.copy(statusBanner = "UNREADABLE AUDIO FILE // SKIPPING")
            }
        }
    }

    init {
        deviceProfiler.start()
        observeOutputDeviceChanges()
        connectMediaSession()
        bootstrapLibraryAndPreferences()
        startEventDrivenPositionLoop()
    }

    private fun observeOutputDeviceChanges() {
        viewModelScope.launch {
            deviceProfiler.currentRoute.collect { route ->
                _uiState.update { it.copy(activeOutputRoute = route) }
                val banner = dspManager.handleOutputRouteChange(route)
                if (banner != null) {
                    _uiState.update { it.copy(statusBanner = banner) }
                }
            }
        }
    }

    private fun checkAudioPermission(app: Application): Boolean {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(app, perm) == PackageManager.PERMISSION_GRANTED
    }

    private fun connectMediaSession() {
        val context = getApplication<Application>()
        val token = SessionToken(context, ComponentName(context, CyberPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                try {
                    val controller = future.get()
                    mediaController = controller
                    controller.addListener(playerListener)
                    controller.repeatMode = Player.REPEAT_MODE_ALL
                    applyPlaybackParameters(AudioEngineBus.currentConfigSnapshot)

                    val state = _uiState.value
                    if (state.queueTracks.isNotEmpty() && controller.mediaItemCount == 0) {
                        queueWindow.syncWindow(
                            controller = controller,
                            tracks = state.queueTracks,
                            startTrackId = state.currentTrackId,
                            autoPlay = false,
                            startPositionMs = _playbackPositionMs.value
                        )
                    } else if (controller.currentMediaItem != null) {
                        val curId = controller.currentMediaItem?.mediaId
                        val pos = controller.currentPosition.coerceAtLeast(0L)
                        val track = state.tracks.firstOrNull { it.id == curId }
                        _playbackPositionMs.value = pos
                        playbackRunningSignal.value = controller.isPlaying
                        _uiState.update {
                            it.copy(
                                currentTrackId = curId,
                                currentTrack = track ?: it.tracks.firstOrNull(),
                                isPlaying = controller.isPlaying,
                                durationMs = controller.duration.coerceAtLeast(0L),
                                shuffleEnabled = controller.shuffleModeEnabled,
                                repeatMode = controller.repeatMode
                            )
                        }
                        track?.let { refreshActiveTrackAssets(it) }
                    }
                } catch (_: Exception) {
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    private fun bootstrapLibraryAndPreferences() {
        viewModelScope.launch {
            val context = getApplication<Application>()

            withContext(Dispatchers.IO) {
                runCatching {
                    val legacyDir = File(context.filesDir, "kurodeck_reference_v1")
                    if (legacyDir.exists()) legacyDir.deleteRecursively()
                }
            }

            val savedDsp = prefs.dspConfigFlow.first()
            val savedTheme = prefs.themeModeFlow.first()
            val savedPlaylists = prefs.userPlaylistsFlow.first()
            val savedAppSettings = prefs.appSettingsFlow.first()
            val savedPerfMode = prefs.performanceModeFlow.first()
            val savedBookmarks = prefs.bookmarksFlow.first()
            val savedPlayStats = prefs.playStatsFlow.first()
            val savedTagOverrides = prefs.tagOverridesFlow.first()
            val activeRoute = deviceProfiler.currentRoute.value
            val effectiveDsp = if (savedDsp.autoDeviceProfiles) {
                prefs.loadDeviceProfile(activeRoute, savedDsp) ?: savedDsp
            } else {
                savedDsp
            }

            com.example.util.HardwareProfile.setUserMode(savedPerfMode)
            syncAppSettingsToBus(savedAppSettings)
            AudioEngineBus.setDspConfig(effectiveDsp)
            applyPlaybackParameters(effectiveDsp)
            _uiState.update {
                it.copy(
                    themeMode = savedTheme,
                    playlists = savedPlaylists,
                    hapticsEnabled = savedAppSettings.hapticStrength != com.example.ui.components.HapticStrength.OFF,
                    hapticStrength = savedAppSettings.hapticStrength,
                    crtScanlinesEnabled = savedAppSettings.crtScanlinesEnabled,
                    keepScreenOn = savedAppSettings.keepScreenOn,
                    pauseOnHeadsetDisconnect = savedAppSettings.pauseOnHeadsetDisconnect,
                    autoResumeOnHeadsetConnect = savedAppSettings.autoResumeOnHeadsetConnect,
                    resumeLastPosition = savedAppSettings.resumeLastPosition,
                    hardwareOffloadEnabled = savedAppSettings.hardwareOffloadEnabled,
                    lossyHeadroomGuard = savedAppSettings.lossyHeadroomGuard,
                    visualizerPeakHold = savedAppSettings.visualizerPeakHold,
                    visualizerSensitivity = savedAppSettings.visualizerSensitivity,
                    hideShortClips = savedAppSettings.hideShortClips,
                    seekStepSeconds = savedAppSettings.seekStepSeconds,
                    bookmarks = savedBookmarks,
                    playStats = savedPlayStats,
                    tagOverrides = savedTagOverrides
                )
            }

            // Cold-start fast path: hydrate Deck & Vault instantly from binary disk index (<40ms)
            if (checkAudioPermission(context)) {
                val cachedTracks = withContext(Dispatchers.IO) {
                    com.example.data.TrackIndexCache.loadCachedTracks(context)
                }
                if (cachedTracks.isNotEmpty() && _uiState.value.tracks.isEmpty()) {
                    val savedFavs = prefs.favoriteIdsFlow.first()
                    val lastId = prefs.lastTrackIdFlow.first()
                    val lastPos = prefs.lastPositionMsFlow.first()
                    val filteredCache = if (savedAppSettings.hideShortClips) {
                        cachedTracks.filter { it.durationMs >= 30_000L }
                    } else {
                        cachedTracks
                    }
                    val patched = filteredCache.map { t ->
                        val ov = savedTagOverrides[t.id]
                        t.copy(
                            isFavorite = t.id in savedFavs,
                            title = ov?.title?.takeIf { s -> s.isNotBlank() } ?: t.title,
                            artist = ov?.artist?.takeIf { s -> s.isNotBlank() } ?: t.artist,
                            album = ov?.album?.takeIf { s -> s.isNotBlank() } ?: t.album,
                            artworkUri = ov?.customArtworkUri ?: t.artworkUri
                        )
                    }
                    val active = patched.firstOrNull { it.id == lastId } ?: patched.firstOrNull()
                    val pos = if (savedAppSettings.resumeLastPosition && active != null && active.id == lastId) {
                        lastPos.coerceIn(0L, (active.durationMs - 1500L).coerceAtLeast(0L))
                    } else 0L
                    _playbackPositionMs.value = pos
                    _uiState.update {
                        it.copy(
                            tracks = patched,
                            queueTrackIds = patched.map { tr -> tr.id },
                            queueTracks = patched,
                            currentTrackId = active?.id,
                            currentTrack = active,
                            durationMs = active?.durationMs ?: 0L
                        )
                    }
                }
            }

            refreshDeviceLibrary()
        }
    }

    fun setPerformanceMode(mode: com.example.util.PerformanceMode) {
        com.example.util.HardwareProfile.setUserMode(mode)
        _uiState.update { it.copy(statusBanner = "HARDWARE TIER // ${mode.label}") }
        viewModelScope.launch { prefs.savePerformanceMode(mode) }
    }

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    fun clearAppCaches(onComplete: (String) -> Unit = {}) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val summary = withContext(Dispatchers.IO) {
                val artDir = File(ctx.cacheDir, "neo_artwork_cache")
                val beforeBytes = artDir.walkTopDown().filter { it.isFile }.sumOf { it.length() } +
                    File(ctx.cacheDir, "neo_track_index_v1.bin").length() +
                    File(ctx.cacheDir, "neo_flac_meta_v1.bin").length()
                runCatching {
                    val loader = coil.Coil.imageLoader(ctx)
                    loader.memoryCache?.clear()
                    loader.diskCache?.clear()
                }
                com.example.data.TrackIndexCache.clear(ctx)
                com.example.data.FlacMetadataCache.clear(ctx)
                RealWaveformExtractor.trimMemoryCache()
                val freedMb = beforeBytes / (1024.0 * 1024.0)
                if (freedMb >= 0.1) {
                    String.format(java.util.Locale.US, "PURGED %.1f MB CACHE", freedMb)
                } else {
                    "CACHES PURGED"
                }
            }
            _uiState.update { it.copy(statusBanner = summary) }
            onComplete(summary)
        }
    }

    fun resetAllSettings() {
        resetDspFlat()
        setPerformanceMode(com.example.util.PerformanceMode.AUTO)
        setSleepTimerMinutes(null)
        val defaults = com.example.data.AppSettings()
        syncAppSettingsToBus(defaults)
        _uiState.update {
            it.copy(
                hapticsEnabled = true,
                hapticStrength = defaults.hapticStrength,
                crtScanlinesEnabled = defaults.crtScanlinesEnabled,
                keepScreenOn = defaults.keepScreenOn,
                pauseOnHeadsetDisconnect = defaults.pauseOnHeadsetDisconnect,
                autoResumeOnHeadsetConnect = defaults.autoResumeOnHeadsetConnect,
                resumeLastPosition = defaults.resumeLastPosition,
                hardwareOffloadEnabled = defaults.hardwareOffloadEnabled,
                lossyHeadroomGuard = defaults.lossyHeadroomGuard,
                visualizerPeakHold = defaults.visualizerPeakHold,
                visualizerSensitivity = defaults.visualizerSensitivity,
                hideShortClips = defaults.hideShortClips,
                seekStepSeconds = defaults.seekStepSeconds,
                themeMode = com.example.model.NeoThemeMode.REPLACED_EMBER,
                statusBanner = "ALL SETTINGS RESTORED TO DEFAULT"
            )
        }
        viewModelScope.launch {
            prefs.saveAppSettings(defaults)
            prefs.saveThemeMode(com.example.model.NeoThemeMode.REPLACED_EMBER)
        }
    }

    private fun syncAppSettingsToBus(settings: com.example.data.AppSettings) {
        AudioEngineBus.hapticsEnabled = settings.hapticStrength != com.example.ui.components.HapticStrength.OFF
        AudioEngineBus.hapticStrength = settings.hapticStrength
        AudioEngineBus.pauseOnHeadsetDisconnect = settings.pauseOnHeadsetDisconnect
        AudioEngineBus.autoResumeOnHeadsetConnect = settings.autoResumeOnHeadsetConnect
        AudioEngineBus.hardwareOffloadEnabled = settings.hardwareOffloadEnabled
        AudioEngineBus.lossyHeadroomGuard = settings.lossyHeadroomGuard
        AudioEngineBus.visualizerPeakHold = settings.visualizerPeakHold
        AudioEngineBus.visualizerSensitivity = settings.visualizerSensitivity
        AudioEngineBus.hideShortClips = settings.hideShortClips
        AudioEngineBus.notifyServiceSettingsChanged()
    }

    private fun currentAppSettings(): com.example.data.AppSettings {
        val s = _uiState.value
        return com.example.data.AppSettings(
            hapticStrength = s.hapticStrength,
            crtScanlinesEnabled = s.crtScanlinesEnabled,
            keepScreenOn = s.keepScreenOn,
            pauseOnHeadsetDisconnect = s.pauseOnHeadsetDisconnect,
            autoResumeOnHeadsetConnect = s.autoResumeOnHeadsetConnect,
            resumeLastPosition = s.resumeLastPosition,
            hardwareOffloadEnabled = s.hardwareOffloadEnabled,
            lossyHeadroomGuard = s.lossyHeadroomGuard,
            visualizerPeakHold = s.visualizerPeakHold,
            visualizerSensitivity = s.visualizerSensitivity,
            hideShortClips = s.hideShortClips,
            seekStepSeconds = s.seekStepSeconds
        )
    }

    private fun updateAppSettings(
        rescanLibraryAfter: Boolean = false,
        transform: (com.example.data.AppSettings) -> com.example.data.AppSettings
    ) {
        val next = transform(currentAppSettings())
        syncAppSettingsToBus(next)
        _uiState.update {
            it.copy(
                hapticsEnabled = next.hapticStrength != com.example.ui.components.HapticStrength.OFF,
                hapticStrength = next.hapticStrength,
                crtScanlinesEnabled = next.crtScanlinesEnabled,
                keepScreenOn = next.keepScreenOn,
                pauseOnHeadsetDisconnect = next.pauseOnHeadsetDisconnect,
                autoResumeOnHeadsetConnect = next.autoResumeOnHeadsetConnect,
                resumeLastPosition = next.resumeLastPosition,
                hardwareOffloadEnabled = next.hardwareOffloadEnabled,
                lossyHeadroomGuard = next.lossyHeadroomGuard,
                visualizerPeakHold = next.visualizerPeakHold,
                visualizerSensitivity = next.visualizerSensitivity,
                hideShortClips = next.hideShortClips,
                seekStepSeconds = next.seekStepSeconds
            )
        }
        viewModelScope.launch { prefs.saveAppSettings(next) }
        if (rescanLibraryAfter) {
            refreshDeviceLibrary()
        }
    }

    fun setHapticStrength(strength: com.example.ui.components.HapticStrength) {
        updateAppSettings { it.copy(hapticStrength = strength) }
    }

    fun toggleCrtScanlines() {
        updateAppSettings { it.copy(crtScanlinesEnabled = !it.crtScanlinesEnabled) }
    }

    fun toggleKeepScreenOn() {
        updateAppSettings { it.copy(keepScreenOn = !it.keepScreenOn) }
    }

    fun togglePauseOnHeadsetDisconnect() {
        updateAppSettings { it.copy(pauseOnHeadsetDisconnect = !it.pauseOnHeadsetDisconnect) }
    }

    fun toggleAutoResumeOnHeadsetConnect() {
        updateAppSettings { it.copy(autoResumeOnHeadsetConnect = !it.autoResumeOnHeadsetConnect) }
    }

    fun toggleResumeLastPosition() {
        updateAppSettings { it.copy(resumeLastPosition = !it.resumeLastPosition) }
    }

    fun toggleHardwareOffload() {
        updateAppSettings { it.copy(hardwareOffloadEnabled = !it.hardwareOffloadEnabled) }
    }

    fun toggleLossyHeadroomGuard() {
        updateAppSettings { it.copy(lossyHeadroomGuard = !it.lossyHeadroomGuard) }
    }

    fun toggleVisualizerPeakHold() {
        updateAppSettings { it.copy(visualizerPeakHold = !it.visualizerPeakHold) }
    }

    fun setVisualizerSensitivity(sensitivity: Float) {
        updateAppSettings { it.copy(visualizerSensitivity = sensitivity.coerceIn(0.6f, 1.5f)) }
    }

    fun toggleHideShortClips() {
        updateAppSettings(rescanLibraryAfter = true) { it.copy(hideShortClips = !it.hideShortClips) }
    }

    fun setSeekStepSeconds(seconds: Int) {
        updateAppSettings { it.copy(seekStepSeconds = seconds.coerceIn(5, 30)) }
    }

    fun onStoragePermissionResult(granted: Boolean) {
        _uiState.update { it.copy(hasStoragePermission = granted) }
        if (granted) {
            refreshDeviceLibrary()
        }
    }

    /**
     * Two-phase instant library loader:
     * 1) Loads full MediaStore index + cached FLAC headers in <100ms for immediate UI readiness.
     * 2) Inspects only newly added/modified FLAC/WAV headers in parallel in the background.
     */
    fun refreshDeviceLibrary() {
        losslessInspectJob?.cancel()
        viewModelScope.launch {
            val context = getApplication<Application>()
            val hasPerm = checkAudioPermission(context)
            _uiState.update {
                it.copy(
                    hasStoragePermission = hasPerm,
                    isScanning = true,
                    statusBanner = if (hasPerm) "SCANNING INTERNAL STORAGE..." else null
                )
            }

            val savedFavorites = prefs.favoriteIdsFlow.first()
            val savedUriStrings = prefs.importedUrisFlow.first()
            val lastSavedTrackId = prefs.lastTrackIdFlow.first()
            val lastSavedPositionMs = prefs.lastPositionMsFlow.first()

            val fastScan = if (hasPerm) {
                MediaStoreAudioLoader.loadDeviceAudioFast(context)
            } else {
                com.example.data.DeviceLibraryScanResult(emptyList(), emptyList())
            }

            val importedUris = savedUriStrings.mapNotNull { runCatching { it.toUri() }.getOrNull() }
            val importedTracks = if (importedUris.isNotEmpty()) {
                LocalLibraryScanner.importAudioUris(context, importedUris)
            } else {
                emptyList()
            }

            val existingCueTracks = _uiState.value.tracks.filter { it.isCueChapter }
            val overrides = _uiState.value.tagOverrides
            val merged = (existingCueTracks + fastScan.tracks + importedTracks)
                .distinctBy { if (it.isCueChapter) it.id else it.uri }
                .map { track ->
                    val ov = overrides[track.id]
                    track.copy(
                        isFavorite = track.id in savedFavorites,
                        title = ov?.title?.takeIf { s -> s.isNotBlank() } ?: track.title,
                        artist = ov?.artist?.takeIf { s -> s.isNotBlank() } ?: track.artist,
                        album = ov?.album?.takeIf { s -> s.isNotBlank() } ?: track.album,
                        artworkUri = ov?.customArtworkUri ?: track.artworkUri
                    )
                }

            val isInitialRestore = _uiState.value.currentTrackId == null
            val preferredId = _uiState.value.currentTrackId ?: lastSavedTrackId
            val activeTrack = merged.firstOrNull { it.id == preferredId }
                ?: merged.firstOrNull()
            val restoredPos = if (isInitialRestore && activeTrack != null && activeTrack.id == lastSavedTrackId) {
                lastSavedPositionMs.coerceIn(0L, (activeTrack.durationMs - 1500L).coerceAtLeast(0L))
            } else {
                _playbackPositionMs.value
            }

            if (activeTrack != null) {
                AudioEngineBus.publishCodecInfo(
                    codecLabel = activeTrack.formatLabel,
                    sampleRateHz = activeTrack.sampleRateHz,
                    channels = activeTrack.channels,
                    replayGainDb = activeTrack.replayGainDb
                )
                refreshActiveTrackAssets(activeTrack)
            }

            val mergedIdSet = merged.mapTo(HashSet(merged.size)) { it.id }
            val validExistingQueue = _uiState.value.queueTrackIds.filter { id -> id in mergedIdSet }
            val nextQueueIds = if (validExistingQueue.isEmpty()) merged.map { it.id } else validExistingQueue
            val resolvedQueue = resolveQueueTracks(merged, nextQueueIds)

            _playbackPositionMs.value = restoredPos
            _uiState.update {
                it.copy(
                    tracks = merged,
                    queueTrackIds = nextQueueIds,
                    queueTracks = resolvedQueue,
                    currentTrackId = activeTrack?.id,
                    currentTrack = activeTrack,
                    durationMs = activeTrack?.durationMs ?: 0L,
                    isScanning = false,
                    statusBanner = when {
                        merged.isNotEmpty() -> "LOADED ${merged.size} INTERNAL TRACKS"
                        hasPerm -> "NO AUDIO FILES FOUND IN STORAGE"
                        else -> "STORAGE PERMISSION REQUIRED"
                    }
                )
            }

            if (mediaController == null || mediaController?.mediaItemCount == 0) {
                NeoPlayerWidgetProvider.updateAllWidgets(
                    context = context,
                    title = activeTrack?.title ?: "ZERO PLAYER",
                    artist = activeTrack?.artist ?: "TAP DECK TO LOAD",
                    spec = activeTrack?.techSpecSummary ?: "FLOAT32 DSP",
                    isPlaying = _uiState.value.isPlaying
                )
            }

            if (resolvedQueue.isNotEmpty()) {
                queueWindow.syncWindow(
                    controller = mediaController,
                    tracks = resolvedQueue,
                    startTrackId = activeTrack?.id,
                    autoPlay = false,
                    startPositionMs = restoredPos
                )
            }

            if (merged.isNotEmpty()) {
                viewModelScope.launch(Dispatchers.IO) {
                    com.example.data.TrackIndexCache.saveCachedTracks(context, merged)
                }
            }

            // Phase 2: Hydrate any uncached FLAC/WAV headers concurrently without blocking startup
            if (fastScan.uncachedLosslessJobs.isNotEmpty()) {
                losslessInspectJob = viewModelScope.launch {
                    val inspected = MediaStoreAudioLoader.inspectUncachedLosslessParallel(
                        context = context,
                        jobs = fastScan.uncachedLosslessJobs
                    )
                    if (inspected.isNotEmpty()) {
                        _uiState.update { state ->
                            val hydratedTracks = MediaStoreAudioLoader.applyLosslessMetadata(state.tracks, inspected)
                            val hydratedQueue = resolveQueueTracks(hydratedTracks, state.queueTrackIds)
                            val hydratedCurrent = hydratedTracks.firstOrNull { it.id == state.currentTrackId }
                                ?: hydratedTracks.firstOrNull()
                            state.copy(
                                tracks = hydratedTracks,
                                queueTracks = hydratedQueue,
                                currentTrack = hydratedCurrent
                            )
                        }
                        viewModelScope.launch(Dispatchers.IO) {
                            com.example.data.TrackIndexCache.saveCachedTracks(context, _uiState.value.tracks)
                        }
                        _uiState.value.currentTrack?.let { cur ->
                            if (cur.id in inspected) {
                                AudioEngineBus.publishCodecInfo(
                                    codecLabel = cur.formatLabel,
                                    sampleRateHz = cur.sampleRateHz,
                                    channels = cur.channels,
                                    replayGainDb = cur.replayGainDb
                                )
                                if (cur.embeddedLyrics != null && _uiState.value.activeLyrics.isEmpty()) {
                                    refreshLyricsOnly(cur)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun refreshActiveTrackAssets(track: AudioTrack) {
        if (_uiState.value.themeMode == NeoThemeMode.DYNAMIC_COVER) {
            paletteJob?.cancel()
            paletteJob = viewModelScope.launch {
                val extracted = DynamicPaletteExtractor.extractFromTrack(
                    context = getApplication(),
                    artworkUri = track.artworkUri,
                    fallbackResId = track.coverResId ?: R.drawable.img_cover_chronos_tape_1797107786283
                )
                if (extracted != null) {
                    _uiState.update { it.copy(dynamicPalette = extracted) }
                }
            }
        }

        refreshLyricsOnly(track)

        // Lazily compute & cache real musical waveform envelope for the active track
        if (RealWaveformExtractor.getCached(track.uri) == null) {
            waveformJob?.cancel()
            waveformJob = viewModelScope.launch {
                val peaks = RealWaveformExtractor.extractOrGet(
                    context = getApplication(),
                    uriString = track.uri,
                    durationMs = track.durationMs
                )
                if (peaks != null) {
                    _uiState.update { state ->
                        val updatedTracks = state.tracks.map { t ->
                            if (t.uri == track.uri) t.copy(waveformPeaks = peaks) else t
                        }
                        val updatedQueue = resolveQueueTracks(updatedTracks, state.queueTrackIds)
                        val updatedCurrent = updatedTracks.firstOrNull { it.id == state.currentTrackId }
                            ?: state.currentTrack
                        state.copy(
                            tracks = updatedTracks,
                            queueTracks = updatedQueue,
                            currentTrack = updatedCurrent
                        )
                    }
                }
            }
        }
    }

    private fun refreshLyricsOnly(track: AudioTrack) {
        lyricsJob?.cancel()
        lyricsJob = viewModelScope.launch {
            val customRaw = prefs.loadCustomLyrics(track.id)
            val rawLyrics = customRaw ?: track.embeddedLyrics
            val parsed = if (!rawLyrics.isNullOrBlank()) {
                withContext(Dispatchers.Default) { LrcLyricsParser.parse(rawLyrics) }
            } else {
                emptyList()
            }
            _uiState.update { it.copy(activeLyrics = parsed) }
        }
    }

    /**
     * Event-driven loop: polls position at 110ms ONLY while actively playing.
     * On pause, decays VU/FFT smoothly to zero and then completely suspends (0% idle CPU).
     */
    private fun startEventDrivenPositionLoop() {
        viewModelScope.launch {
            playbackRunningSignal.collectLatest { playing ->
                if (playing) {
                    lastStatsFlushMs = System.currentTimeMillis()
                    while (isActive) {
                        val controller = mediaController
                        if (controller != null && controller.isPlaying) {
                            val pos = controller.currentPosition.coerceAtLeast(0L)
                            _playbackPositionMs.value = pos
                            val dur = controller.duration.takeIf { it > 0L } ?: _uiState.value.durationMs
                            if (dur > 0L && dur != _uiState.value.durationMs) {
                                _uiState.update { it.copy(durationMs = dur) }
                            }

                            // 1. A-B Loop enforcement
                            val stateSnap = _uiState.value
                            val loopA = stateSnap.loopPointAMs
                            val loopB = stateSnap.loopPointBMs
                            if (loopA != null && loopB != null && loopB > loopA + 300L && pos >= loopB) {
                                controller.seekTo(loopA)
                                _playbackPositionMs.value = loopA
                            }

                            // 2. Smooth Equal-Power Crossfade envelope (0s = pure gapless)
                            val xfadeSec = AudioEngineBus.currentConfigSnapshot.crossfadeSeconds
                            if (xfadeSec > 0 && dur > (xfadeSec * 2500L) && loopB == null) {
                                val fadeMs = xfadeSec * 1000L
                                val remaining = (dur - pos).coerceAtLeast(0L)
                                val fadeInMs = (fadeMs / 2L).coerceIn(500L, 2500L)
                                AudioEngineBus.crossfadeGain = when {
                                    remaining < fadeMs -> (remaining.toFloat() / fadeMs.toFloat()).coerceIn(0.05f, 1f)
                                    pos < fadeInMs -> (pos.toFloat() / fadeInMs.toFloat()).coerceIn(0.15f, 1f)
                                    else -> 1.0f
                                }
                            } else if (AudioEngineBus.crossfadeGain != 1.0f) {
                                AudioEngineBus.crossfadeGain = 1.0f
                            }

                            // 3. Position persistence & Listening Stats tracking
                            val now = System.currentTimeMillis()
                            accumulatedListenMs += 110L
                            val activeId = stateSnap.currentTrackId
                            if (activeId != null && now - lastStatsFlushMs >= 5000L) {
                                val deltaMs = accumulatedListenMs
                                accumulatedListenMs = 0L
                                lastStatsFlushMs = now
                                val shouldCountPlay = currentTrackPlayCountedId != activeId && pos >= 6000L
                                if (shouldCountPlay) {
                                    currentTrackPlayCountedId = activeId
                                }
                                viewModelScope.launch {
                                    prefs.recordTrackPlayStat(activeId, shouldCountPlay, deltaMs)
                                    val updatedStats = prefs.playStatsFlow.first()
                                    _uiState.update { it.copy(playStats = updatedStats) }
                                }
                            }

                            if (now - lastPositionSaveMs >= 4500L && kotlin.math.abs(pos - lastPersistedPositionMs) >= 1500L) {
                                lastPositionSaveMs = now
                                lastPersistedPositionMs = pos
                                prefs.saveLastPositionMs(pos)
                            }
                        }
                        delay(110L)
                    }
                } else {
                    AudioEngineBus.crossfadeGain = 1.0f
                    // Smooth decay to zero, then suspend completely until next Play event
                    while (isActive) {
                        val cur = AudioEngineBus.telemetry.value
                        val stillActive = cur.vuLeft > 0.01f || cur.vuRight > 0.01f ||
                            cur.spectrumBands.any { it > 0.01f }
                        if (!stillActive) break
                        val (bands, peaks, _) = idleDecayFft.decayToIdle()
                        AudioEngineBus.publishIdleDecay(bands, peaks)
                        delay(60L)
                    }
                }
            }
        }
    }

    private fun resolveQueueTracks(
        tracks: List<AudioTrack>,
        queueIds: List<String>
    ): List<AudioTrack> {
        if (queueIds.isEmpty()) return tracks
        val byId = tracks.associateBy { it.id }
        return queueIds.mapNotNull { byId[it] }.ifEmpty { tracks }
    }

    // --- Track Selection & Queue Navigation ---

    fun selectAndPlayTrack(track: AudioTrack) {
        val queue = _uiState.value.queueTracks
        val inQueue = queue.any { it.id == track.id }
        if (!inQueue) {
            playTrackList(_uiState.value.tracks, track)
            return
        }
        playWithinActiveQueue(queue, track)
    }

    fun playTrackList(subset: List<AudioTrack>, startTrack: AudioTrack) {
        if (subset.isEmpty()) return
        val newQueueIds = subset.map { it.id }
        _uiState.update {
            it.copy(
                queueTrackIds = newQueueIds,
                queueTracks = subset
            )
        }
        playWithinActiveQueue(subset, startTrack, forceResync = true)
    }

    private fun playWithinActiveQueue(
        queue: List<AudioTrack>,
        track: AudioTrack,
        forceResync: Boolean = false
    ) {
        val targetFullIdx = queue.indexOfFirst { it.id == track.id }
        if (targetFullIdx < 0) return
        val prevFullIdx = queue.indexOfFirst { it.id == _uiState.value.currentTrackId }
        val direction = if (prevFullIdx < 0 || targetFullIdx >= prevFullIdx) 1 else -1

        AudioEngineBus.sleepFadeGain = 1.0f
        AudioEngineBus.publishCodecInfo(
            codecLabel = track.formatLabel,
            sampleRateHz = track.sampleRateHz,
            channels = track.channels,
            replayGainDb = track.replayGainDb
        )
        refreshActiveTrackAssets(track)
        viewModelScope.launch { prefs.saveLastTrackId(track.id) }

        _playbackPositionMs.value = 0L
        _uiState.update {
            it.copy(
                currentTrackId = track.id,
                currentTrack = track,
                trackChangeDirection = direction,
                durationMs = track.durationMs
            )
        }

        queueWindow.playOrSyncTrack(
            controller = mediaController,
            queue = queue,
            trackId = track.id,
            forceResync = forceResync
        )
    }

    // --- Queue Management (Play Next, Append, Reorder, Remove) ---

    fun playNext(track: AudioTrack) {
        val state = _uiState.value
        val currentQueue = state.queueTrackIds.ifEmpty { state.tracks.map { it.id } }.toMutableList()
        val curId = state.currentTrackId
        if (track.id == curId) {
            _uiState.update { it.copy(statusBanner = "ALREADY ACTIVE ON DECK") }
            return
        }

        currentQueue.remove(track.id)
        val curIdx = currentQueue.indexOf(curId)
        val insertIdx = if (curIdx >= 0) (curIdx + 1).coerceAtMost(currentQueue.size) else 0
        currentQueue.add(insertIdx, track.id)

        _uiState.update {
            it.copy(
                queueTrackIds = currentQueue,
                queueTracks = resolveQueueTracks(it.tracks, currentQueue),
                statusBanner = "QUEUED NEXT // ${track.title.uppercase()}"
            )
        }
        queueWindow.applyPlayNext(mediaController, curId, track)
    }

    fun addToQueue(track: AudioTrack) {
        val state = _uiState.value
        val currentQueue = state.queueTrackIds.ifEmpty { state.tracks.map { it.id } }.toMutableList()
        if (track.id in currentQueue) {
            _uiState.update { it.copy(statusBanner = "ALREADY IN QUEUE") }
            return
        }
        currentQueue.add(track.id)
        _uiState.update {
            it.copy(
                queueTrackIds = currentQueue,
                queueTracks = resolveQueueTracks(it.tracks, currentQueue),
                statusBanner = "ADDED TO QUEUE // ${track.title.uppercase()}"
            )
        }
        queueWindow.applyAppend(mediaController, track)
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val state = _uiState.value
        val currentQueue = state.queueTrackIds.ifEmpty { state.tracks.map { it.id } }.toMutableList()
        if (fromIndex !in currentQueue.indices || toIndex !in currentQueue.indices || fromIndex == toIndex) return
        val movedId = currentQueue.removeAt(fromIndex)
        currentQueue.add(toIndex, movedId)
        _uiState.update {
            it.copy(
                queueTrackIds = currentQueue,
                queueTracks = resolveQueueTracks(it.tracks, currentQueue)
            )
        }
        val neighborAfterId = if (toIndex < currentQueue.lastIndex) currentQueue[toIndex + 1] else null
        queueWindow.applyMove(mediaController, movedId, neighborAfterId)
    }

    fun removeFromQueue(index: Int) {
        val state = _uiState.value
        val currentQueue = state.queueTrackIds.ifEmpty { state.tracks.map { it.id } }.toMutableList()
        if (index !in currentQueue.indices || currentQueue.size <= 1) return
        val removedId = currentQueue.removeAt(index)
        val removedTrack = state.tracks.firstOrNull { it.id == removedId }
        _uiState.update {
            it.copy(
                queueTrackIds = currentQueue,
                queueTracks = resolveQueueTracks(it.tracks, currentQueue),
                statusBanner = "REMOVED FROM QUEUE // ${removedTrack?.title?.uppercase() ?: "TRACK"}"
            )
        }
        queueWindow.applyRemove(mediaController, removedId)
    }

    // --- Custom Playlists CRUD ---

    fun createPlaylist(rawName: String) {
        val clean = rawName.trim()
        if (clean.isEmpty()) return
        val newPlaylist = UserPlaylist(
            id = "pl_${UUID.randomUUID().toString().take(8)}",
            name = clean,
            trackIds = emptyList()
        )
        val updated = (_uiState.value.playlists + newPlaylist).sortedBy { it.name.lowercase() }
        _uiState.update {
            it.copy(
                playlists = updated,
                statusBanner = "PLAYLIST CREATED // ${clean.uppercase()}"
            )
        }
        viewModelScope.launch { prefs.saveUserPlaylists(updated) }
    }

    fun deletePlaylist(playlistId: String) {
        val updated = _uiState.value.playlists.filterNot { it.id == playlistId }
        _uiState.update {
            it.copy(
                playlists = updated,
                statusBanner = "PLAYLIST DELETED"
            )
        }
        viewModelScope.launch { prefs.saveUserPlaylists(updated) }
    }

    fun addTrackToPlaylist(playlistId: String, trackId: String) {
        val updated = _uiState.value.playlists.map { pl ->
            if (pl.id == playlistId && trackId !in pl.trackIds) {
                pl.copy(trackIds = pl.trackIds + trackId)
            } else pl
        }
        val plName = updated.firstOrNull { it.id == playlistId }?.name?.uppercase() ?: "PLAYLIST"
        _uiState.update {
            it.copy(
                playlists = updated,
                statusBanner = "SAVED TO $plName"
            )
        }
        viewModelScope.launch { prefs.saveUserPlaylists(updated) }
    }

    fun removeTrackFromPlaylist(playlistId: String, trackId: String) {
        val updated = _uiState.value.playlists.map { pl ->
            if (pl.id == playlistId) {
                pl.copy(trackIds = pl.trackIds.filterNot { it == trackId })
            } else pl
        }
        _uiState.update { it.copy(playlists = updated) }
        viewModelScope.launch { prefs.saveUserPlaylists(updated) }
    }

    // --- Synced .LRC Lyrics ---

    fun attachLrcFile(trackId: String, uri: Uri) {
        viewModelScope.launch {
            val context = getApplication<Application>()
            val text = withContext(Dispatchers.IO) {
                LocalLibraryScanner.readTextFromUri(context, uri)
            }
            if (text.isNullOrBlank()) {
                _uiState.update { it.copy(statusBanner = "FAILED TO READ .LRC FILE") }
                return@launch
            }
            prefs.saveCustomLyrics(trackId, text)
            val parsed = withContext(Dispatchers.Default) { LrcLyricsParser.parse(text) }
            if (_uiState.value.currentTrackId == trackId) {
                _uiState.update {
                    it.copy(
                        activeLyrics = parsed,
                        statusBanner = "LRC SYNCED // ${parsed.size} LINES LOADED"
                    )
                }
            } else {
                _uiState.update { it.copy(statusBanner = "LRC ATTACHED TO TRACK") }
            }
        }
    }

    // --- Theme Switcher ---

    fun setThemeMode(mode: NeoThemeMode) {
        _uiState.update {
            it.copy(
                themeMode = mode,
                statusBanner = "VISUAL MODE // ${mode.label}"
            )
        }
        viewModelScope.launch { prefs.saveThemeMode(mode) }
        if (mode == NeoThemeMode.DYNAMIC_COVER) {
            _uiState.value.currentTrack?.let { refreshActiveTrackAssets(it) }
        }
    }

    // --- Sleep Timer ---

    fun setSleepTimerMinutes(minutes: Int?) {
        sleepTimer.setMinutes(
            minutes = minutes,
            onPausePlayback = { mediaController?.pause() },
            onStatusMessage = { msg -> _uiState.update { it.copy(statusBanner = msg) } }
        )
    }

    // --- Transport Controls ---

    fun togglePlayPause() {
        val controller = mediaController ?: return
        val queue = _uiState.value.queueTracks
        if (queue.isEmpty()) return
        if (controller.mediaItemCount == 0) {
            queueWindow.syncWindow(controller, queue, _uiState.value.currentTrackId, autoPlay = true)
            return
        }
        if (controller.isPlaying) {
            controller.pause()
        } else {
            AudioEngineBus.sleepFadeGain = 1.0f
            if (controller.playbackState == Player.STATE_IDLE) {
                controller.prepare()
            }
            controller.play()
        }
    }

    fun skipNext() {
        val controller = mediaController ?: return
        if (controller.mediaItemCount == 0) return
        _uiState.update { it.copy(trackChangeDirection = 1) }
        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
        } else {
            controller.seekToDefaultPosition(0)
        }
        controller.play()
    }

    fun skipPrevious() {
        val controller = mediaController ?: return
        if (controller.mediaItemCount == 0) return
        _uiState.update { it.copy(trackChangeDirection = -1) }
        if (controller.currentPosition > 3500L) {
            controller.seekTo(0L)
        } else if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
        } else {
            controller.seekToDefaultPosition(controller.mediaItemCount - 1)
        }
        controller.play()
    }

    fun seekTo(positionMs: Long) {
        val controller = mediaController ?: return
        val clamped = positionMs.coerceAtLeast(0L)
        controller.seekTo(clamped)
        _playbackPositionMs.value = clamped
    }

    fun seekBySeconds(deltaSeconds: Int) {
        val controller = mediaController ?: return
        val duration = controller.duration.takeIf { it > 0L } ?: _uiState.value.durationMs
        val target = (controller.currentPosition + deltaSeconds * 1000L)
            .coerceIn(0L, duration.coerceAtLeast(0L))
        controller.seekTo(target)
        _playbackPositionMs.value = target
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        controller.shuffleModeEnabled = !controller.shuffleModeEnabled
    }

    fun cycleRepeatMode() {
        val controller = mediaController ?: return
        controller.repeatMode = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun toggleFavorite(trackId: String) {
        viewModelScope.launch {
            prefs.toggleFavorite(trackId)
            _uiState.update { state ->
                val updatedTracks = state.tracks.map { t ->
                    if (t.id == trackId) t.copy(isFavorite = !t.isFavorite) else t
                }
                state.copy(
                    tracks = updatedTracks,
                    queueTracks = resolveQueueTracks(updatedTracks, state.queueTrackIds),
                    currentTrack = updatedTracks.firstOrNull { it.id == state.currentTrackId }
                        ?: updatedTracks.firstOrNull()
                )
            }
        }
    }

    // --- Local SAF Import (Audio + CUE Chapters + Sibling LRC) ---

    fun importAudioFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val context = getApplication<Application>()
            _uiState.update { it.copy(isScanning = true, statusBanner = "INSPECTING FLAC / AUDIO HEADERS...") }

            uris.forEach { uri ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }

            val scanned = LocalLibraryScanner.importAudioUris(context, uris)
            if (scanned.isNotEmpty()) {
                prefs.addImportedUris(scanned.map { it.uri })
                val favorites = prefs.favoriteIdsFlow.first()
                val updatedList = (scanned + _uiState.value.tracks)
                    .distinctBy { if (it.isCueChapter) it.id else it.uri }
                    .map { it.copy(isFavorite = it.id in favorites) }

                val firstNew = scanned.first()
                val newQueueIds = updatedList.map { t -> t.id }
                _uiState.update {
                    it.copy(
                        tracks = updatedList,
                        queueTrackIds = newQueueIds,
                        queueTracks = updatedList,
                        isScanning = false,
                        statusBanner = "IMPORTED ${scanned.size} TRACK(S) // READY"
                    )
                }
                selectAndPlayTrack(firstNew)
            } else {
                _uiState.update {
                    it.copy(isScanning = false, statusBanner = "NO COMPATIBLE AUDIO DETECTED")
                }
            }
        }
    }

    fun importAudioFolder(treeUri: Uri) {
        viewModelScope.launch {
            val context = getApplication<Application>()
            _uiState.update { it.copy(isScanning = true, statusBanner = "SCANNING FOLDER (FLAC / CUE / LRC)...") }

            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }

            val scanned = LocalLibraryScanner.scanFolderTree(context, treeUri)
            if (scanned.isNotEmpty()) {
                prefs.addImportedUris(scanned.filterNot { it.isCueChapter }.map { it.uri })
                val favorites = prefs.favoriteIdsFlow.first()
                val updatedList = (scanned + _uiState.value.tracks)
                    .distinctBy { if (it.isCueChapter) it.id else it.uri }
                    .map { it.copy(isFavorite = it.id in favorites) }

                val cueCount = scanned.count { it.isCueChapter }
                val banner = if (cueCount > 0) {
                    "INDEXED ${scanned.size} TRACKS ($cueCount CUE CHAPTERS)"
                } else {
                    "INDEXED ${scanned.size} AUDIO FILES FROM FOLDER"
                }

                val nextCurrentId = _uiState.value.currentTrackId ?: updatedList.firstOrNull()?.id
                _uiState.update {
                    it.copy(
                        tracks = updatedList,
                        queueTrackIds = updatedList.map { t -> t.id },
                        queueTracks = updatedList,
                        currentTrackId = nextCurrentId,
                        currentTrack = updatedList.firstOrNull { t -> t.id == nextCurrentId },
                        isScanning = false,
                        statusBanner = banner
                    )
                }
                if (!_uiState.value.isPlaying) {
                    queueWindow.syncWindow(mediaController, updatedList, nextCurrentId, autoPlay = false)
                }
            } else {
                _uiState.update {
                    it.copy(isScanning = false, statusBanner = "NO AUDIO FILES FOUND IN SELECTED FOLDER")
                }
            }
        }
    }

    fun removeImportedTrack(track: AudioTrack) {
        viewModelScope.launch {
            prefs.removeImportedUri(track.uri)
            val remaining = _uiState.value.tracks.filterNot { it.id == track.id }
            val remainingQueueIds = _uiState.value.queueTrackIds.filterNot { it == track.id }
                .ifEmpty { remaining.map { t -> t.id } }
            val resolvedQueue = resolveQueueTracks(remaining, remainingQueueIds)
            val nextId = if (_uiState.value.currentTrackId == track.id) {
                remaining.firstOrNull()?.id
            } else {
                _uiState.value.currentTrackId
            }
            _uiState.update {
                it.copy(
                    tracks = remaining,
                    queueTrackIds = remainingQueueIds,
                    queueTracks = resolvedQueue,
                    currentTrackId = nextId,
                    currentTrack = remaining.firstOrNull { t -> t.id == nextId },
                    statusBanner = "REMOVED ${track.title.uppercase()}"
                )
            }
            if (resolvedQueue.isNotEmpty()) {
                queueWindow.syncWindow(mediaController, resolvedQueue, nextId, autoPlay = false)
            } else {
                queueWindow.clear(mediaController)
            }
        }
    }

    // --- 32-Bit Float DSP Controls (instant audio update, debounced disk I/O) ---

    fun togglePureDirect() {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) {
            it.copy(pureDirectBypass = !it.pureDirectBypass)
        }
    }

    fun toggleEqEnabled() {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) {
            it.copy(eqEnabled = !it.eqEnabled)
        }
    }

    fun toggleReplayGain() {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) {
            it.copy(replayGainEnabled = !it.replayGainEnabled)
        }
    }

    fun updateReplayGainTarget(db: Float) {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute) {
            it.copy(replayGainTargetDb = db.coerceIn(-20f, -8f))
        }
    }

    fun toggleAutoDeviceProfiles() {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) {
            it.copy(autoDeviceProfiles = !it.autoDeviceProfiles)
        }
    }

    fun selectPreset(preset: EqPreset) {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) {
            it.copy(
                pureDirectBypass = false,
                eqEnabled = true,
                eqPresetId = preset.id,
                bandGainsDb = preset.bandsDb,
                preampDb = preset.preampDb,
                stereoWidth = preset.stereoWidth,
                tapeWarmth = preset.tapeWarmth
            )
        }
    }

    fun updateEqBand(index: Int, gainDb: Float) {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute) { config ->
            val updated = config.bandGainsDb.toMutableList()
            if (index in updated.indices) {
                updated[index] = gainDb.coerceIn(-12f, 12f)
            }
            config.copy(
                eqPresetId = "custom",
                bandGainsDb = updated
            )
        }
    }

    fun updatePreamp(db: Float) {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute) {
            it.copy(preampDb = db.coerceIn(-12f, 6f))
        }
    }

    fun updateStereoWidth(width: Float) {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute) {
            it.copy(stereoWidth = width.coerceIn(0f, 1.8f))
        }
    }

    fun updateTapeWarmth(warmth: Float) {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute) {
            it.copy(tapeWarmth = warmth.coerceIn(0f, 1f))
        }
    }

    fun updateCrossfeed(amount: Float) {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute) {
            it.copy(crossfeedAmount = amount.coerceIn(0f, 1f))
        }
    }

    fun toggleSoftClipLimiter() {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) {
            it.copy(softClipLimiter = !it.softClipLimiter)
        }
    }

    fun toggleChronos() {
        val updated = dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) { current ->
            val nextChronos = !current.chronosActive
            if (nextChronos) {
                current.copy(chronosActive = true, playbackSpeed = 0.65f, playbackPitch = 0.78f)
            } else {
                current.copy(chronosActive = false, playbackSpeed = 1.0f, playbackPitch = 1.0f)
            }
        }
        applyPlaybackParameters(updated)
    }

    fun updateSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 1.75f)
        val updated = dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute) { current ->
            current.copy(playbackSpeed = clamped, chronosActive = clamped < 0.85f)
        }
        applyPlaybackParameters(updated)
    }

    fun updatePitch(pitch: Float) {
        val clamped = pitch.coerceIn(0.5f, 1.5f)
        val updated = dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute) { current ->
            current.copy(playbackPitch = clamped)
        }
        applyPlaybackParameters(updated)
    }

    fun resetDspFlat() {
        val reset = dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) { current ->
            DspConfig(
                pureDirectBypass = false,
                eqEnabled = true,
                eqPresetId = "flat",
                bandGainsDb = DspConfig.FLAT_BANDS,
                preampDb = 0f,
                stereoWidth = 1.0f,
                tapeWarmth = 0f,
                crossfeedAmount = 0f,
                softClipLimiter = true,
                replayGainEnabled = current.replayGainEnabled,
                replayGainTargetDb = current.replayGainTargetDb,
                autoDeviceProfiles = current.autoDeviceProfiles,
                playbackSpeed = 1.0f,
                playbackPitch = 1.0f,
                chronosActive = false,
                channelBalance = 0f,
                monoDownmix = false,
                crossfadeSeconds = current.crossfadeSeconds,
                skipSilenceEnabled = current.skipSilenceEnabled,
                fineVolumeGain = 1.0f,
                parametricEnabled = false,
                autoEqProfileId = "none",
                parametricBands = DspConfig.DEFAULT_PARAMETRIC_BANDS
            )
        }
        applyPlaybackParameters(reset)
    }

    // --- New Audiophile DSP, AutoEQ, Balance, Crossfade, Fine Volume & Haptics Controls ---

    fun updateChannelBalance(balance: Float) {
        val snapped = if (kotlin.math.abs(balance) < 0.04f) 0f else balance.coerceIn(-1f, 1f)
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute) {
            it.copy(channelBalance = snapped)
        }
    }

    fun toggleMonoDownmix() {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) {
            it.copy(monoDownmix = !it.monoDownmix)
        }
    }

    fun updateCrossfadeSeconds(seconds: Int) {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) {
            it.copy(crossfadeSeconds = seconds.coerceIn(0, 10))
        }
    }

    fun toggleSkipSilence() {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) {
            it.copy(skipSilenceEnabled = !it.skipSilenceEnabled)
        }
    }

    fun updateFineVolume(gain: Float) {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute) {
            it.copy(fineVolumeGain = gain.coerceIn(0.05f, 1.0f))
        }
    }

    fun stepFineVolume(delta: Float) {
        val cur = AudioEngineBus.currentConfigSnapshot.fineVolumeGain
        updateFineVolume((cur + delta).coerceIn(0.05f, 1.0f))
    }

    fun toggleParametricEq() {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) {
            it.copy(parametricEnabled = !it.parametricEnabled)
        }
    }

    fun selectAutoEqProfile(profile: AutoEqProfile) {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) { current ->
            val enable = profile.id != "none"
            current.copy(
                pureDirectBypass = false,
                parametricEnabled = enable,
                autoEqProfileId = profile.id,
                parametricBands = profile.bands,
                preampDb = if (enable) profile.preampDb else current.preampDb
            )
        }
        _uiState.update { it.copy(statusBanner = "AUTOEQ // ${profile.name}") }
    }

    fun updateParametricBand(index: Int, updatedBand: ParametricBand) {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute) { current ->
            val list = current.parametricBands.toMutableList()
            if (index in list.indices) {
                list[index] = updatedBand.copy(
                    freqHz = updatedBand.freqHz.coerceIn(20f, 18000f),
                    gainDb = updatedBand.gainDb.coerceIn(-12f, 12f),
                    q = updatedBand.q.coerceIn(0.3f, 8.0f)
                )
            }
            current.copy(
                parametricEnabled = true,
                autoEqProfileId = "custom",
                parametricBands = list
            )
        }
    }

    fun importAutoEqFile(uri: Uri) {
        viewModelScope.launch {
            val context = getApplication<Application>()
            val raw = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
            }
            if (raw.isNullOrBlank()) {
                _uiState.update { it.copy(statusBanner = "AUTOEQ IMPORT FAILED") }
                return@launch
            }
            val (parsedPreamp, parsedBands) = DspConfig.parseAutoEqText(raw)
            dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) { current ->
                current.copy(
                    pureDirectBypass = false,
                    parametricEnabled = true,
                    autoEqProfileId = "imported",
                    parametricBands = parsedBands,
                    preampDb = parsedPreamp ?: current.preampDb
                )
            }
            _uiState.update { it.copy(statusBanner = "AUTOEQ PROFILE IMPORTED (5 BANDS)") }
        }
    }

    fun toggleHaptics() {
        val nextStrength = if (_uiState.value.hapticsEnabled) {
            com.example.ui.components.HapticStrength.OFF
        } else {
            com.example.ui.components.HapticStrength.MEDIUM
        }
        setHapticStrength(nextStrength)
    }

    // --- A-B Loop & Timestamped Bookmarks ---

    fun setLoopPointA() {
        val pos = _playbackPositionMs.value
        _uiState.update { state ->
            val nextB = state.loopPointBMs?.takeIf { it > pos + 300L }
            state.copy(loopPointAMs = pos, loopPointBMs = nextB)
        }
    }

    fun setLoopPointB() {
        val pos = _playbackPositionMs.value
        _uiState.update { state ->
            val currentA = state.loopPointAMs ?: 0L
            if (pos > currentA + 300L) {
                state.copy(loopPointAMs = currentA, loopPointBMs = pos)
            } else {
                state.copy(statusBanner = "SET POINT B AFTER POINT A")
            }
        }
    }

    fun clearAbLoop() {
        _uiState.update { it.copy(loopPointAMs = null, loopPointBMs = null) }
    }

    fun addBookmarkAtCurrentPosition(customLabel: String? = null) {
        val track = _uiState.value.currentTrack ?: return
        val pos = _playbackPositionMs.value
        val existingCount = _uiState.value.bookmarks.count { it.trackId == track.id }
        val label = customLabel?.trim()?.takeIf { it.isNotBlank() } ?: "MARK #${existingCount + 1}"
        val bm = TrackBookmark(
            id = UUID.randomUUID().toString(),
            trackId = track.id,
            positionMs = pos,
            label = label
        )
        val updated = (_uiState.value.bookmarks + bm).sortedBy { it.positionMs }
        _uiState.update { it.copy(bookmarks = updated, statusBanner = "BOOKMARK SAVED // $label") }
        viewModelScope.launch { prefs.saveBookmarks(updated) }
    }

    fun deleteBookmark(bookmarkId: String) {
        val updated = _uiState.value.bookmarks.filterNot { it.id == bookmarkId }
        _uiState.update { it.copy(bookmarks = updated) }
        viewModelScope.launch { prefs.saveBookmarks(updated) }
    }

    // --- Tag & Cover Editor ---

    fun saveTagOverride(
        trackId: String,
        title: String,
        artist: String,
        album: String,
        customArtworkUri: String?
    ) {
        val cleanTitle = title.trim().ifBlank { "UNTITLED" }
        val cleanArtist = artist.trim().ifBlank { "UNKNOWN ARTIST" }
        val cleanAlbum = album.trim().ifBlank { "UNKNOWN ALBUM" }
        val override = TrackTagOverride(
            trackId = trackId,
            title = cleanTitle,
            artist = cleanArtist,
            album = cleanAlbum,
            customArtworkUri = customArtworkUri
        )
        viewModelScope.launch {
            if (!customArtworkUri.isNullOrBlank()) {
                runCatching {
                    getApplication<Application>().contentResolver.takePersistableUriPermission(
                        customArtworkUri.toUri(),
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            prefs.saveTagOverride(override)
            val nextOverrides = _uiState.value.tagOverrides + (trackId to override)
            _uiState.update { state ->
                val updatedTracks = state.tracks.map { t ->
                    if (t.id == trackId) {
                        t.copy(
                            title = cleanTitle,
                            artist = cleanArtist,
                            album = cleanAlbum,
                            artworkUri = customArtworkUri ?: t.artworkUri
                        )
                    } else t
                }
                val updatedQueue = resolveQueueTracks(updatedTracks, state.queueTrackIds)
                val updatedCurrent = updatedTracks.firstOrNull { it.id == state.currentTrackId }
                state.copy(
                    tracks = updatedTracks,
                    queueTracks = updatedQueue,
                    currentTrack = updatedCurrent,
                    tagOverrides = nextOverrides,
                    statusBanner = "TAGS UPDATED // ${cleanTitle.uppercase()}"
                )
            }
            _uiState.value.currentTrack?.takeIf { it.id == trackId }?.let { refreshActiveTrackAssets(it) }
        }
    }

    fun resetTagOverride(trackId: String) {
        viewModelScope.launch {
            prefs.clearTagOverride(trackId)
            _uiState.update { it.copy(tagOverrides = it.tagOverrides - trackId) }
            refreshDeviceLibrary()
        }
    }

    private fun applyPlaybackParameters(config: DspConfig) {
        mediaController?.setPlaybackParameters(
            PlaybackParameters(config.playbackSpeed, config.playbackPitch)
        )
    }

    override fun onCleared() {
        sleepTimer.clear()
        dspManager.cancel()
        paletteJob?.cancel()
        lyricsJob?.cancel()
        waveformJob?.cancel()
        losslessInspectJob?.cancel()
        deviceProfiler.stop()
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onCleared()
    }
}
