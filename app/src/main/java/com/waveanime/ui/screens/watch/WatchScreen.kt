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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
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
import androidx.media3.ui.PlayerView
import com.waveanime.data.api.ApiClient
import com.waveanime.data.model.EpisodeDetailResponse
import com.waveanime.data.util.MediaUrl
import com.waveanime.ui.util.rememberIsTv
import com.waveanime.ui.util.tvClickable
import com.waveanime.ui.util.tvFocusOutline
import kotlinx.coroutines.delay
import java.util.Locale

private val PLAYBACK_SPEEDS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

private data class TrackOption(
    val label: String,
    val isSelected: Boolean,
    val trackGroup: TrackGroup?,
    val trackIndex: Int,
)

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WatchScreen(
    episodeId: String,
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
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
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
    var audioTracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var subtitleTracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }

    val rootFocusRequester = remember { FocusRequester() }
    val playPauseFocusRequester = remember { FocusRequester() }

    val exoPlayer = remember(episode.id) {
        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)

        ExoPlayer.Builder(context, renderersFactory).build().apply {
            val mediaItem = MediaItem.Builder()
                .setUri(MediaUrl.manifest(episode.id))
                .setMimeType(MimeTypes.APPLICATION_MPD)
                .build()

            setMediaItem(mediaItem)
            prepare()
            playWhenReady = true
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
                audioTracks = extractTrackOptions(tracks, C.TRACK_TYPE_AUDIO, includeOffOption = false)
                subtitleTracks = extractTrackOptions(tracks, C.TRACK_TYPE_TEXT, includeOffOption = true)
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                playerError = "Impossible de lire la vidéo (${error.errorCodeName})"
                showControls = true
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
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
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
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
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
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
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Audio, sous-titres et vitesse",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (playbackSpeed != 1.0f) "${playbackSpeed}x" else "Audio / ST",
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
                        Icon(
                            imageVector = Icons.Rounded.Replay10,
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
                        Icon(
                            imageVector = when {
                                isEnded -> Icons.Rounded.Replay
                                isPlaying -> Icons.Rounded.Pause
                                else -> Icons.Rounded.PlayArrow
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
                        Icon(
                            imageVector = Icons.Rounded.Forward10,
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
                                Icon(Icons.Rounded.SkipNext, contentDescription = null)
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
                Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }

        if (showSettingsDialog) {
            PlayerSettingsDialog(
                audioTracks = audioTracks,
                subtitleTracks = subtitleTracks,
                currentSpeed = playbackSpeed,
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
                onDismiss = {
                    showSettingsDialog = false
                    interactionNonce++
                }
            )
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PlayerSettingsDialog(
    audioTracks: List<TrackOption>,
    subtitleTracks: List<TrackOption>,
    currentSpeed: Float,
    onSelectAudio: (TrackOption) -> Unit,
    onSelectSubtitle: (TrackOption) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Audio", "Sous-titres", "Vitesse")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Options de lecture",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 270.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // MD3E Connected Button Group for settings categories
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
                ) {
                    tabs.forEachIndexed { index, title ->
                        val shapes = when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            tabs.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        }
                        FilledTonalToggleButton(
                            checked = selectedTab == index,
                            onCheckedChange = { if (it) selectedTab = index },
                            shapes = shapes,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .tvFocusOutline(shape = RoundedCornerShape(14.dp), focusedScale = 1.03f)
                        ) {
                            Text(
                                text = title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    when (selectedTab) {
                        0 -> {
                            if (audioTracks.isEmpty()) {
                                item {
                                    Text(
                                        text = "Piste audio par défaut",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            } else {
                                items(audioTracks) { option ->
                                    SelectableOptionRow(
                                        label = option.label,
                                        selected = option.isSelected,
                                        onClick = {
                                            onSelectAudio(option)
                                            onDismiss()
                                        }
                                    )
                                }
                            }
                        }

                        1 -> {
                            if (subtitleTracks.isEmpty()) {
                                item {
                                    Text(
                                        text = "Aucun sous-titre disponible",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            } else {
                                items(subtitleTracks) { option ->
                                    SelectableOptionRow(
                                        label = option.label,
                                        selected = option.isSelected,
                                        onClick = {
                                            onSelectSubtitle(option)
                                            onDismiss()
                                        }
                                    )
                                }
                            }
                        }

                        2 -> {
                            items(PLAYBACK_SPEEDS) { speed ->
                                val label = if (speed == 1.0f) "Normale (1x)" else "${speed}x"
                                SelectableOptionRow(
                                    label = label,
                                    selected = currentSpeed == speed,
                                    onClick = {
                                        onSelectSpeed(speed)
                                        onDismiss()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.tvFocusOutline(shape = CircleShape)
            ) {
                Text("Fermer")
            }
        }
    )
}

@Composable
private fun SelectableOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tvClickable(shape = RoundedCornerShape(14.dp), onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Sélectionné",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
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
