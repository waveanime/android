package com.waveanime.ui.screens.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.waveanime.R
import com.waveanime.data.model.AnimeItem
import com.waveanime.data.model.HomeResponse
import com.waveanime.data.util.DateFormatters
import com.waveanime.data.util.MediaUrl
import com.waveanime.ui.components.EpisodeCard
import com.waveanime.ui.components.WaveAsyncImage
import com.waveanime.ui.components.toEpisodeCardData
import com.waveanime.ui.theme.WaveIcon
import com.waveanime.ui.theme.WaveIcons
import com.waveanime.ui.util.rememberIsTv
import com.waveanime.ui.util.tvClickable
import com.waveanime.ui.util.tvFocusOutline
import kotlinx.coroutines.launch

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

    Column(modifier = modifier.fillMaxSize()) {
        // Clean mobile top bar sitting above the framed Hero card (just like the Web app)
        if (!isTv) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(34.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_foreground),
                        contentDescription = "WaveAnime",
                        colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onPrimaryContainer),
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Text(
                    text = "WaveAnime",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 21.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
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
                            WaveIcon(
                                icon = WaveIcons.WifiOff,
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
                                    modifier = Modifier.align(Alignment.TopCenter)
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
    val isTv = rememberIsTv()
    val coroutineScope = rememberCoroutineScope()
    val seasonTitle = buildString {
        append("Aperçu de la saison ")
        val seasonName = MediaUrl.getSeasonName(data.currentReleaseDate?.releaseSeason)
        if (seasonName.isNotBlank()) append(seasonName.lowercase())
        data.currentReleaseDate?.releaseYear?.let { append(" $it") }
    }.trim().ifBlank { "Saison en cours" }

    val groupedNewEpisodes = remember(s.releasedEpisodes) {
        s.releasedEpisodes.groupBy { ep ->
            ep.releasedTimestamp?.let { DateFormatters.formatReleaseDayHeader(it) } ?: "Récents"
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = if (isTv) 12.dp else 4.dp,
            bottom = if (isTv) 32.dp else 116.dp
        ),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        if (data.heroes.isNotEmpty()) {
            item(key = "hero") {
                HeroCarousel(
                    heroes = data.heroes,
                    onHeroClick = { onAnimeClick(it.id) },
                    modifier = Modifier.onFocusChanged { focus ->
                        if (isTv && focus.hasFocus && (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0)) {
                            coroutineScope.launch { listState.animateScrollToItem(0) }
                        }
                    }
                )
            }
        }

        // Continuer à regarder: Vertical list on mobile (Web-inspired), LazyRow on TV
        if (s.resumes.isNotEmpty()) {
            item(key = "resumes_section") {
                Section(title = "Continuer à regarder") {
                    if (isTv) {
                        val firstResumeFocus = remember { FocusRequester() }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.focusRestorer(firstResumeFocus)
                        ) {
                            itemsIndexed(s.resumes, key = { _, it -> it.id }) { index, item ->
                                EpisodeCard(
                                    episode = item.toEpisodeCardData(),
                                    onPlayClick = { onEpisodeClick(item.id) },
                                    onSeriesClick = { onAnimeClick(item.serieId) },
                                    showSeriesTitleAsPrimary = true,
                                    modifier = Modifier
                                        .width(316.dp)
                                        .height(104.dp)
                                        .then(if (index == 0) Modifier.focusRequester(firstResumeFocus) else Modifier)
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            s.resumes.take(4).forEach { item ->
                                EpisodeCard(
                                    episode = item.toEpisodeCardData(),
                                    onPlayClick = { onEpisodeClick(item.id) },
                                    onSeriesClick = { onAnimeClick(item.serieId) },
                                    showSeriesTitleAsPrimary = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }

        // Nouveaux épisodes: Grouped by day in vertical list on mobile (Web-inspired), LazyRow on TV
        if (s.releasedEpisodes.isNotEmpty()) {
            item(key = "released_episodes_section") {
                Section(title = "Nouveaux épisodes") {
                    if (isTv) {
                        val firstEpisodeFocus = remember { FocusRequester() }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.focusRestorer(firstEpisodeFocus)
                        ) {
                            itemsIndexed(s.releasedEpisodes, key = { _, it -> it.id }) { index, item ->
                                EpisodeCard(
                                    episode = item.toEpisodeCardData(),
                                    onPlayClick = { onEpisodeClick(item.id) },
                                    onSeriesClick = { onAnimeClick(item.serieId) },
                                    showSeriesTitleAsPrimary = true,
                                    showReleaseHour = true,
                                    modifier = Modifier
                                        .width(316.dp)
                                        .height(104.dp)
                                        .then(if (index == 0) Modifier.focusRequester(firstEpisodeFocus) else Modifier)
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            groupedNewEpisodes.forEach { (dayLabel, episodes) ->
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = dayLabel,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    episodes.forEach { item ->
                                        EpisodeCard(
                                            episode = item.toEpisodeCardData(),
                                            onPlayClick = { onEpisodeClick(item.id) },
                                            onSeriesClick = { onAnimeClick(item.serieId) },
                                            showSeriesTitleAsPrimary = true,
                                            showReleaseHour = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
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
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        content()
    }
}

@Composable
private fun AnimePosterRow(
    items: List<AnimeItem>,
    onAnimeClick: (String) -> Unit
) {
    val firstPosterFocus = remember { FocusRequester() }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.focusRestorer(firstPosterFocus)
    ) {
        itemsIndexed(items, key = { _, it -> it.id }) { index, item ->
            AnimePosterCard(
                item = item,
                onClick = { onAnimeClick(item.id) },
                modifier = if (index == 0) Modifier.focusRequester(firstPosterFocus) else Modifier
            )
        }
    }
}

@Composable
private fun AnimePosterCard(
    item: AnimeItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(18.dp)
    val popularityScore = item.score?.takeIf { it > 0.0 }
    val hasNewEpisodes = remember(item.lastReleasedEpisodeTimestamp) {
        DateFormatters.isRecentRelease(item.lastReleasedEpisodeTimestamp)
    }

    Column(
        modifier = modifier
            .width(134.dp)
            .tvClickable(shape = shape, onClick = onClick)
            .padding(6.dp),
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
                            WaveIcon(
                                icon = WaveIcons.LocalFireDepartment,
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

                // Bottom banner pill when new episodes dropped recently (Web-inspired + MD3E)
                if (hasNewEpisodes) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                    ) {
                        Text(
                            text = "NOUVEAUX ÉPISODES",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            lineHeight = 11.sp,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
        Text(
            text = item.title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
    }
}
