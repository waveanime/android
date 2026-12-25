package com.waveanime.ui.screens.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.waveanime.data.model.RatingsInfo
import com.waveanime.data.model.SeasonInfo
import com.waveanime.data.model.SerieInfo
import com.waveanime.data.util.MediaUrl
import com.waveanime.ui.components.WaveAsyncImage
import com.waveanime.ui.theme.WaveIcon
import com.waveanime.ui.theme.WaveIcons
import java.util.Locale

@Composable
internal fun SeriesDetailArtworkHeader(
    serie: SerieInfo,
    headerHeight: Dp,
    useLandscapeArtwork: Boolean,
    surfaceColor: Color
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(headerHeight)
    ) {
        WaveAsyncImage(
            url = if (useLandscapeArtwork) {
                MediaUrl.cover(serie.id, isLarge = true)
            } else {
                MediaUrl.poster(serie.id, isLarge = true)
            },
            contentDescription = serie.displayTitle,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(100.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent)
                    )
                )
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.50f to Color.Transparent,
                        0.80f to surfaceColor.copy(alpha = 0.82f),
                        1.0f to surfaceColor
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomStart)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = serie.displayTitle,
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            serie.titleJpn?.takeIf { it.isNotBlank() && it != serie.displayTitle }?.let { jpn ->
                Text(
                    text = jpn,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun SeriesMetadataCard(
    format: String,
    currentSeason: SeasonInfo?,
    episodeCount: Int
) {
    val releaseDateLabel = buildString {
        val seasonName = MediaUrl.getSeasonName(currentSeason?.releaseSeason)
        if (seasonName.isNotBlank()) append(seasonName)
        currentSeason?.releaseYear?.let {
            if (isNotEmpty()) append(" ")
            append(it)
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            MetadataRow(label = "Format", value = MediaUrl.formatLabel(format))
            if (releaseDateLabel.isNotBlank()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                MetadataRow(label = "Date de sortie", value = releaseDateLabel)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            MetadataRow(label = "Épisodes", value = "$episodeCount")
        }
    }
}

@Composable
internal fun SeriesRatingRow(rating: RatingsInfo) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (star in 1..5) {
                val icon = when {
                    rating.average >= star - 0.25 -> WaveIcons.StarFilled
                    rating.average >= star - 0.75 -> WaveIcons.StarHalf
                    else -> WaveIcons.Star
                }
                WaveIcon(
                    icon = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = String.format(Locale.US, "%.1f / 5", rating.average),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            if (rating.total > 0) {
                Text(
                    text = "(${rating.total} avis)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MetadataRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
