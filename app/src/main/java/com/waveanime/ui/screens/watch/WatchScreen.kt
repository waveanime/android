package com.waveanime.ui.screens.watch

import android.app.Activity
import android.content.pm.ActivityInfo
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
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
    var showSettingsDialog by remember { mutableStateOf(false) }
    var interactionNonce by remember { mutableIntStateOf(0) }
    var seekFeedbackText by remember { mutableStateOf<String?>(null) }

    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var videoTracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var videoCodecs by remember { mutableStateOf<List<CodecOption>>(emptyList()) }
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
        seekFeedbackText = if (deltaMs > 0) "+${deltaMs / 1000}s" else "${deltaMs / 1000}s"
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
                videoTracks = extractVideoTrackOptions(tracks, lockedVideoCodecGroup, hasManualQualityLock)
                videoCodecs = extractVideoCodecOptions(tracks, lockedVideoCodecGroup)
                audioTracks = extractAudioLanguageOptions(tracks)
                audioCodecs = extractAudioCodecOptions(tracks)
                subtitleTracks = extractTrackOptions(tracks, C.TRACK_TYPE_TEXT, includeOffOption = true)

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

    LaunchedEffect(seekFeedbackText) {
        if (seekFeedbackText != null) {
            delay(750)
            seekFeedbackText = null
        }
    }

    LaunchedEffect(showControls, isPlaying, showSettingsDialog, isScrubbing, interactionNonce) {
        if (showControls && isPlaying && !showSettingsDialog && !isScrubbing && playerError == null) {
            delay(4500)
            showControls = false
        }
    }

    LaunchedEffect(showControls, showSettingsDialog) {
        if (!showControls && !showSettingsDialog) {
            try {
                rootFocusRequester.requestFocus()
            } catch (_: Exception) {
            }
        }
    }

    BackHandler {
        when {
            showSettingsDialog -> showSettingsDialog = false
            isTv && showControls && playerError == null -> showControls = false
            else -> onBack()
        }
    }

    val displayedPositionMs = if (isScrubbing) scrubPositionMs else currentPositionMs
    val currentSec = displayedPositionMs / 1000.0
    val activeChapter = remember(currentSec, episode) { activeChapterAt(episode, currentSec) }

    // Auto-skip Recap / OP / ED once when enabled in user profile preferences (mirrors WavePlayer Layers.jsx)
    LaunchedEffect(activeChapter?.type, isPlaying, userPreferences) {
        val chapter = activeChapter ?: return@LaunchedEffect
        if (isPlaying && !isScrubbing && shouldAutoSkip(chapter.type, userPreferences) && chapter.type !in autoSkippedChapters) {
            autoSkippedChapters.add(chapter.type)
            val targetMs = (chapter.targetSeconds * 1000.0).toLong().coerceAtLeast(0L)
            exoPlayer.seekTo(targetMs)
            currentPositionMs = targetMs
        }
    }

    val skipBottomPadding by animateDpAsState(
        targetValue = if (showControls) 96.dp else 28.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "skipButtonBottomPadding"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .focusRequester(rootFocusRequester)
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

                if (!showControls) {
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
                .pointerInput(isTv) {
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
                        }
                    )
                }
        )

        if (isBuffering && playerError == null) {
            ContainedLoadingIndicator(modifier = Modifier.align(Alignment.Center))
        }

        AnimatedVisibility(
            visible = seekFeedbackText != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.88f),
                shape = CircleShape
            ) {
                Text(
                    text = seekFeedbackText.orEmpty(),
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp)
                )
            }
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
            LaunchedEffect(Unit) {
                if (isTv) {
                    try {
                        playPauseFocusRequester.requestFocus()
                    } catch (_: Exception) {
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.72f),
                                Color.Black.copy(alpha = 0.2f),
                                Color.Black.copy(alpha = 0.78f)
                            )
                        )
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopStart)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FilledTonalIconButton(
                        onClick = onBack,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = Color.Black.copy(alpha = 0.45f),
                            contentColor = Color.White
                        ),
                        modifier = Modifier.tvFocusOutline(shape = CircleShape)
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

                    FilledTonalButton(
                        onClick = {
                            interactionNonce++
                            showSettingsDialog = true
                        },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = Color.Black.copy(alpha = 0.5f),
                            contentColor = Color.White
                        ),
                        modifier = Modifier.tvFocusOutline(shape = CircleShape)
                    ) {
                        WaveIcon(
                            icon = WaveIcons.Tune,
                            contentDescription = "Audio, sous-titres et vitesse",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (playbackSpeed != 1.0f) "${playbackSpeed}x" else "Options",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                HorizontalFloatingToolbar(
                    expanded = true,
                    colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
                    modifier = Modifier.align(Alignment.Center)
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

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    @Suppress("DEPRECATION")
                    Slider(
                        value = if (durationMs > 0L) {
                            (displayedPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                        } else {
                            0f
                        },
                        onValueChange = { factor ->
                            if (durationMs > 0L) {
                                isScrubbing = true
                                scrubPositionMs = (factor * durationMs).toLong().coerceIn(0L, durationMs)
                                interactionNonce++
                            }
                        },
                        onValueChangeFinished = {
                            if (isScrubbing) {
                                exoPlayer.seekTo(scrubPositionMs)
                                currentPositionMs = scrubPositionMs
                                isScrubbing = false
                                interactionNonce++
                            }
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = Color.White.copy(alpha = 0.28f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .tvFocusOutline(shape = RoundedCornerShape(10.dp), focusedScale = 1.01f)
                            .onPreviewKeyEvent { keyEvent ->
                                if (isTv && keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                                    when (keyEvent.nativeKeyEvent.keyCode) {
                                        KeyEvent.KEYCODE_DPAD_LEFT -> {
                                            seekBy(-10_000L)
                                            true
                                        }

                                        KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                            seekBy(10_000L)
                                            true
                                        }

                                        else -> false
                                    }
                                } else {
                                    false
                                }
                            }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${formatMediaTime(displayedPositionMs)} / ${formatMediaTime(durationMs)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )

                        if (data.nextEpisode != null) {
                            FilledTonalButton(
                                onClick = {
                                    persistProgressionNow()
                                    onNext(data.nextEpisode.id)
                                },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = Color.White.copy(alpha = 0.18f),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier.tvFocusOutline(shape = CircleShape)
                            ) {
                                Text("Épisode suivant")
                                Spacer(modifier = Modifier.width(4.dp))
                                WaveIcon(WaveIcons.SkipNext, contentDescription = null)
                            }
                        }
                    }
                }
            }
        }

        if (activeChapter != null && playerError == null) {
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
            visible = showSettingsDialog,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            PlayerSettingsSidePanel(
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
                    videoTracks = extractVideoTrackOptions(exoPlayer.currentTracks, lockedVideoCodecGroup, hasManualQualityLock)
                },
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
                    videoTracks = extractVideoTrackOptions(exoPlayer.currentTracks, lockedVideoCodecGroup, hasManualQualityLock)
                    videoCodecs = extractVideoCodecOptions(exoPlayer.currentTracks, lockedVideoCodecGroup)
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
                    showSettingsDialog = false
                    interactionNonce++
                }
            )
        }
    }
}
