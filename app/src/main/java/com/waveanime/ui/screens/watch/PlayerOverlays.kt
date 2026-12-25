package com.waveanime.ui.screens.watch

import android.view.KeyEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.waveanime.data.model.NextEpisodeInfo
import com.waveanime.data.util.MediaUrl
import com.waveanime.ui.components.WaveAsyncImage
import com.waveanime.ui.theme.WaveIcon
import com.waveanime.ui.theme.WaveIcons
import com.waveanime.ui.util.tvFocusOutline

/**
 * Progress slider enhanced with visual Recap / Opening / Ending chapter markers
 * (mirrors WavePlayer web Progress.jsx) and smooth TV D-Pad Left/Right scrubbing.
 */
@Composable
internal fun ChapterSeekBar(
    positionMs: Long,
    durationMs: Long,
    chapters: List<ChapterMarker>,
    isTv: Boolean,
    onScrub: (Long) -> Unit,
    onScrubFinished: () -> Unit,
    onSeekStep: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val fraction = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val openingColor = MaterialTheme.colorScheme.tertiary
    val endingColor = MaterialTheme.colorScheme.secondary
    val recapColor = MaterialTheme.colorScheme.primaryContainer

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        // Subtle chapter segments aligned with the Slider track
        if (chapters.isNotEmpty()) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp)
                    .height(6.dp)
            ) {
                val trackHeight = size.height
                chapters.forEach { marker ->
                    val left = size.width * marker.startFraction
                    val width = (size.width * (marker.endFraction - marker.startFraction)).coerceAtLeast(4f)
                    val color = when (marker.type) {
                        SkipChapterType.OPENING -> openingColor.copy(alpha = 0.85f)
                        SkipChapterType.ENDING -> endingColor.copy(alpha = 0.85f)
                        SkipChapterType.RECAP -> recapColor.copy(alpha = 0.85f)
                    }
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(left, 0f),
                        size = Size(width, trackHeight),
                        cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f)
                    )
                }
            }
        }

        @Suppress("DEPRECATION")
        Slider(
            value = fraction,
            onValueChange = { factor ->
                if (durationMs > 0L) {
                    onScrub((factor * durationMs).toLong().coerceIn(0L, durationMs))
                }
            },
            onValueChangeFinished = onScrubFinished,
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
                                onSeekStep(-10_000L)
                                true
                            }

                            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                onSeekStep(10_000L)
                                true
                            }

                            else -> false
                        }
                    } else {
                        false
                    }
                }
        )
    }
}

/**
 * Floating "À suivre..." Next Episode card with a 5-second countdown progress ring
 * (mirrors WavePlayer web Layers.jsx).
 */
@Composable
internal fun NextEpisodeCountdownCard(
    serieId: String,
    nextEpisode: NextEpisodeInfo,
    secondsRemaining: Int,
    countdownProgress: Float,
    isTv: Boolean,
    onPlayNext: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val playFocus = remember { FocusRequester() }
    LaunchedEffect(isTv) {
        if (isTv) {
            runCatching { playFocus.requestFocus() }
        }
    }

    val ringColor = MaterialTheme.colorScheme.primary
    val titleText = nextEpisode.title?.takeIf { it.isNotBlank() }?.let {
        "S${nextEpisode.seasonNumber} Ép. ${nextEpisode.formattedNumber} — $it"
    } ?: "Saison ${nextEpisode.seasonNumber} • Épisode ${nextEpisode.formattedNumber}"

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.95f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        shadowElevation = 12.dp,
        modifier = modifier.widthIn(min = 290.dp, max = 380.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(104.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    WaveAsyncImage(
                        url = MediaUrl.thumbnail(nextEpisode.id, serieId, nextEpisode.hasThumbnail),
                        contentDescription = titleText,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.42f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(modifier = Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                                drawArc(
                                    color = Color.White.copy(alpha = 0.25f),
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = stroke
                                )
                                drawArc(
                                    color = ringColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f * countdownProgress.coerceIn(0f, 1f),
                                    useCenter = false,
                                    style = stroke
                                )
                            }
                            WaveIcon(
                                icon = WaveIcons.SkipNext,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = if (secondsRemaining > 0) "À suivre dans ${secondsRemaining}s" else "À suivre...",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (nextEpisode.duration > 0.0) {
                        Text(
                            text = "${(nextEpisode.duration / 60.0).toInt()} min",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .tvFocusOutline(shape = CircleShape)
                ) {
                    Text("Annuler")
                }
                Button(
                    onClick = onPlayNext,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1.2f)
                        .focusRequester(playFocus)
                        .tvFocusOutline(shape = CircleShape)
                ) {
                    WaveIcon(WaveIcons.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Regarder", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * Compact translucent HUD pill for gesture & playback feedback (2x speed, brightness, volume, seek).
 */
@Composable
internal fun GestureFeedbackPill(
    text: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.Black.copy(alpha = 0.78f),
        contentColor = Color.White,
        shape = CircleShape,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        modifier = modifier
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
        )
    }
}
