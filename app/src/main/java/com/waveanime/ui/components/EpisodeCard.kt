package com.waveanime.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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

    Card(
        shape = cardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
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
            // Clean 16:9 thumbnail without obstructing play overlay (Web-inspired + MD3E wavy progress)
            Box(
                modifier = Modifier
                    .width(146.dp)
                    .aspectRatio(16f / 9f)
                    .clip(thumbShape)
            ) {
                WaveAsyncImage(
                    url = MediaUrl.thumbnail(
                        episodeId = episode.id,
                        serieId = episode.serieId,
                        hasThumbnail = episode.hasThumbnail,
                        isLarge = false
                    ),
                    contentDescription = episode.cleanEpisodeTitle ?: episode.serieTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Subtle bottom scrim for duration / progress legibility
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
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
                            .padding(6.dp)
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
                            .padding(6.dp)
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

                // Bottom-right duration or "9 sur 41 min" progress badge
                val durationBadge = remember(episode.durationSeconds, episode.progressSeconds) {
                    if (episode.hasProgress) {
                        formatProgressMinutes(episode.progressSeconds ?: 0.0, episode.durationSeconds)
                    } else {
                        formatEpisodeDuration(episode.durationSeconds)
                    }
                }
                if (durationBadge.isNotBlank()) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(
                                end = 6.dp,
                                bottom = if (episode.hasProgress) 10.dp else 6.dp
                            )
                    ) {
                        Text(
                            text = durationBadge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                // Clean static progress bar along the bottom edge
                if (episode.hasProgress) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.28f))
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

            // Right metadata column
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (showSeriesTitleAsPrimary) {
                    // Home layout: Series Title -> "Saison X Épisode Y" (+ optional release hour)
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
                    // Series Detail layout: "S1 E1" -> Episode Title -> "3 vues • il y a 6 mois"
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

            // Overflow context menu trigger (mobile)
            if (!isTv) {
                IconButton(
                    onClick = { showContextMenu = true },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Options de l'épisode",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }

    // Context Menu: MD3E ModalBottomSheet on Mobile, AlertDialog on Android TV
    if (showContextMenu) {
        val actionsContent: @Composable () -> Unit = {
            EpisodeContextActions(
                episode = episode,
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
                }
            )
        }

        if (isTv) {
            AlertDialog(
                onDismissRequest = { showContextMenu = false },
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = episode.serieTitle,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Saison ${episode.seasonNumber} • Épisode ${episode.formattedNumber}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                text = { actionsContent() },
                confirmButton = {
                    TextButton(
                        onClick = { showContextMenu = false },
                        modifier = Modifier.tvFocusOutline(shape = CircleShape)
                    ) {
                        Text("Fermer")
                    }
                }
            )
        } else {
            ModalBottomSheet(
                onDismissRequest = { showContextMenu = false },
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WaveAsyncImage(
                            url = MediaUrl.thumbnail(episode.id, episode.serieId, episode.hasThumbnail),
                            contentDescription = episode.serieTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(92.dp)
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = episode.serieTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val sub = buildString {
                                append("S${episode.seasonNumber} • Ép. ${episode.formattedNumber}")
                                episode.cleanEpisodeTitle?.let { append(" — $it") }
                            }
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    actionsContent()
                }
            }
        }
    }

    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            icon = { Icon(Icons.Rounded.Info, contentDescription = null) },
            title = {
                Text(
                    text = episode.cleanEpisodeTitle ?: "Épisode ${episode.formattedNumber}",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    InfoRow("Anime", episode.serieTitle)
                    InfoRow("Épisode", "Saison ${episode.seasonNumber} • Épisode ${episode.formattedNumber}")
                    val dur = formatEpisodeDuration(episode.durationSeconds)
                    if (dur.isNotBlank()) InfoRow("Durée", dur)
                    episode.views?.takeIf { it > 0L }?.let { InfoRow("Vues", "$it") }
                    episode.releasedTimestamp?.let { ts ->
                        InfoRow("Sortie", DateFormatters.formatRelativeAge(ts))
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showInfoDialog = false
                        onPlayClick()
                    },
                    shape = CircleShape,
                    modifier = Modifier.tvFocusOutline(shape = CircleShape)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (episode.hasProgress) "Reprendre" else "Regarder")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showInfoDialog = false },
                    modifier = Modifier.tvFocusOutline(shape = CircleShape)
                ) {
                    Text("Fermer")
                }
            }
        )
    }
}

@Composable
private fun EpisodeContextActions(
    episode: EpisodeCardData,
    onPlay: () -> Unit,
    onOpenSeries: (() -> Unit)?,
    onShare: () -> Unit,
    onCopyLink: () -> Unit,
    onShowInfo: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ContextActionItem(
            icon = Icons.Rounded.PlayArrow,
            label = if (episode.hasProgress) "Reprendre la lecture" else "Lire l'épisode",
            highlighted = true,
            onClick = onPlay
        )
        if (onOpenSeries != null) {
            ContextActionItem(
                icon = Icons.Rounded.Movie,
                label = "Voir la fiche de l'anime",
                onClick = onOpenSeries
            )
        }
        ContextActionItem(
            icon = Icons.Rounded.Share,
            label = "Partager l'épisode",
            onClick = onShare
        )
        ContextActionItem(
            icon = Icons.Rounded.ContentCopy,
            label = "Copier le lien",
            onClick = onCopyLink
        )
        ContextActionItem(
            icon = Icons.Rounded.Info,
            label = "Informations de l'épisode",
            onClick = onShowInfo
        )
    }
}

@Composable
private fun ContextActionItem(
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    val bgColor = if (highlighted) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        Color.Transparent
    }
    val fgColor = if (highlighted) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Surface(
        color = bgColor,
        shape = shape,
        modifier = Modifier
            .fillMaxWidth()
            .tvClickable(shape = shape, focusedScale = 1.02f, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
                color = fgColor
            )
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )
    }
}

private fun shareEpisode(context: Context, episode: EpisodeCardData) {
    val url = MediaUrl.episodeWebUrl(episode.id)
    val titlePart = episode.cleanEpisodeTitle?.let { " — $it" }.orEmpty()
    val text = "${episode.serieTitle} (S${episode.seasonNumber} Ép. ${episode.formattedNumber}$titlePart)\n$url"
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, episode.serieTitle)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Partager l'épisode"))
}

private fun copyEpisodeLink(context: Context, episode: EpisodeCardData) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    val url = MediaUrl.episodeWebUrl(episode.id)
    clipboard?.setPrimaryClip(ClipData.newPlainText("WaveAnime", url))
    Toast.makeText(context, "Lien copié", Toast.LENGTH_SHORT).show()
}
