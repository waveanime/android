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
    views = views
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EpisodeCard(
    episode: EpisodeCardData,
    onPlayClick: () -> Unit,
    modifier: Modifier = Modifier,
    onSeriesClick: (() -> Unit)? = null,
    showSeriesTitleAsPrimary: Boolean = true,
    useLargeThumbnail: Boolean = false,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isTv = rememberIsTv()

    var showContextMenu by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }

    val cardShape = RoundedCornerShape(22.dp)
    val thumbShape = RoundedCornerShape(16.dp)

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
            focusedScale = if (useLargeThumbnail) 1.02f else 1.04f,
            onClick = onPlayClick,
            onLongClick = { openContextMenu() }
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Framed 16:9 thumbnail with MD3E badges & wavy progress
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 6.dp, top = 6.dp)
                    .aspectRatio(16f / 9f)
                    .clip(thumbShape)
            ) {
                WaveAsyncImage(
                    url = MediaUrl.thumbnail(
                        episodeId = episode.id,
                        serieId = episode.serieId,
                        hasThumbnail = episode.hasThumbnail,
                        isLarge = useLargeThumbnail
                    ),
                    contentDescription = episode.cleanEpisodeTitle ?: episode.serieTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Subtle bottom scrim so badges and progress are always legible
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.68f))
                            )
                        )
                )

                // Top-left episode pill badge (S1 • Ép. 12) + optional status/count pill
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.68f),
                        shape = CircleShape
                    ) {
                        Text(
                            text = "S${episode.seasonNumber} • Ép. ${episode.formattedNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }

                    if (episode.estimatedReleaseTimestamp != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = CircleShape
                        ) {
                            Text(
                                text = "Encodage",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    } else if ((episode.recentEpisodeCount ?: 0) > 1 && showSeriesTitleAsPrimary) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = CircleShape
                        ) {
                            Text(
                                text = "+${episode.recentEpisodeCount!! - 1} ép.",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Centered expressive play badge
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = if (episode.hasProgress) "Reprendre" else "Lire",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(9.dp)
                    )
                }

                // Bottom-right duration or remaining time badge
                val durationBadge = remember(episode.durationSeconds, episode.progressSeconds) {
                    if (episode.hasProgress) {
                        val remainingMin = ((episode.durationSeconds - (episode.progressSeconds ?: 0.0))
                            .coerceAtLeast(0.0) / 60.0).toInt()
                        if (remainingMin > 0) "${remainingMin}m rest." else formatEpisodeDuration(episode.durationSeconds)
                    } else {
                        formatEpisodeDuration(episode.durationSeconds)
                    }
                }
                if (durationBadge.isNotBlank()) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.72f),
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(
                                end = 8.dp,
                                bottom = if (episode.hasProgress) 14.dp else 8.dp
                            )
                    ) {
                        Text(
                            text = durationBadge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                // MD3E wavy progress indicator when episode has resume progress
                if (episode.hasProgress) {
                    LinearWavyProgressIndicator(
                        progress = { episode.progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = Color.White.copy(alpha = 0.3f)
                    )
                }
            }

            // Text content + overflow context menu button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val primaryText = if (showSeriesTitleAsPrimary) {
                        episode.serieTitle
                    } else {
                        episode.cleanEpisodeTitle ?: "Épisode ${episode.formattedNumber}"
                    }

                    val secondaryText = if (showSeriesTitleAsPrimary) {
                        episode.cleanEpisodeTitle ?: "Saison ${episode.seasonNumber} • Épisode ${episode.formattedNumber}"
                    } else {
                        buildString {
                            append("Épisode ${episode.formattedNumber}")
                            val dur = formatEpisodeDuration(episode.durationSeconds)
                            if (dur.isNotBlank()) append(" • $dur")
                            episode.views?.takeIf { it > 0L }?.let { v ->
                                append(" • $v vue${if (v > 1L) "s" else ""}")
                            }
                        }
                    }

                    Text(
                        text = primaryText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = if (useLargeThumbnail) 2 else 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = secondaryText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!isTv) {
                    IconButton(
                        onClick = { showContextMenu = true },
                        modifier = Modifier.size(36.dp)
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
                    // Compact episode header preview inside sheet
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

    // Episode details info dialog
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
