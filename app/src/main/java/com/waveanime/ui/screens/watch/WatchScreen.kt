package com.waveanime.ui.screens.watch

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.view.KeyEvent
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import androidx.media3.ui.PlayerView
import com.waveanime.data.model.EpisodeDetailResponse
import com.waveanime.data.model.EpisodeProgression
import com.waveanime.data.model.UserPreferences
import com.waveanime.data.player.PlayerDevPrefs
import com.waveanime.data.player.VideoCodecPreference
import com.waveanime.data.util.MediaUrl
import com.waveanime.ui.components.WaveErrorState
import com.waveanime.ui.theme.WaveIcon
import com.waveanime.ui.theme.WaveIcons
import com.waveanime.ui.util.rememberIsTv
import com.waveanime.ui.util.tvFocusOutline
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

private const val NEXT_EPISODE_COUNTDOWN_MS = 5_000L

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WatchScreen(
    episodeId: String,
    userPreferences: UserPreferences? = null,
    isSignedIn: Boolean = false,
    onBackClick: () -> Unit,
    onNextEpisodeClick: (String) -> Unit,
    viewModel: WatchViewModel = viewModel(key = "watch_$episodeId")
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val isTv = rememberIsTv()
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(episodeId, isSignedIn) {
        viewModel.loadEpisode(episodeId, isSignedIn)
    }

    DisposableEffect(isTv) {
        val originalOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        val originalBrightness = activity?.window?.attributes?.screenBrightness
            ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        if (!isTv) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }

        activity?.window?.let { window ->
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        onDispose {
            if (!isTv) {
                activity?.requestedOrientation = originalOrientation
                activity?.window?.let { window ->
                    val lp = window.attributes
                    lp.screenBrightness = originalBrightness
                    window.attributes = lp
                }
            }
            activity?.window?.let { window ->
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        when (val state = uiState) {
            is WatchUiState.Loading -> {
                BackHandler(onBack = onBackClick)
                ContainedLoadingIndicator(modifier = Modifier.align(Alignment.Center))
            }

            is WatchUiState.Error -> {
                BackHandler(onBack = onBackClick)
                WaveErrorState(
                    message = state.message,
                    onRetry = { viewModel.retry() },
                    icon = WaveIcons.Error,
                    darkSurface = true,
                    secondaryActionLabel = "Retour",
                    onSecondaryAction = onBackClick,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            is WatchUiState.Success -> {
                key(state.data.episode.id) {
                    PlayerContainer(
                        data = state.data,
                        progression = state.progression,
                        userPreferences = userPreferences,
                        isSignedIn = isSignedIn,
                        onSaveProgression = { audio, subtitle, timeSec ->
                            viewModel.saveProgression(state.data.episode.id, audio, subtitle, timeSec)
                        },
                        onBack = onBackClick,
                        onNext = onNextEpisodeClick
                    )
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PlayerContainer(
    data: EpisodeDetailResponse,
    progression: EpisodeProgression?,
    userPreferences: UserPreferences?,
    isSignedIn: Boolean,
    onSaveProgression: (audio: String, subtitle: String?, timeSeconds: Int) -> Unit,
    onBack: () -> Unit,
    onNext: (String) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    val lifecycleOwner = LocalLifecycleOwner.current
    val isTv = rememberIsTv()
    val episode = data.episode

    var playerError by remember { mutableStateOf<String?>(null) }
    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var isEnded by remember { mutableStateOf(false) }
    var currentPositionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf((episode.duration * 1000).toLong().coerceAtLeast(0L)) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPositionMs by remember { mutableLongStateOf(0L) }

    var showControls by remember { mutableStateOf(true) }
    var activeSettingsPage by remember { mutableStateOf<PlayerSettingsPage?>(null) }
    var interactionNonce by remember { mutableIntStateOf(0) }
    var gestureHudText by remember { mutableStateOf<String?>(null) }
    var isHolding2x by remember { mutableStateOf(false) }
    var nextEpisodeDismissed by remember(episode.id) { mutableStateOf(false) }
    var nextCountdownProgress by remember(episode.id) { mutableFloatStateOf(1f) }
    var nextCountdownSec by remember(episode.id) { mutableIntStateOf(5) }

    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var videoTracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var videoCodecs by remember { mutableStateOf<List<CodecOption>>(emptyList()) }
    var hdrState by remember { mutableStateOf(VideoHdrState()) }
    var lockedVideoCodecGroup by remember(episode.id) { mutableStateOf<TrackGroup?>(null) }
    var hasManualQualityLock by remember(episode.id) { mutableStateOf(false) }
    var audioTracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var audioCodecs by remember { mutableStateOf<List<CodecOption>>(emptyList()) }
    var subtitleTracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }

    val preferredAudio = remember(userPreferences, progression) {
        resolvePreferredAudioLanguage(userPreferences, progression)
    }
    val preferredSubtitle = remember(preferredAudio, userPreferences, progression) {
        resolvePreferredSubtitleLanguage(preferredAudio, userPreferences, progression)
    }

    var currentAudioCode by remember(episode.id) { mutableStateOf(preferredAudio) }
    var currentSubtitleTrack by remember(episode.id) { mutableStateOf(progression?.subtitle?.takeUnless { it == "none" }) }
    val autoSkippedChapters = remember(episode.id) { mutableStateListOf<SkipChapterType>() }
    val sessionStartTimeMs = remember(episode.id) { System.currentTimeMillis() }

    val devConfig by PlayerDevPrefs.config.collectAsState()
    var videoDecoderName by remember(episode.id) { mutableStateOf("—") }
    var audioDecoderName by remember(episode.id) { mutableStateOf("—") }
    var statsSnapshot by remember(episode.id) { mutableStateOf(PlayerStatsSnapshot(episodeId = episode.id)) }

    val rootFocusRequester = remember { FocusRequester() }
    val playPauseFocusRequester = remember { FocusRequester() }
    val topBackFocusRequester = remember { FocusRequester() }
    val moreSettingsFocusRequester = remember { FocusRequester() }
    val audioBtnFocusRequester = remember { FocusRequester() }
    val subtitlesBtnFocusRequester = remember { FocusRequester() }
    val qualityBtnFocusRequester = remember { FocusRequester() }
    val speedBtnFocusRequester = remember { FocusRequester() }

    var isRootFocused by remember { mutableStateOf(false) }
    var lastSettingsTriggerFocus by remember { mutableStateOf<FocusRequester?>(null) }
    var wasSettingsOpen by remember { mutableStateOf(false) }

    fun openSettings(page: PlayerSettingsPage, triggerFocus: FocusRequester) {
        interactionNonce++
        lastSettingsTriggerFocus = triggerFocus
        activeSettingsPage = page
    }

    val bandwidthMeter = remember(episode.id) {
        DefaultBandwidthMeter.Builder(context).build()
    }

    val exoPlayer = remember(episode.id) {
        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)

        ExoPlayer.Builder(context, renderersFactory)
            .setBandwidthMeter(bandwidthMeter)
            .build()
            .apply {
                val devParams = applyDevTrackSelection(
                    base = trackSelectionParameters,
                    config = PlayerDevPrefs.config.value,
                    keepManualVideoOverride = false
                )
                val initialParams = devParams.buildUpon()
                    .setPreferredAudioLanguage(preferredAudio)
                    .apply {
                        if (preferredSubtitle != null) {
                            setPreferredTextLanguage(preferredSubtitle)
                            setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                        } else {
                            setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                        }
                    }
                    .build()
                trackSelectionParameters = initialParams

                val mediaItem = MediaItem.Builder()
                    .setUri(MediaUrl.manifest(episode.id))
                    .setMimeType(MimeTypes.APPLICATION_MPD)
                    .build()

                setMediaItem(mediaItem)
                val resumeSec = progression?.time ?: 0.0
                if (resumeSec > 3.0 && (episode.duration <= 0.0 || resumeSec < episode.duration - 10.0)) {
                    seekTo((resumeSec * 1000.0).toLong())
                }
                prepare()
                playWhenReady = true
            }
    }

    fun refreshTrackMenus(tracks: Tracks) {
        videoTracks = extractVideoTrackOptions(tracks, lockedVideoCodecGroup, hasManualQualityLock)
        videoCodecs = extractVideoCodecOptions(tracks, lockedVideoCodecGroup)
        hdrState = resolveVideoHdrState(tracks, lockedVideoCodecGroup)
        audioTracks = extractAudioLanguageOptions(tracks)
        audioCodecs = extractAudioCodecOptions(tracks)
        subtitleTracks = extractTrackOptions(tracks, C.TRACK_TYPE_TEXT, includeOffOption = true)
    }

    fun toggleHdr(enableHdr: Boolean) {
        val targetGroup = if (enableHdr) hdrState.preferredHdrGroup else hdrState.preferredSdrGroup
        val targetIndices = if (enableHdr) hdrState.preferredHdrIndices else hdrState.preferredSdrIndices
        if (targetGroup == null || targetIndices.isEmpty()) return

        hasManualQualityLock = false
        lockedVideoCodecGroup = targetGroup
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
            .setOverrideForType(TrackSelectionOverride(targetGroup, targetIndices))
            .build()
        refreshTrackMenus(exoPlayer.currentTracks)
        gestureHudText = if (enableHdr) "${hdrState.hdrBadge} activé" else "SDR activé"
    }

    fun persistProgressionNow() {
        if (!isSignedIn) return
        if (System.currentTimeMillis() - sessionStartTimeMs < MIN_PLAYBACK_TIME_FOR_SAVE_MS) return
        val totalSec = (durationMs / 1000L).toInt()
        val posSec = (exoPlayer.currentPosition / 1000L).toInt()
        if (posSec <= 0) return
        val clampedSec = if (totalSec > PROGRESSION_SAVE_INTERVAL_SEC) {
            posSec.coerceAtMost(totalSec - PROGRESSION_SAVE_INTERVAL_SEC)
        } else {
            posSec
        }
        onSaveProgression(currentAudioCode, currentSubtitleTrack, clampedSec)
    }

    // Re-apply DASH codec / ABR / bitrate cap live whenever Dev settings change
    LaunchedEffect(exoPlayer, devConfig.preferredCodec, devConfig.abrStrategy, devConfig.maxBitrateKbps) {
        exoPlayer.trackSelectionParameters = applyDevTrackSelection(
            base = exoPlayer.trackSelectionParameters,
            config = devConfig,
            keepManualVideoOverride = hasManualQualityLock || lockedVideoCodecGroup != null
        )
    }

    // Periodically save progression every 6s while playing (mirrors WavePlayer useUserProgression.js)
    LaunchedEffect(exoPlayer, isPlaying, isSignedIn) {
        if (!isSignedIn || !isPlaying) return@LaunchedEffect
        while (isPlaying) {
            delay(PROGRESSION_SAVE_INTERVAL_SEC * 1000L)
            persistProgressionNow()
        }
    }

    fun seekBy(deltaMs: Long) {
        val target = (exoPlayer.currentPosition + deltaMs).let { pos ->
            if (durationMs > 0L) pos.coerceIn(0L, durationMs) else pos.coerceAtLeast(0L)
        }
        exoPlayer.seekTo(target)
        currentPositionMs = target
        interactionNonce++
        gestureHudText = if (deltaMs > 0) "+${deltaMs / 1000}s" else "${deltaMs / 1000}s"
    }

    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                persistProgressionNow()
                exoPlayer.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
                isEnded = state == Player.STATE_ENDED
                if (state == Player.STATE_READY) {
                    val d = exoPlayer.duration
                    if (d > 0L) durationMs = d
                    playerError = null
                } else if (state == Player.STATE_ENDED) {
                    persistProgressionNow()
                    showControls = true
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                refreshTrackMenus(tracks)

                val selectedAudio = audioTracks.firstOrNull { it.isSelected }
                if (selectedAudio?.language != null) {
                    currentAudioCode = resolveSupportedAudioLang(selectedAudio.language, currentAudioCode)
                }
                val selectedSub = subtitleTracks.firstOrNull { it.isSelected }
                currentSubtitleTrack = resolveSupportedSubtitleTrack(
                    language = selectedSub?.language,
                    label = selectedSub?.label,
                    isDisabled = selectedSub?.trackGroup == null
                )
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                playerError = "Impossible de lire la vidéo (${error.errorCodeName})"
                showControls = true
            }
        }
        val analyticsListener = object : AnalyticsListener {
            override fun onVideoDecoderInitialized(
                eventTime: AnalyticsListener.EventTime,
                decoderName: String,
                initializedTimestampMs: Long,
                initializationDurationMs: Long
            ) {
                videoDecoderName = formatDecoderLabel(decoderName)
            }

            override fun onAudioDecoderInitialized(
                eventTime: AnalyticsListener.EventTime,
                decoderName: String,
                initializedTimestampMs: Long,
                initializationDurationMs: Long
            ) {
                audioDecoderName = formatDecoderLabel(decoderName)
            }
        }
        exoPlayer.addListener(listener)
        exoPlayer.addAnalyticsListener(analyticsListener)
        onDispose {
            persistProgressionNow()
            exoPlayer.removeListener(listener)
            exoPlayer.removeAnalyticsListener(analyticsListener)
            exoPlayer.release()
        }
    }

    // Poll live Stats for Nerds every 500ms only while HUD is enabled
    LaunchedEffect(exoPlayer, devConfig.statsForNerds, devConfig, hasManualQualityLock, lockedVideoCodecGroup, videoDecoderName, audioDecoderName) {
        if (!devConfig.statsForNerds) return@LaunchedEffect
        val manifestUrl = MediaUrl.manifest(episode.id)
        while (true) {
            val vf = exoPlayer.videoFormat
            val af = exoPlayer.audioFormat
            val counters = exoPlayer.videoDecoderCounters
            val bufferAhead = ((exoPlayer.bufferedPosition - exoPlayer.currentPosition).coerceAtLeast(0L)) / 1000f

            val resFps = if (vf != null && vf.width > 0 && vf.height > 0) {
                val fpsPart = if (vf.frameRate > 0f) {
                    String.format(Locale.US, " @ %.2f fps", vf.frameRate)
                } else {
                    ""
                }
                "${vf.width}×${vf.height}$fpsPart"
            } else {
                "—"
            }

            val vCodec = if (vf != null) {
                val short = shortCodecName(vf.sampleMimeType, vf.codecs)
                val raw = vf.codecs?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                "$short$raw"
            } else {
                "—"
            }

            val audioDesc = if (af != null) {
                val aCodec = shortCodecName(af.sampleMimeType, af.codecs)
                val ch = if (af.channelCount > 0) "${af.channelCount}ch" else null
                val sr = if (af.sampleRate > 0) "${af.sampleRate / 1000} kHz" else null
                val br = if (af.bitrate > 0) formatBitrate(af.bitrate.toLong()) else null
                listOfNotNull(aCodec, ch, sr, br).joinToString(" • ")
            } else {
                "—"
            }

            val framesDesc = if (counters != null) {
                "${counters.droppedBufferCount} drop / ${counters.renderedOutputBufferCount} rend."
            } else {
                "—"
            }

            val dashModeDesc = buildString {
                if (hasManualQualityLock) {
                    append("Qualité verrouillée")
                } else {
                    append(devConfig.abrStrategy.label)
                    if (lockedVideoCodecGroup != null) {
                        val activeCodec = videoCodecs.firstOrNull { it.isSelected }?.codecShortName
                        if (!activeCodec.isNullOrBlank()) append(" • $activeCodec")
                    } else if (devConfig.preferredCodec != VideoCodecPreference.AUTO) {
                        append(" • ${devConfig.preferredCodec.label}")
                    }
                    devConfig.maxBitrateKbps?.let {
                        append(" • ≤${formatBitrate(it * 1000L)}")
                    }
                }
            }

            statsSnapshot = PlayerStatsSnapshot(
                episodeId = episode.id,
                manifestUrl = manifestUrl,
                resolutionFps = resFps,
                videoCodec = vCodec,
                colorSpace = parseColorInfoCodec(vf?.codecs),
                videoBitrate = if (vf != null && vf.bitrate > 0) formatBitrate(vf.bitrate.toLong()) else "—",
                videoRepId = vf?.id?.takeIf { it.isNotBlank() } ?: "—",
                videoDecoder = videoDecoderName,
                framesInfo = framesDesc,
                audioInfo = audioDesc,
                audioDecoder = audioDecoderName,
                bandwidthEstimate = formatBitrate(bandwidthMeter.bitrateEstimate),
                bufferAheadSec = bufferAhead,
                dashMode = dashModeDesc
            )
            delay(500)
        }
    }

    LaunchedEffect(exoPlayer, isPlaying, isScrubbing) {
        if (!isScrubbing) {
            currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
        }
        while (isPlaying) {
            if (!isScrubbing) {
                currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                val d = exoPlayer.duration
                if (d > 0L && durationMs != d) durationMs = d
            }
            delay(350)
        }
    }

    LaunchedEffect(gestureHudText, isHolding2x) {
        if (gestureHudText != null && !isHolding2x) {
            delay(850)
            gestureHudText = null
        }
    }

    LaunchedEffect(showControls, isPlaying, activeSettingsPage, isScrubbing, interactionNonce) {
        if (showControls && isPlaying && activeSettingsPage == null && !isScrubbing && playerError == null) {
            delay(4500)
            showControls = false
        }
    }

    val displayedPositionMs = if (isScrubbing) scrubPositionMs else currentPositionMs
    val currentSec = displayedPositionMs / 1000.0
    val activeChapter = remember(currentSec, episode) { activeChapterAt(episode, currentSec) }
    val chapterMarkers = remember(episode, durationMs) { buildChapterMarkers(episode, durationMs) }

    val showNextEpisodeCard = remember(data.nextEpisode, isEnded, activeChapter, userPreferences, nextEpisodeDismissed, playerError) {
        val next = data.nextEpisode
        if (next == null || nextEpisodeDismissed || playerError != null) {
            false
        } else {
            val isEndingTail = activeChapter?.type == SkipChapterType.ENDING && shouldAutoSkip(SkipChapterType.ENDING, userPreferences)
            isEnded || isEndingTail
        }
    }

    // Deterministic TV focus restoration across controls show/hide & settings panel open/close
    LaunchedEffect(isTv, showControls, activeSettingsPage, playerError, showNextEpisodeCard) {
        if (!isTv) return@LaunchedEffect
        val isSettingsOpen = activeSettingsPage != null
        when {
            isSettingsOpen -> {
                wasSettingsOpen = true
            }

            playerError != null -> {
                wasSettingsOpen = false
            }

            !showControls -> {
                wasSettingsOpen = false
                if (!showNextEpisodeCard) {
                    withFrameNanos { }
                    runCatching { rootFocusRequester.requestFocus() }
                    delay(120)
                    if (!isRootFocused) {
                        runCatching { rootFocusRequester.requestFocus() }
                    }
                }
            }

            wasSettingsOpen -> {
                // Settings panel just closed while controls stayed visible: restore focus to the button that opened it
                wasSettingsOpen = false
                val target = lastSettingsTriggerFocus ?: playPauseFocusRequester
                withFrameNanos { }
                val ok = runCatching { target.requestFocus(); true }.getOrDefault(false)
                if (!ok) {
                    delay(80)
                    runCatching { target.requestFocus() }
                        .onFailure { runCatching { playPauseFocusRequester.requestFocus() } }
                }
            }

            showControls -> {
                // Controls just became visible: focus Play/Pause cleanly once mounted
                withFrameNanos { }
                val ok = runCatching { playPauseFocusRequester.requestFocus(); true }.getOrDefault(false)
                if (!ok) {
                    delay(80)
                    runCatching { playPauseFocusRequester.requestFocus() }
                }
            }
        }
    }

    BackHandler {
        when {
            activeSettingsPage != null -> {
                activeSettingsPage = null
                interactionNonce++
            }
            showNextEpisodeCard -> {
                nextEpisodeDismissed = true
            }
            isTv && showControls && playerError == null -> {
                showControls = false
            }
            else -> onBack()
        }
    }

    // 5-second countdown before launching next episode automatically (mirrors WavePlayer Layers.jsx)
    LaunchedEffect(showNextEpisodeCard, activeSettingsPage) {
        val next = data.nextEpisode ?: return@LaunchedEffect
        if (!showNextEpisodeCard || activeSettingsPage != null) return@LaunchedEffect
        val stepMs = 50L
        var elapsed = 0L
        while (elapsed < NEXT_EPISODE_COUNTDOWN_MS) {
            val remaining = NEXT_EPISODE_COUNTDOWN_MS - elapsed
            nextCountdownProgress = remaining.toFloat() / NEXT_EPISODE_COUNTDOWN_MS.toFloat()
            nextCountdownSec = ((remaining + 999L) / 1000L).toInt().coerceAtLeast(1)
            delay(stepMs)
            elapsed += stepMs
        }
        persistProgressionNow()
        onNext(next.id)
    }

    // Auto-skip Recap / OP / ED once when enabled in user profile preferences (mirrors WavePlayer Layers.jsx)
    LaunchedEffect(activeChapter?.type, isPlaying, userPreferences, showNextEpisodeCard) {
        val chapter = activeChapter ?: return@LaunchedEffect
        if (showNextEpisodeCard) return@LaunchedEffect
        if (isPlaying && !isScrubbing && shouldAutoSkip(chapter.type, userPreferences) && chapter.type !in autoSkippedChapters) {
            autoSkippedChapters.add(chapter.type)
            val targetMs = (chapter.targetSeconds * 1000.0).toLong().coerceAtLeast(0L)
            exoPlayer.seekTo(targetMs)
            currentPositionMs = targetMs
        }
    }

    val skipBottomPadding by animateDpAsState(
        targetValue = if (showControls) 118.dp else 28.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "skipButtonBottomPadding"
    )

    val activeSubtitlesOn = subtitleTracks.any { it.isSelected && it.trackGroup != null }
    val compactQualityBadge = remember(statsSnapshot.resolutionFps, hasManualQualityLock, videoTracks) {
        val selected = videoTracks.firstOrNull { it.isSelected && it.trackGroup != null }
        if (hasManualQualityLock && selected != null) {
            selected.label.substringBefore(" ")
        } else {
            val vf = exoPlayer.videoFormat
            val stdH = if (vf != null) getStandardHeight(vf.width, vf.height) else 0
            if (stdH > 0) "${stdH}p" else "Auto"
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .focusRequester(rootFocusRequester)
            .onFocusChanged { isRootFocused = it.isFocused }
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                val code = keyEvent.nativeKeyEvent.keyCode

                if (code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || code == KeyEvent.KEYCODE_SPACE) {
                    if (isPlaying) exoPlayer.pause() else exoPlayer.play()
                    showControls = true
                    interactionNonce++
                    return@onPreviewKeyEvent true
                }

                // When controls are hidden, only intercept D-Pad if the video root itself holds focus
                // (never swallow OK/D-Pad presses meant for the Skip Intro button or Next Episode card)
                if (!showControls && activeSettingsPage == null && isRootFocused) {
                    when (code) {
                        KeyEvent.KEYCODE_DPAD_LEFT -> {
                            seekBy(-10_000L)
                            showControls = true
                            true
                        }

                        KeyEvent.KEYCODE_DPAD_RIGHT -> {
                            seekBy(10_000L)
                            showControls = true
                            true
                        }

                        KeyEvent.KEYCODE_DPAD_CENTER,
                        KeyEvent.KEYCODE_ENTER,
                        KeyEvent.KEYCODE_DPAD_UP,
                        KeyEvent.KEYCODE_DPAD_DOWN,
                        KeyEvent.KEYCODE_MENU -> {
                            showControls = true
                            interactionNonce++
                            true
                        }

                        else -> false
                    }
                } else {
                    interactionNonce++
                    false
                }
            }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    keepScreenOn = true
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { view ->
                if (view.player !== exoPlayer) {
                    view.player = exoPlayer
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(isTv, playbackSpeed) {
                    detectTapGestures(
                        onTap = {
                            showControls = !showControls
                            interactionNonce++
                        },
                        onDoubleTap = { offset ->
                            if (!isTv) {
                                when {
                                    offset.x < size.width * 0.4f -> seekBy(-10_000L)
                                    offset.x > size.width * 0.6f -> seekBy(10_000L)
                                    else -> {
                                        if (isPlaying) exoPlayer.pause() else exoPlayer.play()
                                    }
                                }
                            }
                        },
                        onPress = {
                            tryAwaitRelease()
                            if (isHolding2x) {
                                isHolding2x = false
                                exoPlayer.setPlaybackSpeed(playbackSpeed)
                                gestureHudText = null
                            }
                        },
                        onLongPress = {
                            if (!isTv && isPlaying) {
                                isHolding2x = true
                                exoPlayer.setPlaybackSpeed(2.0f)
                                gestureHudText = "2x »»"
                            }
                        }
                    )
                }
                // Vertical drag on mobile: left 35% = brightness, right 35% = volume
                .pointerInput(isTv) {
                    if (isTv) return@pointerInput
                    var dragSide = 0 // -1 left (brightness), +1 right (volume)
                    var currentBrightness = activity?.window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: 0.5f
                    var currentVolumeFraction = audioManager?.let { am ->
                        val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                        am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol.toFloat()
                    } ?: 0.5f

                    detectVerticalDragGestures(
                        onDragStart = { startOffset ->
                            dragSide = when {
                                startOffset.x < size.width * 0.35f -> {
                                    currentBrightness = activity?.window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: 0.5f
                                    -1
                                }

                                startOffset.x > size.width * 0.65f -> {
                                    currentVolumeFraction = audioManager?.let { am ->
                                        val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                        am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol.toFloat()
                                    } ?: 0.5f
                                    1
                                }

                                else -> 0
                            }
                        },
                        onDragEnd = { dragSide = 0 },
                        onDragCancel = { dragSide = 0 },
                        onVerticalDrag = { _, dragAmount ->
                            if (dragSide == 0 || size.height <= 0) return@detectVerticalDragGestures
                            val delta = -dragAmount / (size.height * 0.65f)
                            if (dragSide == -1) {
                                currentBrightness = (currentBrightness + delta).coerceIn(0.02f, 1f)
                                activity?.window?.let { window ->
                                    val lp = window.attributes
                                    lp.screenBrightness = currentBrightness
                                    window.attributes = lp
                                }
                                gestureHudText = "Luminosité ${(currentBrightness * 100f).roundToInt()}%"
                            } else if (dragSide == 1 && audioManager != null) {
                                currentVolumeFraction = (currentVolumeFraction + delta).coerceIn(0f, 1f)
                                val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                val targetVol = (currentVolumeFraction * maxVol).roundToInt().coerceIn(0, maxVol)
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                                gestureHudText = "Volume ${(currentVolumeFraction * 100f).roundToInt()}%"
                            }
                        }
                    )
                }
        )

        if (isBuffering && playerError == null) {
            ContainedLoadingIndicator(modifier = Modifier.align(Alignment.Center))
        }

        // Gesture & 2x hold feedback pill
        AnimatedVisibility(
            visible = gestureHudText != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(if (isHolding2x) Alignment.TopCenter else Alignment.Center)
                .padding(top = if (isHolding2x) 20.dp else 0.dp)
        ) {
            GestureFeedbackPill(text = gestureHudText.orEmpty())
        }

        if (playerError != null) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                shape = MaterialTheme.shapes.extraLarge
            ) {
                WaveErrorState(
                    message = playerError!!,
                    onRetry = {
                        playerError = null
                        isBuffering = true
                        exoPlayer.prepare()
                        exoPlayer.play()
                    },
                    icon = WaveIcons.Error,
                    secondaryActionLabel = "Quitter",
                    onSecondaryAction = onBack
                )
            }
        }

        AnimatedVisibility(
            visible = showControls && playerError == null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            // Trap D-Pad focus inside PlayerSettingsSidePanel whenever it is open
            val controlsInteractive = activeSettingsPage == null
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .focusProperties {
                        onEnter = {
                            if (!controlsInteractive) cancelFocusChange()
                        }
                    }
                    .focusGroup()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.72f),
                                Color.Black.copy(alpha = 0.2f),
                                Color.Black.copy(alpha = 0.82f)
                            )
                        )
                    )
            ) {
                // Top bar: Back + Title + quick HDR badge (when HDR/SDR both available) + Full Settings gear
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopStart)
                        .focusRestorer(topBackFocusRequester)
                        .focusGroup()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalIconButton(
                        onClick = onBack,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = Color.Black.copy(alpha = 0.45f),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .focusRequester(topBackFocusRequester)
                            .tvFocusOutline(shape = CircleShape)
                    ) {
                        WaveIcon(WaveIcons.ArrowBack, contentDescription = "Retour")
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = episode.serieTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val epSubtitle = buildString {
                            append("S${episode.seasonNumber} • Ép. ${episode.formattedNumber}")
                            episode.title?.takeIf { it.isNotBlank() }?.let { append(" : $it") }
                        }
                        Text(
                            text = epSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.82f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // 1-click HDR toggle pill when the manifest offers both HDR and SDR
                    if (hdrState.hasHdrAndSdr) {
                        FilledTonalButton(
                            onClick = {
                                interactionNonce++
                                toggleHdr(!hdrState.isHdrActive)
                            },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (hdrState.isHdrActive) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color.Black.copy(alpha = 0.5f)
                                },
                                contentColor = if (hdrState.isHdrActive) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    Color.White
                                }
                            ),
                            modifier = Modifier.tvFocusOutline(shape = CircleShape)
                        ) {
                            Text(
                                text = hdrState.hdrBadge,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    FilledTonalIconButton(
                        onClick = { openSettings(PlayerSettingsPage.ROOT, moreSettingsFocusRequester) },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = Color.Black.copy(alpha = 0.5f),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .focusRequester(moreSettingsFocusRequester)
                            .tvFocusOutline(shape = CircleShape)
                    ) {
                        WaveIcon(WaveIcons.MoreVert, contentDescription = "Paramètres du lecteur")
                    }
                }

                // Center MD3E floating transport toolbar (always restores to Play/Pause on D-Pad Up/Down)
                HorizontalFloatingToolbar(
                    expanded = true,
                    colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .focusRestorer(playPauseFocusRequester)
                        .focusGroup()
                ) {
                    IconButton(
                        onClick = { seekBy(-10_000L) },
                        modifier = Modifier
                            .size(52.dp)
                            .tvFocusOutline(shape = CircleShape)
                    ) {
                        WaveIcon(
                            icon = WaveIcons.Replay10,
                            contentDescription = "Reculer de 10 secondes",
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    FilledIconButton(
                        onClick = {
                            interactionNonce++
                            if (isEnded) {
                                nextEpisodeDismissed = false
                                exoPlayer.seekTo(0L)
                                exoPlayer.play()
                            } else if (isPlaying) {
                                exoPlayer.pause()
                            } else {
                                exoPlayer.play()
                            }
                        },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .size(60.dp)
                            .focusRequester(playPauseFocusRequester)
                            .tvFocusOutline(shape = CircleShape, focusedScale = 1.1f)
                    ) {
                        WaveIcon(
                            icon = when {
                                isEnded -> WaveIcons.Replay
                                isPlaying -> WaveIcons.Pause
                                else -> WaveIcons.PlayArrow
                            },
                            contentDescription = if (isPlaying) "Pause" else "Lecture",
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    IconButton(
                        onClick = { seekBy(10_000L) },
                        modifier = Modifier
                            .size(52.dp)
                            .tvFocusOutline(shape = CircleShape)
                    ) {
                        WaveIcon(
                            icon = WaveIcons.Forward10,
                            contentDescription = "Avancer de 10 secondes",
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                // Bottom bar: Chapter-aware progress bar + Time/Chapter + Dedicated direct-access icons
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ChapterSeekBar(
                        positionMs = displayedPositionMs,
                        durationMs = durationMs,
                        chapters = chapterMarkers,
                        isTv = isTv,
                        onScrub = { targetMs ->
                            isScrubbing = true
                            scrubPositionMs = targetMs
                            interactionNonce++
                        },
                        onScrubFinished = {
                            if (isScrubbing) {
                                exoPlayer.seekTo(scrubPositionMs)
                                currentPositionMs = scrubPositionMs
                                isScrubbing = false
                                interactionNonce++
                            }
                        },
                        onSeekStep = { delta -> seekBy(delta) }
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRestorer(audioBtnFocusRequester)
                            .focusGroup(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "${formatMediaTime(displayedPositionMs)} / ${formatMediaTime(durationMs)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                            activeChapter?.let { ch ->
                                Surface(
                                    color = Color.White.copy(alpha = 0.16f),
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = ch.type.chapterTitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        // Dedicated quick-access buttons with their own icons (Audio, Subtitles, Quality, Speed, Next)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilledTonalIconButton(
                                onClick = { openSettings(PlayerSettingsPage.AUDIO, audioBtnFocusRequester) },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = Color.White.copy(alpha = 0.15f),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .focusRequester(audioBtnFocusRequester)
                                    .tvFocusOutline(shape = CircleShape)
                            ) {
                                WaveIcon(
                                    icon = WaveIcons.RecordVoiceOver,
                                    contentDescription = "Audio",
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            FilledTonalIconButton(
                                onClick = { openSettings(PlayerSettingsPage.SUBTITLES, subtitlesBtnFocusRequester) },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = if (activeSubtitlesOn) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        Color.White.copy(alpha = 0.15f)
                                    },
                                    contentColor = if (activeSubtitlesOn) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        Color.White
                                    }
                                ),
                                modifier = Modifier
                                    .focusRequester(subtitlesBtnFocusRequester)
                                    .tvFocusOutline(shape = CircleShape)
                            ) {
                                WaveIcon(
                                    icon = WaveIcons.Subtitles,
                                    contentDescription = "Sous-titres",
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            FilledTonalButton(
                                onClick = { openSettings(PlayerSettingsPage.QUALITY, qualityBtnFocusRequester) },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = Color.White.copy(alpha = 0.15f),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .focusRequester(qualityBtnFocusRequester)
                                    .tvFocusOutline(shape = CircleShape)
                            ) {
                                WaveIcon(
                                    icon = WaveIcons.Tune,
                                    contentDescription = "Qualité",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = compactQualityBadge,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            if (playbackSpeed != 1.0f || isTv) {
                                FilledTonalButton(
                                    onClick = { openSettings(PlayerSettingsPage.SPEED, speedBtnFocusRequester) },
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = if (playbackSpeed != 1.0f) {
                                            MaterialTheme.colorScheme.secondaryContainer
                                        } else {
                                            Color.White.copy(alpha = 0.15f)
                                        },
                                        contentColor = if (playbackSpeed != 1.0f) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            Color.White
                                        }
                                    ),
                                    modifier = Modifier
                                        .focusRequester(speedBtnFocusRequester)
                                        .tvFocusOutline(shape = CircleShape)
                                ) {
                                    WaveIcon(
                                        icon = WaveIcons.FastForward,
                                        contentDescription = "Vitesse",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (playbackSpeed == 1.0f) "1x" else "${playbackSpeed}x",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }

                            if (data.nextEpisode != null) {
                                FilledTonalButton(
                                    onClick = {
                                        persistProgressionNow()
                                        onNext(data.nextEpisode.id)
                                    },
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = Color.White.copy(alpha = 0.20f),
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier.tvFocusOutline(shape = CircleShape)
                                ) {
                                    Text("Suivant", style = MaterialTheme.typography.labelLarge)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    WaveIcon(
                                        icon = WaveIcons.SkipNext,
                                        contentDescription = "Épisode suivant",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Skip Recap / OP / ED pill button (hidden when Next Episode card is active or settings open)
        if (activeChapter != null && !showNextEpisodeCard && activeSettingsPage == null && playerError == null) {
            Button(
                onClick = {
                    val targetMs = (activeChapter.targetSeconds * 1000.0).toLong().coerceAtLeast(0L)
                    exoPlayer.seekTo(targetMs)
                    currentPositionMs = targetMs
                    interactionNonce++
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 28.dp, bottom = skipBottomPadding)
                    .tvFocusOutline(shape = CircleShape),
                shape = CircleShape
            ) {
                Text(text = activeChapter.type.buttonLabel, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.width(4.dp))
                WaveIcon(WaveIcons.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }

        // Next Episode countdown card ("À suivre...")
        AnimatedVisibility(
            visible = showNextEpisodeCard && data.nextEpisode != null && activeSettingsPage == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 24.dp, bottom = skipBottomPadding)
        ) {
            data.nextEpisode?.let { nextEp ->
                NextEpisodeCountdownCard(
                    serieId = episode.serieId,
                    nextEpisode = nextEp,
                    secondsRemaining = nextCountdownSec,
                    countdownProgress = nextCountdownProgress,
                    isTv = isTv,
                    onPlayNext = {
                        persistProgressionNow()
                        onNext(nextEp.id)
                    },
                    onCancel = { nextEpisodeDismissed = true }
                )
            }
        }

        val statsTopPadding by animateDpAsState(
            targetValue = if (showControls) 72.dp else 16.dp,
            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
            label = "statsHudTopPadding"
        )
        AnimatedVisibility(
            visible = devConfig.statsForNerds && playerError == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 16.dp, top = statsTopPadding)
        ) {
            StatsForNerdsOverlay(
                stats = statsSnapshot,
                onCopy = { copyPlayerDebugStats(context, statsSnapshot) },
                onClose = { PlayerDevPrefs.setStatsForNerds(false) }
            )
        }

        AnimatedVisibility(
            visible = activeSettingsPage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            val targetPage = activeSettingsPage ?: PlayerSettingsPage.ROOT
            PlayerSettingsSidePanel(
                initialPage = targetPage,
                videoTracks = videoTracks,
                activeVideoSummary = remember(statsSnapshot.resolutionFps, hasManualQualityLock, videoTracks) {
                    val selected = videoTracks.firstOrNull { it.isSelected }
                    if (hasManualQualityLock && selected != null) {
                        selected.label.substringBefore(" • ")
                    } else {
                        val vf = exoPlayer.videoFormat
                        val stdH = if (vf != null) getStandardHeight(vf.width, vf.height) else 0
                        if (stdH > 0) "Auto (${stdH}p)" else "Auto"
                    }
                },
                hdrState = hdrState,
                videoCodecs = videoCodecs,
                activeVideoCodecSummary = remember(statsSnapshot.videoCodec, lockedVideoCodecGroup, videoCodecs) {
                    val locked = videoCodecs.firstOrNull { it.isSelected && it.trackGroup != null }
                    if (locked != null) {
                        locked.codecShortName
                    } else {
                        val vf = exoPlayer.videoFormat
                        val liveCodec = vf?.let { shortCodecName(it.sampleMimeType, it.codecs) }
                        if (!liveCodec.isNullOrBlank() && liveCodec != "—") {
                            if (videoCodecs.size > 1) "Auto ($liveCodec)" else liveCodec
                        } else {
                            "Auto"
                        }
                    }
                },
                audioTracks = audioTracks,
                audioCodecs = audioCodecs,
                activeAudioCodecSummary = remember(statsSnapshot.audioInfo, audioCodecs) {
                    audioCodecs.firstOrNull { it.isSelected }?.codecShortName
                        ?: exoPlayer.audioFormat?.let { shortCodecName(it.sampleMimeType, it.codecs) }
                        ?: "Auto"
                },
                subtitleTracks = subtitleTracks,
                currentSpeed = playbackSpeed,
                devConfig = devConfig,
                isTv = isTv,
                onSelectVideo = { option ->
                    if (option.trackGroup == null) {
                        hasManualQualityLock = false
                        val lockedCodec = lockedVideoCodecGroup
                        if (lockedCodec != null) {
                            val activeGroup = resolveActiveVideoGroup(exoPlayer.currentTracks, lockedCodec)
                            val allSupported = activeGroup?.let { g ->
                                (0 until g.length).filter { g.isTrackSupported(it) }
                            }.orEmpty()
                            if (allSupported.isNotEmpty()) {
                                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                    .buildUpon()
                                    .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
                                    .setOverrideForType(TrackSelectionOverride(lockedCodec, allSupported))
                                    .build()
                            }
                        } else {
                            exoPlayer.trackSelectionParameters = applyDevTrackSelection(
                                base = exoPlayer.trackSelectionParameters,
                                config = devConfig,
                                keepManualVideoOverride = false
                            )
                        }
                    } else {
                        hasManualQualityLock = true
                        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                            .buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
                            .setOverrideForType(TrackSelectionOverride(option.trackGroup, option.trackIndex))
                            .build()
                    }
                    refreshTrackMenus(exoPlayer.currentTracks)
                },
                onToggleHdr = { enable -> toggleHdr(enable) },
                onSelectVideoCodec = { codecOption ->
                    hasManualQualityLock = false
                    if (codecOption.trackGroup == null) {
                        lockedVideoCodecGroup = null
                        exoPlayer.trackSelectionParameters = applyDevTrackSelection(
                            base = exoPlayer.trackSelectionParameters,
                            config = devConfig,
                            keepManualVideoOverride = false
                        )
                    } else {
                        lockedVideoCodecGroup = codecOption.trackGroup
                        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                            .buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
                            .setOverrideForType(
                                TrackSelectionOverride(codecOption.trackGroup, codecOption.supportedTrackIndices)
                            )
                            .build()
                    }
                    refreshTrackMenus(exoPlayer.currentTracks)
                },
                onSelectAudio = { option ->
                    option.trackGroup?.let { group ->
                        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                            .buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                            .setOverrideForType(TrackSelectionOverride(group, option.trackIndex))
                            .build()
                        currentAudioCode = resolveSupportedAudioLang(option.language, currentAudioCode)
                    }
                },
                onSelectAudioCodec = { codecOption ->
                    val group = codecOption.trackGroup ?: return@PlayerSettingsSidePanel
                    if (codecOption.supportedTrackIndices.isNotEmpty()) {
                        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                            .buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                            .setOverrideForType(TrackSelectionOverride(group, codecOption.supportedTrackIndices))
                            .build()
                    }
                },
                onSelectSubtitle = { option ->
                    val builder = exoPlayer.trackSelectionParameters.buildUpon()
                    if (option.trackGroup == null) {
                        builder
                            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                        currentSubtitleTrack = null
                    } else {
                        builder
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                            .setOverrideForType(TrackSelectionOverride(option.trackGroup, option.trackIndex))
                        currentSubtitleTrack = resolveSupportedSubtitleTrack(
                            language = option.language,
                            label = option.label,
                            isDisabled = false
                        )
                    }
                    exoPlayer.trackSelectionParameters = builder.build()
                },
                onSelectSpeed = { speed ->
                    playbackSpeed = speed
                    exoPlayer.setPlaybackSpeed(speed)
                },
                onToggleStats = { PlayerDevPrefs.setStatsForNerds(it) },
                onSelectPreferredCodec = { codec ->
                    lockedVideoCodecGroup = null
                    hasManualQualityLock = false
                    PlayerDevPrefs.setPreferredCodec(codec)
                },
                onSelectAbrStrategy = { strategy ->
                    hasManualQualityLock = false
                    PlayerDevPrefs.setAbrStrategy(strategy)
                },
                onSelectMaxBitrate = { kbps ->
                    hasManualQualityLock = false
                    PlayerDevPrefs.setMaxBitrateKbps(kbps)
                },
                onCopyDebugInfo = { copyPlayerDebugStats(context, statsSnapshot) },
                onDismiss = {
                    activeSettingsPage = null
                    interactionNonce++
                }
            )
        }
    }
}
