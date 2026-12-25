package com.waveanime.ui.screens.detail

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.waveanime.data.model.EpisodeInfo
import com.waveanime.data.model.GenreItem
import com.waveanime.data.model.SeriesDetailResponse
import com.waveanime.data.util.MediaUrl
import com.waveanime.ui.components.WaveAsyncImage
import com.waveanime.ui.theme.RatingStarColor
import com.waveanime.ui.util.tvClickable
import com.waveanime.ui.util.tvFocusOutline
import java.util.Locale

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SeriesDetailScreen(
    serieId: String,
    onBackClick: () -> Unit,
    onEpisodeClick: (String) -> Unit,
    onGenreClick: (GenreItem) -> Unit = {},
    viewModel: SeriesDetailViewModel = viewModel(key = serieId)
) {
    val state by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()

    val topBarAlpha by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) {
                0.96f
            } else {
                (listState.firstVisibleItemScrollOffset / 260f).coerceIn(0f, 0.96f)
            }
        }
    }

    LaunchedEffect(serieId) {
        viewModel.loadSeries(serieId)
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (val s = state) {
                is SeriesDetailUiState.Loading -> {
                    ContainedLoadingIndicator(modifier = Modifier.align(Alignment.Center))
                }

                is SeriesDetailUiState.Error -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.size(60.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WifiOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                        Text(text = s.message, color = MaterialTheme.colorScheme.onSurface)
                        Button(
                            onClick = { viewModel.retry() },
                            modifier = Modifier.tvFocusOutline(shape = CircleShape)
                        ) {
                            Text("Réessayer")
                        }
                    }
                }

                is SeriesDetailUiState.Success -> {
                    DetailContent(
                        data = s.data,
                        listState = listState,
                        onEpisodeClick = onEpisodeClick,
                        onGenreClick = onGenreClick
                    )
                }
            }

            // Floating TopBar adapting cleanly to Material You Light & Dark modes
            val titleText = (state as? SeriesDetailUiState.Success)?.data?.serie?.displayTitle.orEmpty()
            val backIconTint = lerp(Color.White, MaterialTheme.colorScheme.onSurface, topBarAlpha)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = topBarAlpha))
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .tvFocusOutline(shape = CircleShape)
                        .background(
                            Color.Black.copy(alpha = (0.5f * (1f - topBarAlpha)).coerceAtLeast(0f)),
                            CircleShape
                        )
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Retour",
                        tint = backIconTint
                    )
                }

                if (topBarAlpha > 0.45f && titleText.isNotBlank()) {
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = topBarAlpha),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@OptIn(
    ExperimentalLayoutApi::class,
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class
)
@Composable
private fun DetailContent(
    data: SeriesDetailResponse,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onEpisodeClick: (String) -> Unit,
    onGenreClick: (GenreItem) -> Unit
) {
    val seasons = remember(data.serie.id, data.seasons) {
        data.seasons.sortedBy { it.number }
    }
    var selectedSeasonNumber by remember(data.serie.id) {
        mutableIntStateOf(seasons.firstOrNull()?.number ?: 1)
    }
    val currentSeason = seasons.firstOrNull { it.number == selectedSeasonNumber }
    val filteredEpisodes = remember(data.serie.id, selectedSeasonNumber, data.episodes) {
        data.episodes
            .filter { it.seasonNumber == selectedSeasonNumber }
            .sortedBy { it.number }
    }

    val primaryEpisode = remember(data.episodes, filteredEpisodes) {
        data.episodes
            .filter {
                val p = it.progressTime ?: 0.0
                p > 0.0 && (it.duration <= 0.0 || p / it.duration < 0.95)
            }
            .maxByOrNull { it.progressEditedTimestamp ?: 0L }
            ?: filteredEpisodes.firstOrNull()
            ?: data.episodes.minWithOrNull(compareBy({ it.seasonNumber }, { it.number }))
    }
    val firstEpisode = remember(data.episodes) {
        data.episodes.minWithOrNull(compareBy({ it.seasonNumber }, { it.number }))
    }
    val latestEpisode = remember(data.episodes) {
        data.episodes.maxWithOrNull(compareBy({ it.seasonNumber }, { it.number }))
    }

    var isSynopsisExpanded by remember(data.serie.id) { mutableStateOf(false) }
    var splitMenuExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 40.dp)
    ) {
        // Cover header
        item(key = "header") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(310.dp)
            ) {
                WaveAsyncImage(
                    url = MediaUrl.cover(data.serie.id, isLarge = true),
                    contentDescription = data.serie.displayTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.35f),
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                                    MaterialTheme.colorScheme.surface
                                )
                            )
                        )
                )

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        elevation = CardDefaults.cardElevation(6.dp),
                        modifier = Modifier
                            .width(108.dp)
                            .aspectRatio(2f / 3f)
                    ) {
                        WaveAsyncImage(
                            url = MediaUrl.poster(data.serie.id, isLarge = true),
                            contentDescription = data.serie.displayTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = data.serie.displayTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        data.serie.titleJpn?.takeIf { it.isNotBlank() && it != data.serie.displayTitle }?.let { jpn ->
                            Text(
                                text = jpn,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = MediaUrl.formatLabel(data.serie.format).uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }

                            data.ratings?.takeIf { it.average > 0.0 }?.let { rating ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = CircleShape
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Star,
                                            contentDescription = "Note",
                                            tint = RatingStarColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = String.format(Locale.US, "%.1f", rating.average),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (rating.total > 0) {
                                            Text(
                                                text = "(${rating.total})",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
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

        // MD3E SplitButtonLayout for primary Watch/Resume CTA + quick episode menu
        if (primaryEpisode != null) {
            item(key = "primary_cta") {
                val isResume = (primaryEpisode.progressTime ?: 0.0) > 0.0
                val ctaLabel = if (isResume) {
                    "Reprendre • S${primaryEpisode.seasonNumber} Ép. ${primaryEpisode.formattedNumber}"
                } else {
                    "Regarder • S${primaryEpisode.seasonNumber} Ép. ${primaryEpisode.formattedNumber}"
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    SplitButtonLayout(
                        modifier = Modifier.fillMaxWidth(),
                        leadingButton = {
                            SplitButtonDefaults.LeadingButton(
                                onClick = { onEpisodeClick(primaryEpisode.id) },
                                modifier = Modifier
                                    .height(48.dp)
                                    .tvFocusOutline(shape = CircleShape, focusedScale = 1.02f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(SplitButtonDefaults.LeadingIconSize)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = ctaLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        trailingButton = {
                            val rotation by animateFloatAsState(
                                targetValue = if (splitMenuExpanded) 180f else 0f,
                                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                label = "splitChevronRotation"
                            )
                            SplitButtonDefaults.TrailingButton(
                                checked = splitMenuExpanded,
                                onCheckedChange = { splitMenuExpanded = it },
                                modifier = Modifier
                                    .height(48.dp)
                                    .tvFocusOutline(shape = CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Autres options de lecture",
                                    modifier = Modifier
                                        .size(SplitButtonDefaults.TrailingIconSize)
                                        .graphicsLayer { rotationZ = rotation }
                                )
                            }
                        }
                    )

                    DropdownMenu(
                        expanded = splitMenuExpanded,
                        onDismissRequest = { splitMenuExpanded = false }
                    ) {
                        firstEpisode?.let { first ->
                            DropdownMenuItem(
                                text = { Text("Premier épisode (S${first.seasonNumber} Ép. ${first.formattedNumber})") },
                                onClick = {
                                    splitMenuExpanded = false
                                    onEpisodeClick(first.id)
                                }
                            )
                        }
                        if (latestEpisode != null && latestEpisode.id != firstEpisode?.id) {
                            DropdownMenuItem(
                                text = { Text("Dernier épisode (S${latestEpisode.seasonNumber} Ép. ${latestEpisode.formattedNumber})") },
                                onClick = {
                                    splitMenuExpanded = false
                                    onEpisodeClick(latestEpisode.id)
                                }
                            )
                        }
                    }
                }
            }
        }

        // Genres (clickable -> filters Catalog) & Themes (expressive pill badges)
        if (data.genres.isNotEmpty() || data.themes.isNotEmpty()) {
            item(key = "tags") {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    data.genres.forEach { genre ->
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = CircleShape,
                            modifier = Modifier.tvClickable(shape = CircleShape) {
                                onGenreClick(genre)
                            }
                        ) {
                            Text(
                                text = genre.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                    data.themes.forEach { theme ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = CircleShape
                        ) {
                            Text(
                                text = theme.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // Synopsis
        val synopsis = currentSeason?.synopsis?.takeIf { it.isNotBlank() }
            ?: seasons.firstNotNullOfOrNull { it.synopsis?.takeIf { s -> s.isNotBlank() } }
        if (!synopsis.isNullOrBlank()) {
            item(key = "synopsis") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .animateContentSize()
                    ) {
                        Text(
                            text = "Synopsis",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = synopsis,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (isSynopsisExpanded) Int.MAX_VALUE else 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        TextButton(
                            onClick = { isSynopsisExpanded = !isSynopsisExpanded },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                            modifier = Modifier.tvFocusOutline(shape = CircleShape)
                        ) {
                            Text(
                                text = if (isSynopsisExpanded) "Réduire" else "Lire plus",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // Season selector: MD3E Connected Button Group for 2..4 seasons, PrimaryScrollableTabRow for 5+
        if (seasons.size in 2..4) {
            item(key = "seasons_group") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
                ) {
                    seasons.forEachIndexed { index, season ->
                        val shapes = when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            seasons.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        }
                        FilledTonalToggleButton(
                            checked = season.number == selectedSeasonNumber,
                            onCheckedChange = { if (it) selectedSeasonNumber = season.number },
                            shapes = shapes,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .tvFocusOutline(shape = RoundedCornerShape(14.dp), focusedScale = 1.03f)
                        ) {
                            Text(
                                text = "Saison ${season.number}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        } else if (seasons.size > 4) {
            item(key = "seasons_tabs") {
                val selectedIndex = seasons.indexOfFirst { it.number == selectedSeasonNumber }.coerceAtLeast(0)
                PrimaryScrollableTabRow(
                    selectedTabIndex = selectedIndex,
                    edgePadding = 16.dp,
                    divider = {},
                    containerColor = Color.Transparent,
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    seasons.forEach { season ->
                        val tabLabel = buildString {
                            append("Saison ${season.number}")
                            season.releaseYear?.let { append(" ($it)") }
                        }
                        Tab(
                            selected = season.number == selectedSeasonNumber,
                            onClick = { selectedSeasonNumber = season.number },
                            text = { Text(tabLabel) },
                            modifier = Modifier.tvFocusOutline(shape = RoundedCornerShape(12.dp))
                        )
                    }
                }
            }
        }

        // Episode list header
        item(key = "episodes_header") {
            Column(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Épisodes (${filteredEpisodes.size})",
                    style = MaterialTheme.typography.titleLarge
                )
                val seasonMeta = buildString {
                    currentSeason?.title?.takeIf { it.isNotBlank() }?.let { append(it) }
                    val seasonName = MediaUrl.getSeasonName(currentSeason?.releaseSeason)
                    val datePart = listOfNotNull(
                        seasonName.takeIf { it.isNotBlank() },
                        currentSeason?.releaseYear?.toString()
                    ).joinToString(" ")
                    if (datePart.isNotBlank()) {
                        if (isNotEmpty()) append(" • ")
                        append(datePart)
                    }
                }
                if (seasonMeta.isNotBlank()) {
                    Text(
                        text = seasonMeta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (filteredEpisodes.isEmpty()) {
            item(key = "no_episodes") {
                Text(
                    text = "Aucun épisode disponible pour cette saison.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
                )
            }
        } else {
            items(filteredEpisodes, key = { it.id }) { episode ->
                EpisodeItemRow(
                    episode = episode,
                    onClick = { onEpisodeClick(episode.id) }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EpisodeItemRow(episode: EpisodeInfo, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .tvClickable(shape = shape, focusedScale = 1.02f, onClick = onClick),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(128.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(14.dp))
            ) {
                WaveAsyncImage(
                    url = MediaUrl.thumbnail(episode.id, episode.serieId, episode.hasThumbnail),
                    contentDescription = episode.title?.takeIf { it.isNotBlank() } ?: "Épisode ${episode.formattedNumber}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(5.dp)
                    )
                }

                val progressSec = episode.progressTime ?: 0.0
                if (episode.duration > 0 && progressSec > 0) {
                    val progress = (progressSec / episode.duration).toFloat().coerceIn(0f, 1f)
                    LinearWavyProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                val epTitle = episode.title?.trim().orEmpty()
                val hasCustomTitle = epTitle.isNotBlank() &&
                    !epTitle.equals("Épisode ${episode.formattedNumber}", ignoreCase = true)

                Text(
                    text = "Épisode ${episode.formattedNumber}",
                    style = if (hasCustomTitle) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyMedium,
                    color = if (hasCustomTitle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                if (hasCustomTitle) {
                    Text(
                        text = epTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (episode.duration > 0) {
                    val minutes = (episode.duration / 60).toInt().coerceAtLeast(1)
                    Text(
                        text = "$minutes min",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
