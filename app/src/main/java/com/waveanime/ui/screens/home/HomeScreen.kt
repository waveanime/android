package com.waveanime.ui.screens.home

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.waveanime.data.model.*
import com.waveanime.data.util.MediaUrl

@Composable
fun HomeScreen(
    onAnimeClick: (String) -> Unit,
    onEpisodeClick: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()

    Box(modifier = modifier.fillMaxSize()) {
        when (val uiState = state) {
            is HomeUiState.Loading -> {
                HomeSkeletonLoading()
            }
            is HomeUiState.Error -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(text = uiState.message, color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { viewModel.fetchHome() }) {
                        Text("Réessayer")
                    }
                }
            }
            is HomeUiState.Success -> {
                HomeContent(
                    data = uiState.data,
                    onAnimeClick = onAnimeClick,
                    onEpisodeClick = onEpisodeClick
                )
            }
        }
    }
}

@Composable
private fun HomeContent(
    data: HomeResponse,
    onAnimeClick: (String) -> Unit,
    onEpisodeClick: (String) -> Unit
) {
    val s = data.selections
    val seasonTitle = buildString {
        append("Aperçu de la saison ")
        append(MediaUrl.getSeasonName(data.currentReleaseDate?.releaseSeason))
        data.currentReleaseDate?.releaseYear?.let { append(" $it") }
    }.trim()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        if (data.heroes.isNotEmpty()) {
            item {
                HeroCarousel(
                    heroes = data.heroes,
                    onHeroClick = { onAnimeClick(it.id) }
                )
            }
        }

        if (s.resumes.isNotEmpty()) {
            item {
                Section(title = "Continuer à regarder") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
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
            item {
                Section(title = "Nouveaux épisodes") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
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
            item {
                Section(title = seasonTitle) {
                    AnimePosterRow(items = s.currentSeason, onAnimeClick = onAnimeClick)
                }
            }
        }

        if (s.news.isNotEmpty()) {
            item {
                Section(title = "Les nouveautés") {
                    AnimePosterRow(items = s.news, onAnimeClick = onAnimeClick)
                }
            }
        }

        if (s.suggested.isNotEmpty()) {
            item {
                Section(title = "Vous aimerez peut-être...") {
                    AnimePosterRow(items = s.suggested, onAnimeClick = onAnimeClick)
                }
            }
        }

        if (s.populars.isNotEmpty()) {
            item {
                Section(title = "Les plus populaires") {
                    AnimePosterRow(items = s.populars, onAnimeClick = onAnimeClick)
                }
            }
        }

        if (s.kais.isNotEmpty()) {
            item {
                Section(title = "Par des fans pour les fans") {
                    AnimePosterRow(items = s.kais, onAnimeClick = onAnimeClick)
                }
            }
        }

        if (s.movies.isNotEmpty()) {
            item {
                Section(title = "L'animation sur grand écran") {
                    AnimePosterRow(items = s.movies, onAnimeClick = onAnimeClick)
                }
            }
        }
    }
}

@Composable
private fun HomeSkeletonLoading() {
    val transition = rememberInfiniteTransition(label = "Shimmer")
    val translateAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ShimmerAnim"
    )

    val shimmerBrush = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f),
            MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.9f),
            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f)
        ),
        start = Offset.Zero,
        end = Offset(x = translateAnim, y = translateAnim)
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(480.dp)
                .background(shimmerBrush)
        )
        Box(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .width(160.dp)
                .height(20.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(shimmerBrush)
        )
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            repeat(3) {
                Box(
                    modifier = Modifier
                        .width(130.dp)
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
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
    Card(
        modifier = Modifier
            .width(220.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            ) {
                AsyncImage(
                    model = MediaUrl.thumbnail(item.id, item.serieId, item.hasThumbnail == 1),
                    contentDescription = item.serieTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (item.duration > 0) {
                    val progress = (item.progressTime / item.duration).toFloat().coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .align(Alignment.BottomCenter),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = Color.Black.copy(alpha = 0.5f)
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
                    text = "Saison ${item.seasonNumber} • Ép. ${item.number}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ReleasedEpisodeCard(item: ReleasedEpisodeItem, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .width(200.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            ) {
                AsyncImage(
                    model = MediaUrl.thumbnail(item.id, item.serieId, item.hasThumbnail == 1),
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
                        contentDescription = "Play",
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
                    text = "Saison ${item.seasonNumber} • Épisode ${item.number}",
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
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(items, key = { it.id }) { item ->
            AnimePosterCard(item = item, onClick = { onAnimeClick(item.id) })
        }
    }
}

@Composable
private fun AnimePosterCard(item: AnimeItem, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(125.dp)
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Card(
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
        ) {
            AsyncImage(
                model = MediaUrl.poster(item.id),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Text(
            text = item.title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}