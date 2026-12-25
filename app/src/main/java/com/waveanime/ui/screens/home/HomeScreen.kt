package com.waveanime.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.waveanime.data.model.*
import com.waveanime.data.util.MediaUrl
import com.waveanime.ui.components.WaveAsyncImage
import com.waveanime.ui.util.rememberIsTv
import com.waveanime.ui.util.tvClickable
import com.waveanime.ui.util.tvFocusOutline

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    onAnimeClick: (String) -> Unit,
    onEpisodeClick: (String) -> Unit = {},
    onSearchClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val isTv = rememberIsTv()
    val listState = rememberLazyListState()
    val refreshState = rememberPullToRefreshState()

    val headerAlpha by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) {
                0.96f
            } else {
                (listState.firstVisibleItemScrollOffset / 300f).coerceIn(0f, 0.96f)
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        when (val uiState = state) {
            is HomeUiState.Loading -> {
                ContainedLoadingIndicator(modifier = Modifier.align(Alignment.Center))
            }

            is HomeUiState.Error -> {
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
                        modifier = Modifier.size(64.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WifiOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                    Text(
                        text = uiState.message,
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Button(
                        onClick = { viewModel.fetchHome() },
                        modifier = Modifier.tvFocusOutline(shape = CircleShape)
                    ) {
                        Text("Réessayer")
                    }
                }
            }

            is HomeUiState.Success -> {
                if (isTv) {
                    HomeContent(
                        data = uiState.data,
                        listState = listState,
                        onAnimeClick = onAnimeClick,
                        onEpisodeClick = onEpisodeClick
                    )
                } else {
                    PullToRefreshBox(
                        state = refreshState,
                        isRefreshing = isRefreshing,
                        onRefresh = { viewModel.refresh() },
                        indicator = {
                            PullToRefreshDefaults.LoadingIndicator(
                                state = refreshState,
                                isRefreshing = isRefreshing,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .statusBarsPadding()
                                    .padding(top = 56.dp)
                            )
                        },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        HomeContent(
                            data = uiState.data,
                            listState = listState,
                            onAnimeClick = onAnimeClick,
                            onEpisodeClick = onEpisodeClick
                        )
                    }
                }
            }
        }

        // Pure Material You / MD3E floating header with adaptive contrast
        if (!isTv) {
            val headerContentColor = lerp(Color.White, MaterialTheme.colorScheme.onSurface, headerAlpha)
            val searchBgColor = lerp(
                Color.Black.copy(alpha = 0.4f),
                MaterialTheme.colorScheme.surfaceContainerHigh,
                headerAlpha
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = headerAlpha))
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "WaveAnime",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 22.sp,
                    color = headerContentColor
                )

                FilledIconButton(
                    onClick = onSearchClick,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = searchBgColor,
                        contentColor = headerContentColor
                    )
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = "Rechercher")
                }
            }
        }
    }
}

