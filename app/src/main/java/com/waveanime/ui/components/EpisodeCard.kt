package com.waveanime.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.waveanime.data.model.EpisodeInfo
import com.waveanime.data.model.ReleasedEpisodeItem
import com.waveanime.data.model.ResumeItem
import com.waveanime.data.util.DateFormatters
import com.waveanime.data.util.MediaUrl
import com.waveanime.ui.theme.WaveIcon
import com.waveanime.ui.theme.WaveIcons
import com.waveanime.ui.util.rememberIsTv
import com.waveanime.ui.util.tvClickable
import com.waveanime.ui.util.tvCombinedClickable
import com.waveanime.ui.util.tvFocusOutline

data class EpisodeCardData(
    val id: String,
    val serieId: String,
    val serieTitle: String,
    val episodeTitle: String?,
    val seasonNumber: Int,
    val formattedNumber: String,
    val hasThumbnail: Boolean,
    val durationSeconds: Double,
    val progressSeconds: Double? = null,
    val views: Long? = null,
    val releasedTimestamp: Long? = null,
    val recentEpisodeCount: Int? = null,
    val estimatedReleaseTimestamp: Long? = null,
) {
    val hasProgress: Boolean
        get() = (progressSeconds ?: 0.0) > 0.0 && durationSeconds > 0.0

    val progressFraction: Float
        get() = if (hasProgress) {
            ((progressSeconds ?: 0.0) / durationSeconds).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }

    val cleanEpisodeTitle: String?
        get() = episodeTitle?.trim()?.takeIf {
            it.isNotBlank() && !it.equals("Épisode $formattedNumber", ignoreCase = true)
        }
}

fun ReleasedEpisodeItem.toEpisodeCardData(): EpisodeCardData = EpisodeCardData(
    id = id,
    serieId = serieId,
    serieTitle = serieTitle,
    episodeTitle = title,
    seasonNumber = seasonNumber,
    formattedNumber = formattedNumber,
    hasThumbnail = hasThumbnail,
    durationSeconds = duration,
    releasedTimestamp = releasedTimestamp,
    recentEpisodeCount = recentEpisodeCount,
    estimatedReleaseTimestamp = estimatedReleaseTimestamp
)

fun ResumeItem.toEpisodeCardData(): EpisodeCardData = EpisodeCardData(
    id = id,
    serieId = serieId,
    serieTitle = serieTitle,
    episodeTitle = title,
    seasonNumber = seasonNumber,
    formattedNumber = formattedNumber,
    hasThumbnail = hasThumbnail,
    durationSeconds = duration,
    progressSeconds = progressTime
)

fun EpisodeInfo.toEpisodeCardData(serieTitle: String): EpisodeCardData = EpisodeCardData(
    id = id,
    serieId = serieId,
    serieTitle = serieTitle,
    episodeTitle = title,
    seasonNumber = seasonNumber,
    formattedNumber = formattedNumber,
    hasThumbnail = hasThumbnail,
    durationSeconds = duration,
    progressSeconds = progressTime,
    views = views,
    releasedTimestamp = releasedTimestamp
)

internal fun formatEpisodeDuration(seconds: Double): String {
    val totalMin = (seconds / 60.0).toInt()
    if (totalMin <= 0) return ""
    val hours = totalMin / 60
    val mins = totalMin % 60
    return if (hours > 0) {
        if (mins > 0) "${hours}h ${mins}min" else "${hours}h"
    } else {
        "$totalMin min"
    }
}

