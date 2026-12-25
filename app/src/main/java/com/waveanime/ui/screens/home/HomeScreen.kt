package com.waveanime.ui.screens.home

import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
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
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.waveanime.R
import com.waveanime.data.model.*
import com.waveanime.data.util.MediaUrl
import com.waveanime.ui.components.WaveAsyncImage
import com.waveanime.ui.theme.WaveBlue
import com.waveanime.ui.theme.WaveCyan
import com.waveanime.ui.util.rememberIsTv
import com.waveanime.ui.util.tvClickable
import com.waveanime.ui.util.tvFocusOutline

@OptIn(ExperimentalMaterial3Api::class)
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

    val headerAlpha by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) {
                0.94f
            } else {
                (listState.firstVisibleItemScrollOffset / 320f).coerceIn(0f, 0.94f)
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        when (val uiState = state) {
            is HomeUiState.Loading -> {
                HomeSkeletonLoading(isTv = isTv)
            }

            is HomeUiState.Error -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WifiOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = uiState.message,
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Button(
                        onClick = { viewModel.fetchHome() },
                        modifier = Modifier.tvFocusOutline(shape = RoundedCornerShape(50))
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
                        isRefreshing = isRefreshing,
                        onRefresh = { viewModel.refresh() },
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

        // Mobile header with adaptive scrim & text contrast for both Material You Light and Dark modes
        if (!isTv) {
            val headerContentColor = lerp(Color.White, MaterialTheme.colorScheme.onSurface, headerAlpha)
            val searchBgColor = lerp(
                Color.Black.copy(alpha = 0.45f),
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(WaveCyan, WaveBlue))),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_launcher_foreground),
                            contentDescription = "WaveAnime",
                            modifier = Modifier.size(38.dp)
                        )
                    }
                    Text(
                        text = "WaveAnime",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp,
                        color = headerContentColor
                    )
                }

                IconButton(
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
        verticalArrangement = Arrangement.spacedBy(20.dp)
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
private fun HomeSkeletonLoading(isTv: Boolean) {
    val transition = rememberInfiniteTransition(label = "Shimmer")
    val translateAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1200f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ShimmerAnim"
    )

    val shimmerBrush = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.surfaceContainer,
            MaterialTheme.colorScheme.surfaceContainerHighest,
            MaterialTheme.colorScheme.surfaceContainer
        ),
        start = Offset.Zero,
        end = Offset(x = translateAnim, y = translateAnim)
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isTv) 340.dp else 430.dp)
                .background(shimmerBrush)
        )
        Box(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .width(180.dp)
                .height(20.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(shimmerBrush)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            repeat(if (isTv) 6 else 3) {
                Box(
                    modifier = Modifier
                        .width(126.dp)
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(shimmerBrush)
                )
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        content()
    }
}

@Composable
private fun ResumeCard(item: ResumeItem, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Card(
        modifier = Modifier
            .width(228.dp)
            .tvClickable(shape = shape, onClick = onClick),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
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
                    color = Color.Black.copy(alpha = 0.6f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Reprendre",
                        tint = Color.White,
                        modifier = Modifier.padding(6.dp)
                    )
                }

                val progressSec = item.progressTime ?: 0.0
                if (item.duration > 0) {
                    val remainingMin = ((item.duration - progressSec).coerceAtLeast(0.0) / 60.0).toInt()
                    if (remainingMin > 0) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 6.dp, bottom = 10.dp)
                        ) {
                            Text(
                                text = "${remainingMin}m rest.",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    val progress = (progressSec / item.duration).toFloat().coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .align(Alignment.BottomCenter),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = Color.Black.copy(alpha = 0.55f)
                    )
                }
            }
            Column(modifier = Modifier.padding(10.dp)) {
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
    val shape = RoundedCornerShape(14.dp)
    Card(
        modifier = Modifier
            .width(206.dp)
            .tvClickable(shape = shape, onClick = onClick),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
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
                    color = Color.Black.copy(alpha = 0.6f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Lire",
                        tint = Color.White,
                        modifier = Modifier.padding(6.dp)
                    )
                }
            }
            Column(modifier = Modifier.padding(10.dp)) {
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
    val shape = RoundedCornerShape(14.dp)
    val popularityScore = item.score?.takeIf { it > 0.0 }

    Column(
        modifier = Modifier
            .width(126.dp)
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
                        color = Color.Black.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = "${popularityScore.toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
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