@Composable
private fun HomeContent(
    data: HomeResponse,
    listState: LazyListState,
    onAnimeClick: (String) -> Unit,
    onEpisodeClick: (String) -> Unit
) {
    val s = data.selections
    val seasonTitle = buildString {
        append("Saison ")
        val seasonName = MediaUrl.getSeasonName(data.currentReleaseDate?.releaseSeason)
        if (seasonName.isNotBlank()) append(seasonName)
        data.currentReleaseDate?.releaseYear?.let { append(" $it") }
    }.trim().ifBlank { "Saison en cours" }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        if (data.heroes.isNotEmpty()) {
            item(key = "hero") {
                HeroCarousel(
                    heroes = data.heroes,
                    onHeroClick = { onAnimeClick(it.id) }
                )
            }
        }

        if (s.resumes.isNotEmpty()) {
            item(key = "resumes") {
                Section(title = "Continuer à regarder") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(s.resumes, key = { it.id }) { item ->
                            ResumeCard(
                                item = item,
                                onClick = { onEpisodeClick(item.id) }
                            )
                        }
                    }
                }
            }
        }

        if (s.releasedEpisodes.isNotEmpty()) {
            item(key = "released_episodes") {
                Section(title = "Nouveaux épisodes") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(s.releasedEpisodes, key = { it.id }) { item ->
                            ReleasedEpisodeCard(
                                item = item,
                                onClick = { onEpisodeClick(item.id) }
                            )
                        }
                    }
                }
            }
        }

        if (s.currentSeason.isNotEmpty()) {
            item(key = "current_season") {
                Section(title = seasonTitle) {
                    AnimePosterRow(items = s.currentSeason, onAnimeClick = onAnimeClick)
                }
            }
        }

        if (s.news.isNotEmpty()) {
            item(key = "news") {
                Section(title = "Les nouveautés") {
                    AnimePosterRow(items = s.news, onAnimeClick = onAnimeClick)
                }
            }
        }

        if (s.suggested.isNotEmpty()) {
            item(key = "suggested") {
                Section(title = "Vous aimerez peut-être") {
                    AnimePosterRow(items = s.suggested, onAnimeClick = onAnimeClick)
                }
            }
        }

        if (s.populars.isNotEmpty()) {
            item(key = "populars") {
                Section(title = "Les plus populaires") {
                    AnimePosterRow(items = s.populars, onAnimeClick = onAnimeClick)
                }
            }
        }

        if (s.kais.isNotEmpty()) {
            item(key = "kais") {
                Section(title = "Par des fans pour les fans") {
                    AnimePosterRow(items = s.kais, onAnimeClick = onAnimeClick)
                }
            }
        }

        if (s.movies.isNotEmpty()) {
            item(key = "movies") {
                Section(title = "L'animation sur grand écran") {
                    AnimePosterRow(items = s.movies, onAnimeClick = onAnimeClick)
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        content()
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ResumeCard(item: ResumeItem, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Card(
        modifier = Modifier
            .width(236.dp)
            .tvClickable(shape = shape, onClick = onClick),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            ) {
                WaveAsyncImage(
                    url = MediaUrl.thumbnail(item.id, item.serieId, item.hasThumbnail),
                    contentDescription = item.serieTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Reprendre",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(8.dp)
                    )
                }

                val progressSec = item.progressTime ?: 0.0
                if (item.duration > 0) {
                    val remainingMin = ((item.duration - progressSec).coerceAtLeast(0.0) / 60.0).toInt()
                    if (remainingMin > 0) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.9f),
                            shape = CircleShape,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 8.dp, bottom = 12.dp)
                        ) {
                            Text(
                                text = "${remainingMin}m rest.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    val progress = (progressSec / item.duration).toFloat().coerceIn(0f, 1f)
                    LinearWavyProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)
                    )
                }
            }
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = item.serieTitle,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Saison ${item.seasonNumber} • Ép. ${item.formattedNumber}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ReleasedEpisodeCard(item: ReleasedEpisodeItem, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Card(
        modifier = Modifier
            .width(214.dp)
            .tvClickable(shape = shape, onClick = onClick),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            ) {
                WaveAsyncImage(
                    url = MediaUrl.thumbnail(item.id, item.serieId, item.hasThumbnail),
                    contentDescription = item.serieTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Lire",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = item.serieTitle,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Saison ${item.seasonNumber} • Épisode ${item.formattedNumber}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AnimePosterRow(
    items: List<AnimeItem>,
    onAnimeClick: (String) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(items, key = { it.id }) { item ->
            AnimePosterCard(item = item, onClick = { onAnimeClick(item.id) })
        }
    }
}

@Composable
private fun AnimePosterCard(item: AnimeItem, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    val popularityScore = item.score?.takeIf { it > 0.0 }

    Column(
        modifier = Modifier
            .width(128.dp)
            .tvClickable(shape = shape, onClick = onClick)
            .padding(bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Card(
            shape = shape,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                WaveAsyncImage(
                    url = MediaUrl.poster(item.id),
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                if (popularityScore != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.92f),
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = "${popularityScore.toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }
        Text(
            text = item.title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
    }
}