internal fun formatProgressMinutes(progressSeconds: Double, durationSeconds: Double): String {
    val totalMin = (durationSeconds / 60.0).toInt().coerceAtLeast(1)
    val watchedMin = (progressSeconds / 60.0).toInt().coerceIn(0, totalMin)
    return "$watchedMin sur $totalMin min"
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EpisodeCard(
    episode: EpisodeCardData,
    onPlayClick: () -> Unit,
    modifier: Modifier = Modifier,
    onSeriesClick: (() -> Unit)? = null,
    showSeriesTitleAsPrimary: Boolean = true,
    showReleaseHour: Boolean = false,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isTv = rememberIsTv()

    var showContextMenu by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }

    val cardShape = RoundedCornerShape(18.dp)
    val thumbShape = RoundedCornerShape(14.dp)

    fun openContextMenu() {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        showContextMenu = true
    }

    if (isTv) {
        // Android TV vertical card (Web desktop-inspired: large 16:9 thumbnail on top, metadata below)
        Column(
            modifier = modifier
                .tvCombinedClickable(
                    shape = cardShape,
                    focusedScale = 1.04f,
                    onClick = onPlayClick,
                    onLongClick = { openContextMenu() }
                )
                .padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EpisodeThumbnailBox(
                episode = episode,
                showSeriesTitleAsPrimary = showSeriesTitleAsPrimary,
                thumbShape = thumbShape,
                isLargeThumb = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (showSeriesTitleAsPrimary) {
                    Text(
                        text = episode.serieTitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Saison ${episode.seasonNumber} • Épisode ${episode.formattedNumber}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (showReleaseHour && episode.releasedTimestamp != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = DateFormatters.formatReleaseHour(episode.releasedTimestamp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                } else {
                    val metaLine = remember(episode.views, episode.releasedTimestamp) {
                        buildList {
                            episode.views?.takeIf { it > 0L }?.let { v ->
                                add("$v vue${if (v > 1L) "s" else ""}")
                            }
                            episode.releasedTimestamp?.let { ts ->
                                add(DateFormatters.formatRelativeAge(ts))
                            }
                        }.joinToString(" • ")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "S${episode.seasonNumber} E${episode.formattedNumber}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        if (metaLine.isNotBlank()) {
                            Text(
                                text = metaLine,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        text = episode.cleanEpisodeTitle ?: "Épisode ${episode.formattedNumber}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        minLines = 2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    } else {
        // Mobile horizontal card (thumbnail on the left, metadata & overflow menu on the right)
        Card(
            shape = cardShape,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ),
            modifier = modifier.tvCombinedClickable(
                shape = cardShape,
                focusedScale = 1.02f,
                onClick = onPlayClick,
                onLongClick = { openContextMenu() }
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                EpisodeThumbnailBox(
                    episode = episode,
                    showSeriesTitleAsPrimary = showSeriesTitleAsPrimary,
                    thumbShape = thumbShape,
                    isLargeThumb = false,
                    modifier = Modifier
                        .width(146.dp)
                        .aspectRatio(16f / 9f)
                )

                // Right metadata column
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (showSeriesTitleAsPrimary) {
                        Text(
                            text = episode.serieTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Saison ${episode.seasonNumber} • Épisode ${episode.formattedNumber}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (showReleaseHour && episode.releasedTimestamp != null) {
                            Text(
                                text = DateFormatters.formatReleaseHour(episode.releasedTimestamp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    } else {
                        Text(
                            text = "S${episode.seasonNumber} E${episode.formattedNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Text(
                            text = episode.cleanEpisodeTitle ?: "Épisode ${episode.formattedNumber}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val metaLine = remember(episode.views, episode.releasedTimestamp, episode.durationSeconds) {
                            val parts = buildList {
                                episode.views?.takeIf { it > 0L }?.let { v ->
                                    add("$v vue${if (v > 1L) "s" else ""}")
                                }
                                episode.releasedTimestamp?.let { ts ->
                                    add(DateFormatters.formatRelativeAge(ts))
                                }
                            }
                            if (parts.isNotEmpty()) {
                                parts.joinToString(" • ")
                            } else {
                                formatEpisodeDuration(episode.durationSeconds)
                            }
                        }
                        if (metaLine.isNotBlank()) {
                            Text(
                                text = metaLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                IconButton(
                    onClick = { showContextMenu = true },
                    modifier = Modifier.size(34.dp)
                ) {
                    WaveIcon(
                        icon = WaveIcons.MoreVert,
                        contentDescription = "Options de l'épisode",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }

    if (showContextMenu) {
        EpisodeContextMenuOverlay(
            episode = episode,
            isTv = isTv,
            onPlay = {
                showContextMenu = false
                onPlayClick()
            },
            onOpenSeries = onSeriesClick?.let { open ->
                {
                    showContextMenu = false
                    open()
                }
            },
            onShare = {
                showContextMenu = false
                shareEpisode(context, episode)
            },
            onCopyLink = {
                showContextMenu = false
                copyEpisodeLink(context, episode)
            },
            onShowInfo = {
                showContextMenu = false
                showInfoDialog = true
            },
            onDismiss = { showContextMenu = false }
        )
    }

    if (showInfoDialog) {
        EpisodeInfoDialog(
            episode = episode,
            onPlay = {
                showInfoDialog = false
                onPlayClick()
            },
            onDismiss = { showInfoDialog = false }
        )
    }
}

@Composable
private fun EpisodeThumbnailBox(
    episode: EpisodeCardData,
    showSeriesTitleAsPrimary: Boolean,
    thumbShape: RoundedCornerShape,
    isLargeThumb: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.clip(thumbShape)
    ) {
        WaveAsyncImage(
            url = MediaUrl.thumbnail(
                episodeId = episode.id,
                serieId = episode.serieId,
                hasThumbnail = episode.hasThumbnail,
                isLarge = isLargeThumb
            ),
            contentDescription = episode.cleanEpisodeTitle ?: episode.serieTitle,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Subtle bottom scrim for duration / progress legibility
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isLargeThumb) 54.dp else 42.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                    )
                )
        )

        // Top-left status pill only when encoding or multiple new episodes dropped
        if (episode.estimatedReleaseTimestamp != null) {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(if (isLargeThumb) 8.dp else 6.dp)
            ) {
                Text(
                    text = "Encodage",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        } else if ((episode.recentEpisodeCount ?: 0) > 1 && showSeriesTitleAsPrimary) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(if (isLargeThumb) 8.dp else 6.dp)
            ) {
                Text(
                    text = "+${episode.recentEpisodeCount!! - 1} ép.",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }

        // Bottom-right duration or "35 sur 41 min" progress badge
        val durationBadge = remember(episode.durationSeconds, episode.progressSeconds) {
            if (episode.hasProgress) {
                formatProgressMinutes(episode.progressSeconds ?: 0.0, episode.durationSeconds)
            } else {
                formatEpisodeDuration(episode.durationSeconds)
            }
        }
        if (durationBadge.isNotBlank()) {
            Surface(
                color = Color.Black.copy(alpha = 0.74f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        end = if (isLargeThumb) 8.dp else 6.dp,
                        bottom = when {
                            isLargeThumb && episode.hasProgress -> 14.dp
                            isLargeThumb -> 8.dp
                            episode.hasProgress -> 10.dp
                            else -> 6.dp
                        }
                    )
            ) {
                Text(
                    text = durationBadge,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }

        // Clean static progress bar along the bottom edge
        if (episode.hasProgress) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(
                        horizontal = if (isLargeThumb) 8.dp else 6.dp,
                        vertical = if (isLargeThumb) 6.dp else 4.dp
                    )
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.30f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(episode.progressFraction)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
    }
}
