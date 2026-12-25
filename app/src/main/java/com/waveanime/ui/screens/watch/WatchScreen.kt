package com.waveanime.ui.screens.watch

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.ActivityInfo
import android.view.KeyEvent
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import androidx.media3.ui.PlayerView
import com.waveanime.data.api.ApiClient
import com.waveanime.data.model.EpisodeDetailResponse
import com.waveanime.data.model.UserPreferences
import com.waveanime.data.player.AbrStrategy
import com.waveanime.data.player.PlayerDevConfig
import com.waveanime.data.player.PlayerDevPrefs
import com.waveanime.data.player.VideoCodecPreference
import com.waveanime.data.util.MediaUrl
import com.waveanime.ui.theme.WaveIcon
import com.waveanime.ui.theme.WaveIcons
import com.waveanime.ui.util.rememberIsTv
import com.waveanime.ui.util.tvClickable
import com.waveanime.ui.util.tvFocusOutline
import kotlinx.coroutines.delay
import java.util.Locale

private val PLAYBACK_SPEEDS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
private val MAX_BITRATE_OPTIONS_KBPS: List<Pair<Int?, String>> = listOf(
    null to "Illimité",
    1_500 to "1.5 Mbps",
    3_000 to "3 Mbps",
    6_000 to "6 Mbps",
    12_000 to "12 Mbps"
)

private data class TrackOption(
    val label: String,
    val isSelected: Boolean,
    val trackGroup: TrackGroup?,
    val trackIndex: Int,
    val subtitle: String? = null,
    val sortKey: Long = 0L,
)

