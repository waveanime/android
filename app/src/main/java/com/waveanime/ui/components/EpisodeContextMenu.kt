package com.waveanime.ui.components

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.waveanime.data.util.DateFormatters
import com.waveanime.data.util.MediaUrl
import com.waveanime.ui.theme.WaveIcon
import com.waveanime.ui.theme.WaveIcons
import com.waveanime.ui.util.copyToClipboard
import com.waveanime.ui.util.shareText
import com.waveanime.ui.util.tvClickable
import com.waveanime.ui.util.tvFocusOutline

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EpisodeContextMenuOverlay(
    episode: EpisodeCardData,
    isTv: Boolean,
    onPlay: () -> Unit,
    onOpenSeries: (() -> Unit)?,
    onShare: () -> Unit,
    onCopyLink: () -> Unit,
    onShowInfo: () -> Unit,
    onDismiss: () -> Unit
) {
    val actionsContent: @Composable () -> Unit = {
        EpisodeContextActions(
            episode = episode,
            onPlay = onPlay,
            onOpenSeries = onOpenSeries,
            onShare = onShare,
            onCopyLink = onCopyLink,
            onShowInfo = onShowInfo
        )
    }

    if (isTv) {
        AlertDialog(
            onDismissRequest = onDismiss,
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
                    onClick = onDismiss,
                    modifier = Modifier.tvFocusOutline(shape = CircleShape)
                ) {
                    Text("Fermer")
                }
            }
        )
    } else {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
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

@Composable
internal fun EpisodeInfoDialog(
    episode: EpisodeCardData,
    onPlay: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { WaveIcon(WaveIcons.Info, contentDescription = null) },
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
                onClick = onPlay,
                shape = CircleShape,
                modifier = Modifier.tvFocusOutline(shape = CircleShape)
            ) {
                WaveIcon(WaveIcons.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (episode.hasProgress) "Reprendre" else "Regarder")
            }
        },
        dismissButton = {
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
            icon = WaveIcons.PlayArrow,
            label = if (episode.hasProgress) "Reprendre la lecture" else "Lire l'épisode",
            highlighted = true,
            onClick = onPlay
        )
        if (onOpenSeries != null) {
            ContextActionItem(
                icon = WaveIcons.Movie,
                label = "Voir la fiche de l'anime",
                onClick = onOpenSeries
            )
        }
        ContextActionItem(
            icon = WaveIcons.Share,
            label = "Partager l'épisode",
            onClick = onShare
        )
        ContextActionItem(
            icon = WaveIcons.ContentCopy,
            label = "Copier le lien",
            onClick = onCopyLink
        )
        ContextActionItem(
            icon = WaveIcons.Info,
            label = "Informations de l'épisode",
            onClick = onShowInfo
        )
    }
}

@Composable
private fun ContextActionItem(
    @DrawableRes icon: Int,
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
            WaveIcon(
                icon = icon,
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

internal fun shareEpisode(context: Context, episode: EpisodeCardData) {
    val url = MediaUrl.episodeWebUrl(episode.id)
    val titlePart = episode.cleanEpisodeTitle?.let { " — $it" }.orEmpty()
    val text = "${episode.serieTitle} (S${episode.seasonNumber} Ép. ${episode.formattedNumber}$titlePart)\n$url"
    shareText(
        context = context,
        subject = episode.serieTitle,
        text = text,
        chooserTitle = "Partager l'épisode"
    )
}

internal fun copyEpisodeLink(context: Context, episode: EpisodeCardData) {
    copyToClipboard(
        context = context,
        label = "WaveAnime",
        text = MediaUrl.episodeWebUrl(episode.id),
        toastMessage = "Lien copié"
    )
}
