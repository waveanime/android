package com.waveanime.ui.screens.watch

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.waveanime.ui.theme.WaveIcon
import com.waveanime.ui.theme.WaveIcons
import com.waveanime.ui.util.rememberIsTv
import java.util.Locale

@Composable
internal fun StatsForNerdsOverlay(
    stats: PlayerStatsSnapshot,
    onCopy: () -> Unit,
    onClose: () -> Unit
) {
    val isTv = rememberIsTv()
    Surface(
        color = Color.Black.copy(alpha = 0.80f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        modifier = Modifier.widthIn(min = 270.dp, max = 380.dp)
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
                if (!isTv) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(
                            onClick = onCopy,
                            modifier = Modifier
                                .size(26.dp)
                                .focusProperties { canFocus = false }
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
                            modifier = Modifier
                                .size(26.dp)
                                .focusProperties { canFocus = false }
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
            }

            StatLine("ID", "${stats.episodeId}  •  Rep: ${stats.videoRepId}")
            StatLine("DASH", stats.dashMode)
            StatLine("Vidéo", stats.resolutionFps)
            StatLine("Codec V", stats.videoCodec)
            StatLine("Couleur", stats.colorSpace)
            StatLine("Débit V", stats.videoBitrate)
            StatLine("Décodeur V", stats.videoDecoder)
            StatLine("Frames", stats.framesInfo)
            StatLine("Audio", stats.audioInfo)
            StatLine("Décodeur A", stats.audioDecoder)
            StatLine("Bande pass.", stats.bandwidthEstimate)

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
