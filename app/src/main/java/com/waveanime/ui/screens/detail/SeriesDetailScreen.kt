package com.waveanime.ui.screens.detail

import android.content.Intent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.waveanime.data.model.GenreItem
import com.waveanime.data.model.SeriesDetailResponse
import com.waveanime.data.util.MediaUrl
import com.waveanime.ui.components.EpisodeCard
import com.waveanime.ui.components.WaveErrorState
import com.waveanime.ui.components.toEpisodeCardData
import com.waveanime.ui.theme.WaveIcon
import com.waveanime.ui.theme.WaveIcons
import com.waveanime.ui.util.rememberIsTv
import com.waveanime.ui.util.shareText
import com.waveanime.ui.util.tvClickable
import com.waveanime.ui.util.tvFocusOutline
import com.waveanime.ui.util.tvScrollToTopOnFocus
import kotlinx.coroutines.launch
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
    val isTv = rememberIsTv()
    val coroutineScope = rememberCoroutineScope()

    val topBarAlpha by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) {
                0.96f
            } else {
                (listState.firstVisibleItemScrollOffset / 340f).coerceIn(0f, 0.96f)
            }
        }
    }

    LaunchedEffect(serieId) {
        viewModel.loadSeries(serieId)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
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
                    WaveErrorState(
                        message = s.message,
                        onRetry = { viewModel.retry() },
                        modifier = Modifier.align(Alignment.Center)
                    )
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
                        .tvScrollToTopOnFocus(listState)
                        .tvFocusOutline(shape = CircleShape)
                        .background(
                            Color.Black.copy(alpha = (0.5f * (1f - topBarAlpha)).coerceAtLeast(0f)),
                            CircleShape
                        )
                ) {
                    WaveIcon(
                        icon = WaveIcons.ArrowBack,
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
    val context = LocalContext.current
    val isTv = rememberIsTv()
    val config = LocalConfiguration.current
    val useLandscapeArtwork = isTv || config.screenWidthDp >= 600
    val headerHeight = when {
        isTv -> 250.dp
        useLandscapeArtwork -> 320.dp
        else -> 450.dp
    }
    val episodeColumns = if (isTv || config.screenWidthDp >= 720) 2 else 1
    val primaryCtaFocusRequester = remember(data.serie.id) { FocusRequester() }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(isTv, data.serie.id) {
        if (isTv) {
            try {
                primaryCtaFocusRequester.requestFocus()
            } catch (_: Exception) {
            }
        }
    }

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

    fun shareSeries() {
        val url = MediaUrl.serieWebUrl(data.serie.id)
        shareText(
            context = context,
            subject = data.serie.displayTitle,
            text = "${data.serie.displayTitle}\n$url",
            chooserTitle = "Partager l'anime"
        )
    }

    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerLowest

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 44.dp)
    ) {
        item(key = "header") {
            SeriesDetailArtworkHeader(
                serie = data.serie,
                headerHeight = headerHeight,
                useLandscapeArtwork = useLandscapeArtwork,
                surfaceColor = surfaceColor
            )
        }

        // On TV, place primary Play CTA right below header so D-Pad focus lands immediately on screen
        if (isTv && primaryEpisode != null) {
            item(key = "tv_primary_cta") {
                val isResume = (primaryEpisode.progressTime ?: 0.0) > 0.0
                val ctaLabel = if (isResume) {
                    "Reprendre • S${primaryEpisode.seasonNumber} E${primaryEpisode.formattedNumber}"
                } else {
                    "Regarder • S${primaryEpisode.seasonNumber} E${primaryEpisode.formattedNumber}"
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRestorer(primaryCtaFocusRequester)
                        .focusGroup()
                        .tvScrollToTopOnFocus(listState)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { onEpisodeClick(primaryEpisode.id) },
                        shape = CircleShape,
                        modifier = Modifier
                            .height(48.dp)
                            .focusRequester(primaryCtaFocusRequester)
                            .tvFocusOutline(shape = CircleShape, focusedScale = 1.04f)
                    ) {
                        WaveIcon(
                            icon = WaveIcons.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = ctaLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (firstEpisode != null && firstEpisode.id != primaryEpisode.id) {
                        FilledTonalButton(
                            onClick = { onEpisodeClick(firstEpisode.id) },
                            shape = CircleShape,
                            modifier = Modifier
                                .height(48.dp)
                                .tvFocusOutline(shape = CircleShape, focusedScale = 1.04f)
                        ) {
                            Text("Premier épisode")
                        }
                    }
                }
            }
        }

        // Synopsis right below title (Web-inspired)
        val synopsis = currentSeason?.synopsis?.takeIf { it.isNotBlank() }
            ?: seasons.firstNotNullOfOrNull { it.synopsis?.takeIf { s -> s.isNotBlank() } }
        if (!synopsis.isNullOrBlank()) {
            item(key = "synopsis") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .animateContentSize()
                ) {
                    Text(
                        text = synopsis,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (isSynopsisExpanded) Int.MAX_VALUE else 4,
                        overflow = TextOverflow.Ellipsis
                    )
                    TextButton(
                        onClick = { isSynopsisExpanded = !isSynopsisExpanded },
                        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 0.dp),
                        modifier = Modifier.tvFocusOutline(shape = CircleShape)
                    ) {
                        Text(
                            text = if (isSynopsisExpanded) "Réduire" else "Lire la suite",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Differentiated Genres (neutral, clickable -> Catalog) & Themes (accented secondaryContainer)
        if (data.genres.isNotEmpty() || data.themes.isNotEmpty()) {
            item(key = "tags") {
                val firstGenreFocus = remember { FocusRequester() }
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (data.genres.isNotEmpty()) {
                                Modifier.focusRestorer(firstGenreFocus).focusGroup()
                            } else {
                                Modifier
                            }
                        )
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    data.genres.forEachIndexed { index, genre ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .then(if (index == 0) Modifier.focusRequester(firstGenreFocus) else Modifier)
                                .tvClickable(shape = RoundedCornerShape(10.dp)) {
                                    onGenreClick(genre)
                                }
                        ) {
                            Text(
                                text = genre.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                    data.themes.forEach { theme ->
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = theme.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        item(key = "metadata_card") {
            SeriesMetadataCard(
                format = data.serie.format,
                currentSeason = currentSeason,
                episodeCount = filteredEpisodes.size
            )
        }

        // Season selector: MD3E Connected Button Group (2..4 seasons) or PrimaryScrollableTabRow (5+)
        if (seasons.size in 2..4) {
            item(key = "seasons_group") {
                val firstSeasonFocus = remember { FocusRequester() }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRestorer(firstSeasonFocus)
                        .focusGroup()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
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
                                .then(if (index == 0) Modifier.focusRequester(firstSeasonFocus) else Modifier)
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
                    modifier = Modifier.padding(top = 4.dp)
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

        data.ratings?.takeIf { it.average > 0.0 }?.let { rating ->
            item(key = "rating_stars") {
                SeriesRatingRow(rating = rating)
            }
        }

        // Primary CTA Row (Mobile): MD3E SplitButtonLayout ("Regarder / Reprendre") + Share button
        if (!isTv && primaryEpisode != null) {
            item(key = "primary_cta") {
                val isResume = (primaryEpisode.progressTime ?: 0.0) > 0.0
                val ctaLabel = if (isResume) {
                    "Reprendre • S${primaryEpisode.seasonNumber} E${primaryEpisode.formattedNumber}"
                } else {
                    "Regarder • S${primaryEpisode.seasonNumber} E${primaryEpisode.formattedNumber}"
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRestorer(primaryCtaFocusRequester)
                        .focusGroup()
                        .tvScrollToTopOnFocus(listState)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        SplitButtonLayout(
                            leadingButton = {
                                SplitButtonDefaults.LeadingButton(
                                    onClick = { onEpisodeClick(primaryEpisode.id) },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .tvFocusOutline(shape = CircleShape, focusedScale = 1.02f)
                                ) {
                                    WaveIcon(
                                        icon = WaveIcons.PlayArrow,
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
                                    WaveIcon(
                                        icon = WaveIcons.KeyboardArrowDown,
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
                                    text = { Text("Premier épisode (S${first.seasonNumber} E${first.formattedNumber})") },
                                    onClick = {
                                        splitMenuExpanded = false
                                        onEpisodeClick(first.id)
                                    }
                                )
                            }
                            if (latestEpisode != null && latestEpisode.id != firstEpisode?.id) {
                                DropdownMenuItem(
                                    text = { Text("Dernier épisode (S${latestEpisode.seasonNumber} E${latestEpisode.formattedNumber})") },
                                    onClick = {
                                        splitMenuExpanded = false
                                        onEpisodeClick(latestEpisode.id)
                                    }
                                )
                            }
                        }
                    }

                    FilledTonalIconButton(
                        onClick = { shareSeries() },
                        modifier = Modifier
                            .size(48.dp)
                            .tvFocusOutline(shape = CircleShape)
                    ) {
                        WaveIcon(
                            icon = WaveIcons.Share,
                            contentDescription = "Partager l'anime"
                        )
                    }
                }
            }
        }

        // Episodes section header
        item(key = "episodes_header") {
            Column(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Épisodes (${filteredEpisodes.size})",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold
                )
                currentSeason?.title?.takeIf { it.isNotBlank() }?.let { seasonTitle ->
                    Text(
                        text = seasonTitle,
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
        } else if (episodeColumns == 1) {
            items(filteredEpisodes, key = { it.id }) { episode ->
                EpisodeCard(
                    episode = episode.toEpisodeCardData(data.serie.displayTitle),
                    onPlayClick = { onEpisodeClick(episode.id) },
                    showSeriesTitleAsPrimary = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 5.dp)
                )
            }
        } else {
            val rows = filteredEpisodes.chunked(episodeColumns)
            items(rows, key = { row -> row.first().id }) { rowEpisodes ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    rowEpisodes.forEach { episode ->
                        EpisodeCard(
                            episode = episode.toEpisodeCardData(data.serie.displayTitle),
                            onPlayClick = { onEpisodeClick(episode.id) },
                            showSeriesTitleAsPrimary = false,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(episodeColumns - rowEpisodes.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