private data class PlayerStatsSnapshot(
    val episodeId: String = "",
    val manifestUrl: String = "",
    val resolutionFps: String = "—",
    val videoCodec: String = "—",
    val videoBitrate: String = "—",
    val videoRepId: String = "—",
    val videoDecoder: String = "—",
    val framesInfo: String = "—",
    val audioInfo: String = "—",
    val audioDecoder: String = "—",
    val bandwidthEstimate: String = "—",
    val bufferAheadSec: Float = 0f,
    val dashMode: String = "Auto (ABR)"
)

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WatchScreen(
    episodeId: String,
    userPreferences: UserPreferences? = null,
    isSignedIn: Boolean = false,
    onBackClick: () -> Unit,
    onNextEpisodeClick: (String) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity

    var episodeData by remember { mutableStateOf<EpisodeDetailResponse?>(null) }
    var isLoadingData by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var retryCounter by remember { mutableIntStateOf(0) }

    LaunchedEffect(episodeId, retryCounter) {
        episodeData = null
        isLoadingData = true
        errorMessage = null
        try {
            episodeData = ApiClient.getEpisodeDetail(episodeId)
        } catch (e: Exception) {
            errorMessage = ApiClient.toUserMessage(e)
        } finally {
            isLoadingData = false
        }
    }

    DisposableEffect(Unit) {
        val originalOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        activity?.window?.let { window ->
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        onDispose {
            activity?.requestedOrientation = originalOrientation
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
        when {
            isLoadingData -> {
                BackHandler(onBack = onBackClick)
                ContainedLoadingIndicator(modifier = Modifier.align(Alignment.Center))
            }

            errorMessage != null -> {
                BackHandler(onBack = onBackClick)
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    WaveIcon(
                        icon = WaveIcons.Error,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = errorMessage!!,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(
                            onClick = onBackClick,
                            modifier = Modifier.tvFocusOutline(shape = CircleShape)
                        ) {
                            Text("Retour", color = Color.White)
                        }
                        Button(
                            onClick = { retryCounter++ },
                            modifier = Modifier.tvFocusOutline(shape = CircleShape)
                        ) {
                            Text("Réessayer")
                        }
                    }
                }
            }

            episodeData != null -> {
                key(episodeData!!.episode.id) {
                    PlayerContainer(
                        data = episodeData!!,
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
    var hasManualVideoLock by remember { mutableStateOf(false) }
    var audioTracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var subtitleTracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }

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
                trackSelectionParameters = applyDevTrackSelection(
                    base = trackSelectionParameters,
                    config = PlayerDevPrefs.config.value,
                    keepManualVideoOverride = false
                )
                val mediaItem = MediaItem.Builder()
                    .setUri(MediaUrl.manifest(episode.id))
                    .setMimeType(MimeTypes.APPLICATION_MPD)
                    .build()

                setMediaItem(mediaItem)
                prepare()
                playWhenReady = true
            }
    }

    // Re-apply DASH codec / ABR / bitrate cap live whenever Dev settings change
    LaunchedEffect(exoPlayer, devConfig.preferredCodec, devConfig.abrStrategy, devConfig.maxBitrateKbps) {
        exoPlayer.trackSelectionParameters = applyDevTrackSelection(
            base = exoPlayer.trackSelectionParameters,
            config = devConfig,
            keepManualVideoOverride = hasManualVideoLock
        )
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
                    showControls = true
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                videoTracks = extractVideoTrackOptions(tracks, hasManualVideoLock)
                audioTracks = extractTrackOptions(tracks, C.TRACK_TYPE_AUDIO, includeOffOption = false)
                subtitleTracks = extractTrackOptions(tracks, C.TRACK_TYPE_TEXT, includeOffOption = true)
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
            exoPlayer.removeListener(listener)
            exoPlayer.removeAnalyticsListener(analyticsListener)
            exoPlayer.release()
        }
    }

    // Poll live Stats for Nerds every 500ms only while HUD is enabled
    LaunchedEffect(exoPlayer, devConfig.statsForNerds, devConfig, hasManualVideoLock, videoDecoderName, audioDecoderName) {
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
                if (hasManualVideoLock) {
                    append("Verrouillé")
                } else {
                    append(devConfig.abrStrategy.label)
                    if (devConfig.preferredCodec != VideoCodecPreference.AUTO) {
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
    val skipSegment = remember(currentSec, episode) {
        when {
            episode.prevStart != null && episode.prevEnd != null &&
                currentSec >= episode.prevStart && currentSec < episode.prevEnd ->
                "Passer le récap" to episode.prevEnd

            episode.opStart != null && episode.opEnd != null &&
                currentSec >= episode.opStart && currentSec < episode.opEnd ->
                "Passer l'intro" to episode.opEnd

            episode.edStart != null && episode.edEnd != null &&
                currentSec >= episode.edStart && currentSec < episode.edEnd ->
                "Passer l'outro" to episode.edEnd

            else -> null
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

        // MD3E morphing buffering indicator
        if (isBuffering && playerError == null) {
            ContainedLoadingIndicator(modifier = Modifier.align(Alignment.Center))
        }

        // Brief seek feedback badge (-10s / +10s)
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

        // Playback error overlay
        if (playerError != null) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                shape = MaterialTheme.shapes.extraLarge
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    WaveIcon(
                        icon = WaveIcons.Error,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(text = playerError!!, color = MaterialTheme.colorScheme.onSurface)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(
                            onClick = onBack,
                            modifier = Modifier.tvFocusOutline(shape = CircleShape)
                        ) {
                            Text("Quitter")
                        }
                        Button(
                            onClick = {
                                playerError = null
                                isBuffering = true
                                exoPlayer.prepare()
                                exoPlayer.play()
                            },
                            modifier = Modifier.tvFocusOutline(shape = CircleShape)
                        ) {
                            Text("Réessayer")
                        }
                    }
                }
            }
        }

        // Controls overlay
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
                // Top bar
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
                        WaveIcon(
                            icon = WaveIcons.ArrowBack,
                            contentDescription = "Retour"
                        )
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

                // MD3E HorizontalFloatingToolbar for transport controls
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

                // Bottom bar (progress slider + time + next episode)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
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
                                onClick = { onNext(data.nextEpisode.id) },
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

        // Skip Recap / OP / ED pill button
        if (skipSegment != null && playerError == null) {
            val (label, targetSeconds) = skipSegment
            Button(
                onClick = {
                    val targetMs = (targetSeconds * 1000.0).toLong().coerceAtLeast(0L)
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
                Text(text = label, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.width(4.dp))
                WaveIcon(WaveIcons.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }

        // Live "Stats for Nerds" HUD overlay (stays visible even when player controls auto-hide)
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
                activeVideoSummary = remember(statsSnapshot.resolutionFps, statsSnapshot.videoCodec, hasManualVideoLock, videoTracks) {
                    val selected = videoTracks.firstOrNull { it.isSelected }
                    if (hasManualVideoLock && selected != null) {
                        selected.label.substringBefore(" • ") + selected.label.substringAfter(" • ", "").let {
                            if (it.isNotBlank()) " • ${it.substringBefore(" • ")}" else ""
                        }
                    } else {
                        val vf = exoPlayer.videoFormat
                        val autoDetail = if (vf != null && vf.height > 0) {
                            "${vf.height}p • ${shortCodecName(vf.sampleMimeType, vf.codecs)}"
                        } else {
                            null
                        }
                        if (autoDetail != null) "Auto ($autoDetail)" else "Auto"
                    }
                },
                audioTracks = audioTracks,
                subtitleTracks = subtitleTracks,
                currentSpeed = playbackSpeed,
                devConfig = devConfig,
                isTv = isTv,
                onSelectVideo = { option ->
                    if (option.trackGroup == null) {
                        hasManualVideoLock = false
                        exoPlayer.trackSelectionParameters = applyDevTrackSelection(
                            base = exoPlayer.trackSelectionParameters,
                            config = devConfig,
                            keepManualVideoOverride = false
                        )
                    } else {
                        hasManualVideoLock = true
                        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                            .buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
                            .setOverrideForType(TrackSelectionOverride(option.trackGroup, option.trackIndex))
                            .build()
                    }
                    videoTracks = extractVideoTrackOptions(exoPlayer.currentTracks, hasManualVideoLock)
                },
                onSelectAudio = { option ->
                    option.trackGroup?.let { group ->
                        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                            .buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                            .setOverrideForType(TrackSelectionOverride(group, option.trackIndex))
                            .build()
                    }
                },
                onSelectSubtitle = { option ->
                    val builder = exoPlayer.trackSelectionParameters.buildUpon()
                    if (option.trackGroup == null) {
                        builder
                            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    } else {
                        builder
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                            .setOverrideForType(TrackSelectionOverride(option.trackGroup, option.trackIndex))
                    }
                    exoPlayer.trackSelectionParameters = builder.build()
                },
                onSelectSpeed = { speed ->
                    playbackSpeed = speed
                    exoPlayer.setPlaybackSpeed(speed)
                },
                onToggleStats = { PlayerDevPrefs.setStatsForNerds(it) },
                onSelectPreferredCodec = { codec ->
                    hasManualVideoLock = false
                    PlayerDevPrefs.setPreferredCodec(codec)
                },
                onSelectAbrStrategy = { strategy ->
                    hasManualVideoLock = false
                    PlayerDevPrefs.setAbrStrategy(strategy)
                },
                onSelectMaxBitrate = { kbps ->
                    hasManualVideoLock = false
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

@Composable
private fun StatsForNerdsOverlay(
    stats: PlayerStatsSnapshot,
    onCopy: () -> Unit,
    onClose: () -> Unit
) {
    Surface(
        color = Color.Black.copy(alpha = 0.80f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        modifier = Modifier.widthIn(min = 270.dp, max = 370.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "STATS FOR NERDS",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = onCopy,
                        modifier = Modifier.size(26.dp)
                    ) {
                        WaveIcon(
                            icon = WaveIcons.ContentCopy,
                            contentDescription = "Copier les stats",
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(26.dp)
                    ) {
                        WaveIcon(
                            icon = WaveIcons.Close,
                            contentDescription = "Fermer Stats for Nerds",
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            StatLine("ID", "${stats.episodeId}  •  Rep: ${stats.videoRepId}")
            StatLine("DASH", stats.dashMode)
            StatLine("Vidéo", stats.resolutionFps)
            StatLine("Codec V", stats.videoCodec)
            StatLine("Débit V", stats.videoBitrate)
            StatLine("Décodeur V", stats.videoDecoder)
            StatLine("Frames", stats.framesInfo)
            StatLine("Audio", stats.audioInfo)
            StatLine("Décodeur A", stats.audioDecoder)
            StatLine("Bande pass.", stats.bandwidthEstimate)

            // Buffer ahead bar (0..30s visual scale)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = String.format(Locale.US, "Buffer %.1fs", stats.bufferAheadSec),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.5.sp,
                    color = Color.White.copy(alpha = 0.72f)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.18f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth((stats.bufferAheadSec / 30f).coerceIn(0f, 1f))
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "$label:",
            fontFamily = FontFamily.Monospace,
            fontSize = 10.5.sp,
            lineHeight = 14.sp,
            color = Color.White.copy(alpha = 0.62f),
            modifier = Modifier.width(74.dp)
        )
        Text(
            text = value,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.5.sp,
            lineHeight = 14.sp,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

private enum class PlayerSettingsPage(val title: String) {
    ROOT("Paramètres"),
    QUALITY("Qualité"),
    AUDIO("Audio"),
    SUBTITLES("Sous-titres"),
    SPEED("Vitesse de lecture"),
    DEV("Options développeur"),
    DEV_CODEC("Codec vidéo préféré"),
    DEV_ABR("Stratégie ABR"),
    DEV_BITRATE("Plafond débit vidéo")
}

@Composable
private fun PlayerSettingsSidePanel(
    videoTracks: List<TrackOption>,
    activeVideoSummary: String,
    audioTracks: List<TrackOption>,
    subtitleTracks: List<TrackOption>,
    currentSpeed: Float,
    devConfig: PlayerDevConfig,
    isTv: Boolean,
    onSelectVideo: (TrackOption) -> Unit,
    onSelectAudio: (TrackOption) -> Unit,
    onSelectSubtitle: (TrackOption) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onToggleStats: (Boolean) -> Unit,
    onSelectPreferredCodec: (VideoCodecPreference) -> Unit,
    onSelectAbrStrategy: (AbrStrategy) -> Unit,
    onSelectMaxBitrate: (Int?) -> Unit,
    onCopyDebugInfo: () -> Unit,
    onDismiss: () -> Unit
) {
    var currentPage by remember { mutableStateOf(PlayerSettingsPage.ROOT) }
    val firstItemFocusRequester = remember { FocusRequester() }

    fun navigateBack() {
        currentPage = when (currentPage) {
            PlayerSettingsPage.ROOT -> {
                onDismiss()
                return
            }

            PlayerSettingsPage.DEV_CODEC,
            PlayerSettingsPage.DEV_ABR,
            PlayerSettingsPage.DEV_BITRATE -> PlayerSettingsPage.DEV

            else -> PlayerSettingsPage.ROOT
        }
    }

    BackHandler(onBack = ::navigateBack)

    LaunchedEffect(currentPage, isTv) {
        if (isTv) {
            try {
                firstItemFocusRequester.requestFocus()
            } catch (_: Exception) {
            }
        }
    }

    val activeAudioLabel = audioTracks.firstOrNull { it.isSelected }?.label ?: "Par défaut"
    val activeSubtitleLabel = subtitleTracks.firstOrNull { it.isSelected }?.label ?: "Désactivés"
    val speedLabel = if (currentSpeed == 1.0f) "Normale" else "${currentSpeed}x"
    val bitrateCapLabel = MAX_BITRATE_OPTIONS_KBPS.firstOrNull { it.first == devConfig.maxBitrateKbps }?.second ?: "Illimité"

    Box(modifier = Modifier.fillMaxSize()) {
        // Translucent backdrop scrim: tap outside to close on mobile
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .then(
                    if (!isTv) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismiss
                        )
                    } else {
                        Modifier
                    }
                )
        )

        // YouTube-style floating right side panel (ideal for landscape mobile & Android TV)
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.97f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            shadowElevation = 16.dp,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(16.dp)
                .width(if (isTv) 370.dp else 332.dp)
                .fillMaxHeight()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Panel header (title + back arrow on sub-pages, close button on root)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (currentPage != PlayerSettingsPage.ROOT) {
                        IconButton(
                            onClick = ::navigateBack,
                            modifier = Modifier.tvFocusOutline(shape = CircleShape)
                        ) {
                            WaveIcon(WaveIcons.ArrowBack, contentDescription = "Retour")
                        }
                    } else {
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    Text(
                        text = currentPage.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.tvFocusOutline(shape = CircleShape)
                    ) {
                        WaveIcon(WaveIcons.Close, contentDescription = "Fermer")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                // Smooth drill-down transition between root menu & sub-menus
                AnimatedContent(
                    targetState = currentPage,
                    transitionSpec = {
                        val isGoingDeeper = targetState.ordinal > initialState.ordinal
                        if (isGoingDeeper) {
                            (slideInHorizontally { it / 4 } + fadeIn()) togetherWith
                                (slideOutHorizontally { -it / 4 } + fadeOut())
                        } else {
                            (slideInHorizontally { -it / 4 } + fadeIn()) togetherWith
                                (slideOutHorizontally { it / 4 } + fadeOut())
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    label = "YouTubeSettingsDrillDown"
                ) { page ->
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        when (page) {
                            PlayerSettingsPage.ROOT -> {
                                item(key = "root_quality") {
                                    YouTubeMenuRow(
                                        icon = WaveIcons.Tune,
                                        title = "Qualité",
                                        value = activeVideoSummary,
                                        modifier = Modifier.focusRequester(firstItemFocusRequester),
                                        onClick = { currentPage = PlayerSettingsPage.QUALITY }
                                    )
                                }
                                item(key = "root_audio") {
                                    YouTubeMenuRow(
                                        icon = WaveIcons.RecordVoiceOver,
                                        title = "Audio",
                                        value = activeAudioLabel,
                                        onClick = { currentPage = PlayerSettingsPage.AUDIO }
                                    )
                                }
                                item(key = "root_subtitles") {
                                    YouTubeMenuRow(
                                        icon = WaveIcons.Subtitles,
                                        title = "Sous-titres",
                                        value = activeSubtitleLabel,
                                        onClick = { currentPage = PlayerSettingsPage.SUBTITLES }
                                    )
                                }
                                item(key = "root_speed") {
                                    YouTubeMenuRow(
                                        icon = WaveIcons.FastForward,
                                        title = "Vitesse de lecture",
                                        value = speedLabel,
                                        onClick = { currentPage = PlayerSettingsPage.SPEED }
                                    )
                                }
                                item(key = "root_divider") {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                    )
                                }
                                item(key = "root_dev") {
                                    YouTubeMenuRow(
                                        icon = WaveIcons.Code,
                                        title = "Options développeur",
                                        value = if (devConfig.statsForNerds) "Stats ON" else "DASH & Stats",
                                        highlightValue = devConfig.statsForNerds,
                                        onClick = { currentPage = PlayerSettingsPage.DEV }
                                    )
                                }
                            }

                            PlayerSettingsPage.QUALITY -> {
                                if (videoTracks.isEmpty()) {
                                    item {
                                        Text(
                                            text = "Flux DASH adaptatif (Auto)",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                } else {
                                    items(videoTracks.indices.toList()) { idx ->
                                        val option = videoTracks[idx]
                                        SelectableOptionRow(
                                            label = option.label,
                                            subtitle = option.subtitle,
                                            selected = option.isSelected,
                                            modifier = if (idx == 0) Modifier.focusRequester(firstItemFocusRequester) else Modifier,
                                            onClick = {
                                                onSelectVideo(option)
                                                onDismiss()
                                            }
                                        )
                                    }
                                }
                            }

                            PlayerSettingsPage.AUDIO -> {
                                if (audioTracks.isEmpty()) {
                                    item {
                                        Text(
                                            text = "Piste audio par défaut",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                } else {
                                    items(audioTracks.indices.toList()) { idx ->
                                        val option = audioTracks[idx]
                                        SelectableOptionRow(
                                            label = option.label,
                                            selected = option.isSelected,
                                            modifier = if (idx == 0) Modifier.focusRequester(firstItemFocusRequester) else Modifier,
                                            onClick = {
                                                onSelectAudio(option)
                                                onDismiss()
                                            }
                                        )
                                    }
                                }
                            }

                            PlayerSettingsPage.SUBTITLES -> {
                                if (subtitleTracks.isEmpty()) {
                                    item {
                                        Text(
                                            text = "Aucun sous-titre disponible",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                } else {
                                    items(subtitleTracks.indices.toList()) { idx ->
                                        val option = subtitleTracks[idx]
                                        SelectableOptionRow(
                                            label = option.label,
                                            selected = option.isSelected,
                                            modifier = if (idx == 0) Modifier.focusRequester(firstItemFocusRequester) else Modifier,
                                            onClick = {
                                                onSelectSubtitle(option)
                                                onDismiss()
                                            }
                                        )
                                    }
                                }
                            }

                            PlayerSettingsPage.SPEED -> {
                                items(PLAYBACK_SPEEDS.indices.toList()) { idx ->
                                    val speed = PLAYBACK_SPEEDS[idx]
                                    val label = if (speed == 1.0f) "Normale (1x)" else "${speed}x"
                                    SelectableOptionRow(
                                        label = label,
                                        selected = currentSpeed == speed,
                                        modifier = if (idx == 0) Modifier.focusRequester(firstItemFocusRequester) else Modifier,
                                        onClick = {
                                            onSelectSpeed(speed)
                                            onDismiss()
                                        }
                                    )
                                }
                            }

                            PlayerSettingsPage.DEV -> {
                                item(key = "dev_stats") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .focusRequester(firstItemFocusRequester)
                                            .tvClickable(shape = RoundedCornerShape(14.dp)) {
                                                onToggleStats(!devConfig.statsForNerds)
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        WaveIcon(
                                            icon = WaveIcons.Info,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Stats for Nerds",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "HUD codec, débit, buffer & décodeur",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = devConfig.statsForNerds,
                                            onCheckedChange = onToggleStats
                                        )
                                    }
                                }
                                item(key = "dev_codec") {
                                    YouTubeMenuRow(
                                        icon = WaveIcons.Movie,
                                        title = "Codec vidéo préféré",
                                        value = devConfig.preferredCodec.label,
                                        onClick = { currentPage = PlayerSettingsPage.DEV_CODEC }
                                    )
                                }
                                item(key = "dev_abr") {
                                    YouTubeMenuRow(
                                        icon = WaveIcons.Tune,
                                        title = "Stratégie ABR",
                                        value = devConfig.abrStrategy.label,
                                        onClick = { currentPage = PlayerSettingsPage.DEV_ABR }
                                    )
                                }
                                item(key = "dev_bitrate") {
                                    YouTubeMenuRow(
                                        icon = WaveIcons.FastForward,
                                        title = "Plafond débit vidéo",
                                        value = bitrateCapLabel,
                                        onClick = { currentPage = PlayerSettingsPage.DEV_BITRATE }
                                    )
                                }
                                item(key = "dev_divider") {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                    )
                                }
                                item(key = "dev_copy") {
                                    YouTubeMenuRow(
                                        icon = WaveIcons.ContentCopy,
                                        title = "Copier les infos debug & MPD",
                                        value = null,
                                        showChevron = false,
                                        onClick = onCopyDebugInfo
                                    )
                                }
                            }

                            PlayerSettingsPage.DEV_CODEC -> {
                                items(VideoCodecPreference.entries.indices.toList()) { idx ->
                                    val codec = VideoCodecPreference.entries[idx]
                                    SelectableOptionRow(
                                        label = codec.label,
                                        subtitle = codec.mimeType ?: "Laisse ExoPlayer choisir le meilleur codec",
                                        selected = devConfig.preferredCodec == codec,
                                        modifier = if (idx == 0) Modifier.focusRequester(firstItemFocusRequester) else Modifier,
                                        onClick = {
                                            onSelectPreferredCodec(codec)
                                            currentPage = PlayerSettingsPage.DEV
                                        }
                                    )
                                }
                            }

                            PlayerSettingsPage.DEV_ABR -> {
                                items(AbrStrategy.entries.indices.toList()) { idx ->
                                    val strategy = AbrStrategy.entries[idx]
                                    SelectableOptionRow(
                                        label = strategy.label,
                                        selected = devConfig.abrStrategy == strategy,
                                        modifier = if (idx == 0) Modifier.focusRequester(firstItemFocusRequester) else Modifier,
                                        onClick = {
                                            onSelectAbrStrategy(strategy)
                                            currentPage = PlayerSettingsPage.DEV
                                        }
                                    )
                                }
                            }

                            PlayerSettingsPage.DEV_BITRATE -> {
                                items(MAX_BITRATE_OPTIONS_KBPS.indices.toList()) { idx ->
                                    val (kbps, label) = MAX_BITRATE_OPTIONS_KBPS[idx]
                                    SelectableOptionRow(
                                        label = label,
                                        selected = devConfig.maxBitrateKbps == kbps,
                                        modifier = if (idx == 0) Modifier.focusRequester(firstItemFocusRequester) else Modifier,
                                        onClick = {
                                            onSelectMaxBitrate(kbps)
                                            currentPage = PlayerSettingsPage.DEV
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun YouTubeMenuRow(
    @DrawableRes icon: Int,
    title: String,
    value: String?,
    modifier: Modifier = Modifier,
    highlightValue: Boolean = false,
    showChevron: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .tvClickable(shape = RoundedCornerShape(14.dp), onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        WaveIcon(
            icon = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (!value.isNullOrBlank()) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (highlightValue) FontWeight.Bold else FontWeight.Normal,
                color = if (highlightValue) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (showChevron) {
            WaveIcon(
                icon = WaveIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SelectableOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .tvClickable(shape = RoundedCornerShape(14.dp), onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (selected) {
            WaveIcon(
                icon = WaveIcons.Check,
                contentDescription = "Sélectionné",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        } else {
            Spacer(modifier = Modifier.size(18.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun applyDevTrackSelection(
    base: TrackSelectionParameters,
    config: PlayerDevConfig,
    keepManualVideoOverride: Boolean
): TrackSelectionParameters {
    val builder = base.buildUpon()
    if (!keepManualVideoOverride) {
        builder.clearOverridesOfType(C.TRACK_TYPE_VIDEO)
    }
    if (config.preferredCodec.mimeType != null) {
        builder.setPreferredVideoMimeType(config.preferredCodec.mimeType)
    } else {
        builder.setPreferredVideoMimeTypes()
    }
    builder.setForceHighestSupportedBitrate(config.abrStrategy == AbrStrategy.HIGHEST)
    builder.setForceLowestBitrate(config.abrStrategy == AbrStrategy.LOWEST)
    builder.setMaxVideoBitrate(
        config.maxBitrateKbps?.let { it * 1000 } ?: Int.MAX_VALUE
    )
    return builder.build()
}

private fun extractVideoTrackOptions(
    tracks: Tracks,
    hasManualVideoLock: Boolean
): List<TrackOption> {
    val items = mutableListOf<TrackOption>()

    tracks.groups
        .filter { it.type == C.TRACK_TYPE_VIDEO }
        .forEach { group ->
            for (i in 0 until group.length) {
                if (!group.isTrackSupported(i)) continue
                val format = group.getTrackFormat(i)
                val height = format.height.takeIf { it > 0 }
                val codec = shortCodecName(format.sampleMimeType, format.codecs)
                val bitrate = if (format.bitrate > 0) formatBitrate(format.bitrate.toLong()) else null
                val fps = if (format.frameRate > 0f) "${format.frameRate.toInt()} fps" else null
                val mainLabel = buildString {
                    append(if (height != null) "${height}p" else "Vidéo")
                    append(" • $codec")
                    if (bitrate != null) append(" • $bitrate")
                }
                val subParts = listOfNotNull(
                    if (format.width > 0 && format.height > 0) "${format.width}×${format.height}" else null,
                    fps,
                    format.codecs?.takeIf { it.isNotBlank() },
                    format.id?.takeIf { it.isNotBlank() }?.let { "id:$it" }
                )
                val sortKey = (height?.toLong() ?: 0L) * 100_000_000L + format.bitrate.coerceAtLeast(0).toLong()
                items.add(
                    TrackOption(
                        label = mainLabel,
                        subtitle = subParts.joinToString(" • ").takeIf { it.isNotBlank() },
                        isSelected = hasManualVideoLock && group.isTrackSelected(i),
                        trackGroup = group.mediaTrackGroup,
                        trackIndex = i,
                        sortKey = sortKey
                    )
                )
            }
        }

    items.sortByDescending { it.sortKey }
    if (items.isNotEmpty()) {
        items.add(
            0,
            TrackOption(
                label = "Auto (ABR)",
                subtitle = "Adaptation automatique selon le réseau",
                isSelected = !hasManualVideoLock,
                trackGroup = null,
                trackIndex = -1
            )
        )
    }
    return items
}

internal fun shortCodecName(mimeType: String?, codecs: String?): String {
    val c = codecs?.lowercase(Locale.US).orEmpty()
    return when {
        mimeType == MimeTypes.VIDEO_AV1 || c.startsWith("av01") -> "AV1"
        mimeType == MimeTypes.VIDEO_H265 || c.startsWith("hvc1") || c.startsWith("hev1") -> "HEVC"
        mimeType == MimeTypes.VIDEO_H264 || c.startsWith("avc1") -> "H.264"
        mimeType == MimeTypes.VIDEO_VP9 || c.startsWith("vp09") || c.startsWith("vp9") -> "VP9"
        mimeType == MimeTypes.AUDIO_OPUS || c.startsWith("opus") -> "Opus"
        mimeType == MimeTypes.AUDIO_AAC || c.startsWith("mp4a") -> "AAC"
        mimeType == MimeTypes.AUDIO_E_AC3 || mimeType == MimeTypes.AUDIO_E_AC3_JOC -> "E-AC-3"
        mimeType == MimeTypes.AUDIO_AC3 -> "AC-3"
        mimeType == MimeTypes.AUDIO_FLAC -> "FLAC"
        !mimeType.isNullOrBlank() -> mimeType.substringAfter('/').uppercase(Locale.US)
        else -> "—"
    }
}

internal fun formatBitrate(bps: Long): String {
    if (bps <= 0L) return "—"
    return if (bps >= 1_000_000L) {
        String.format(Locale.US, "%.2f Mbps", bps / 1_000_000.0)
    } else {
        "${bps / 1_000L} kbps"
    }
}

private fun formatDecoderLabel(decoderName: String): String {
    val isSoftware = decoderName.startsWith("c2.android.", ignoreCase = true) ||
        decoderName.startsWith("OMX.google.", ignoreCase = true) ||
        decoderName.contains("dav1d", ignoreCase = true) ||
        decoderName.contains("sw", ignoreCase = true)
    return "$decoderName (${if (isSoftware) "SW" else "HW"})"
}

private fun copyPlayerDebugStats(context: Context, stats: PlayerStatsSnapshot) {
    val text = buildString {
        appendLine("WaveAnime Player Debug")
        appendLine("Episode: ${stats.episodeId} (Rep: ${stats.videoRepId})")
        appendLine("Manifest: ${stats.manifestUrl}")
        appendLine("DASH: ${stats.dashMode}")
        appendLine("Video: ${stats.resolutionFps} | ${stats.videoCodec} | ${stats.videoBitrate}")
        appendLine("Video Decoder: ${stats.videoDecoder} | ${stats.framesInfo}")
        appendLine("Audio: ${stats.audioInfo} | Decoder: ${stats.audioDecoder}")
        appendLine(String.format(Locale.US, "Bandwidth: %s | Buffer: %.1fs", stats.bandwidthEstimate, stats.bufferAheadSec))
    }
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText("WaveAnime Debug", text))
    Toast.makeText(context, "Infos debug copiées", Toast.LENGTH_SHORT).show()
}

private fun extractTrackOptions(
    tracks: Tracks,
    trackType: Int,
    includeOffOption: Boolean
): List<TrackOption> {
    val result = mutableListOf<TrackOption>()
    var anySelected = false

    tracks.groups
        .filter { it.type == trackType }
        .forEach { group ->
            for (i in 0 until group.length) {
                if (!group.isTrackSupported(i)) continue
                val format = group.getTrackFormat(i)
                val selected = group.isTrackSelected(i)
                if (selected) anySelected = true

                val label = formatTrackLabel(format.language, format.label, result.size + 1)
                result.add(
                    TrackOption(
                        label = label,
                        isSelected = selected,
                        trackGroup = group.mediaTrackGroup,
                        trackIndex = i
                    )
                )
            }
        }

    if (includeOffOption && result.isNotEmpty()) {
        result.add(
            0,
            TrackOption(
                label = "Désactivés",
                isSelected = !anySelected,
                trackGroup = null,
                trackIndex = -1
            )
        )
    }

    return result
}

internal fun formatTrackLabel(language: String?, label: String?, fallbackIndex: Int): String {
    val langName = when (language?.lowercase(Locale.US)) {
        "jpn", "ja" -> "Japonais (VO)"
        "fra", "fre", "fr" -> "Français"
        "eng", "en" -> "Anglais"
        "spa", "es" -> "Espagnol"
        "deu", "ger", "de" -> "Allemand"
        "ita", "it" -> "Italien"
        null, "", "und" -> null
        else -> language.uppercase(Locale.US)
    }
    return when {
        langName != null && !label.isNullOrBlank() && !label.equals(langName, ignoreCase = true) ->
            "$langName • $label"
        langName != null -> langName
        !label.isNullOrBlank() -> label
        else -> "Piste $fallbackIndex"
    }
}

internal fun formatMediaTime(millis: Long): String {
    val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
