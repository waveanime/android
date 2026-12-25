package com.waveanime.ui.screens.catalog

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.waveanime.data.model.SearchAnimeItem
import com.waveanime.data.util.MediaUrl
import com.waveanime.ui.components.WaveAsyncImage
import com.waveanime.ui.theme.RatingStarColor
import com.waveanime.ui.theme.WaveIcon
import com.waveanime.ui.theme.WaveIcons
import com.waveanime.ui.util.rememberIsTv
import com.waveanime.ui.util.tvClickable
import com.waveanime.ui.util.tvFocusOutline
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class
)
@Composable
fun CatalogScreen(
    onAnimeClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CatalogViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val genres by viewModel.genres.collectAsState()
    val selectedGenre by viewModel.selectedGenre.collectAsState()
    val selectedOrder by viewModel.selectedOrder.collectAsState()
    val selectedFormat by viewModel.selectedFormat.collectAsState()

    val isTv = rememberIsTv()
    val refreshState = rememberPullToRefreshState()
    val gridState = rememberLazyGridState()
    val coroutineScope = rememberCoroutineScope()
    var showFilterModal by remember { mutableStateOf(false) }

    val activeExtraFiltersCount = (if (selectedOrder != SortOrder.AZ) 1 else 0) +
        (if (selectedFormat != null) 1 else 0)

    Column(modifier = modifier.fillMaxSize()) {
        // Expressive horizontal filter bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { focus ->
                    if (isTv && focus.hasFocus && (gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0)) {
                        coroutineScope.launch { gridState.animateScrollToItem(0) }
                    }
                }
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BadgedBox(
                badge = {
                    if (activeExtraFiltersCount > 0) {
                        Badge(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ) {
                            Text("$activeExtraFiltersCount")
                        }
                    }
                }
            ) {
                FilledTonalIconButton(
                    onClick = { showFilterModal = true },
                    modifier = Modifier.tvFocusOutline(shape = CircleShape)
                ) {
                    WaveIcon(WaveIcons.FilterList, contentDescription = "Trier et filtrer")
                }
            }

            val allGenresFocus = remember { FocusRequester() }
            LazyRow(
                modifier = Modifier
                    .weight(1f)
                    .focusRestorer(allGenresFocus),
                contentPadding = PaddingValues(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (activeExtraFiltersCount > 0 || selectedGenre != null) {
                    item(key = "reset") {
                        InputChip(
                            selected = false,
                            onClick = { viewModel.resetFilters() },
                            label = { Text("Réinitialiser") },
                            trailingIcon = {
                                WaveIcon(
                                    WaveIcons.Close,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            shape = CircleShape,
                            modifier = Modifier.tvFocusOutline(shape = CircleShape)
                        )
                    }
                }

                item(key = "all_genres") {
                    FilterChip(
                        selected = selectedGenre == null,
                        onClick = { viewModel.onGenreSelected(null) },
                        label = { Text("Tous") },
                        shape = CircleShape,
                        modifier = Modifier
                            .focusRequester(allGenresFocus)
                            .tvFocusOutline(shape = CircleShape)
                    )
                }
                items(genres, key = { it.id }) { genre ->
                    FilterChip(
                        selected = selectedGenre?.id == genre.id,
                        onClick = { viewModel.onGenreSelected(genre) },
                        label = { Text(genre.name) },
                        shape = CircleShape,
                        modifier = Modifier.tvFocusOutline(shape = CircleShape)
                    )
                }
            }
        }

        // Results grid
        Box(modifier = Modifier.weight(1f)) {
            when (val state = uiState) {
                is CatalogUiState.Loading -> {
                    ContainedLoadingIndicator(modifier = Modifier.align(Alignment.Center))
                }

                is CatalogUiState.Error -> {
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
                            WaveIcon(
                                icon = WaveIcons.WifiOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                        Text(text = state.message, color = MaterialTheme.colorScheme.onSurface)
                        Button(
                            onClick = { viewModel.loadSeries() },
                            modifier = Modifier.tvFocusOutline(shape = CircleShape)
                        ) {
                            Text("Réessayer")
                        }
                    }
                }

                is CatalogUiState.Success -> {
                    if (state.items.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Aucun anime trouvé avec ces filtres",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (selectedGenre != null || activeExtraFiltersCount > 0) {
                                FilledTonalButton(
                                    onClick = { viewModel.resetFilters() },
                                    modifier = Modifier.tvFocusOutline(shape = CircleShape)
                                ) {
                                    Text("Effacer les filtres")
                                }
                            }
                        }
                    } else {
                        val grid: @Composable () -> Unit = {
                            LazyVerticalGrid(
                                state = gridState,
                                columns = GridCells.Adaptive(if (isTv) 144.dp else 112.dp),
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 16.dp,
                                    bottom = if (isTv) 32.dp else 112.dp
                                ),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(state.items, key = { it.id }) { anime ->
                                    CatalogItemCard(
                                        anime = anime,
                                        onClick = { onAnimeClick(anime.id) }
                                    )
                                }
                            }
                        }

                        if (isTv) {
                            grid()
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
                                grid()
                            }
                        }
                    }
                }
            }
        }
    }

    // Filter controls with MD3E connected ToggleButton groups
    if (showFilterModal) {
        if (isTv) {
            AlertDialog(
                onDismissRequest = { showFilterModal = false },
                title = {
                    Text(
                        text = "Trier & Filtrer",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    ExpressiveFilterOptionsContent(
                        selectedOrder = selectedOrder,
                        selectedFormat = selectedFormat,
                        onOrderSelected = { viewModel.onOrderSelected(it) },
                        onFormatSelected = { viewModel.onFormatSelected(it) }
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = { showFilterModal = false },
                        modifier = Modifier.tvFocusOutline(shape = CircleShape)
                    ) {
                        Text("Fermer")
                    }
                }
            )
        } else {
            ModalBottomSheet(
                onDismissRequest = { showFilterModal = false },
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Text(
                        text = "Trier & Filtrer",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    ExpressiveFilterOptionsContent(
                        selectedOrder = selectedOrder,
                        selectedFormat = selectedFormat,
                        onOrderSelected = { viewModel.onOrderSelected(it) },
                        onFormatSelected = { viewModel.onFormatSelected(it) }
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressiveFilterOptionsContent(
    selectedOrder: SortOrder,
    selectedFormat: String?,
    onOrderSelected: (SortOrder) -> Unit,
    onFormatSelected: (String?) -> Unit
) {
    val orders = SortOrder.entries
    val formats = listOf(
        null to "Tous",
        "serie" to "Séries",
        "movie" to "Films",
        "kai" to "Kai"
    )

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Ordre",
                style = MaterialTheme.typography.titleMedium
            )
            // MD3E Connected Button Group
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
            ) {
                orders.forEachIndexed { index, order ->
                    val shapes = when (index) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        orders.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    }
                    FilledTonalToggleButton(
                        checked = selectedOrder == order,
                        onCheckedChange = { if (it) onOrderSelected(order) },
                        shapes = shapes,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .tvFocusOutline(shape = RoundedCornerShape(14.dp), focusedScale = 1.03f)
                    ) {
                        Text(
                            text = order.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Format",
                style = MaterialTheme.typography.titleMedium
            )
            // MD3E Connected Button Group
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
            ) {
                formats.forEachIndexed { index, (format, label) ->
                    val shapes = when (index) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        formats.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    }
                    FilledTonalToggleButton(
                        checked = selectedFormat == format,
                        onCheckedChange = { if (it) onFormatSelected(format) },
                        shapes = shapes,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .tvFocusOutline(shape = RoundedCornerShape(14.dp), focusedScale = 1.03f)
                    ) {
                        Text(
                            text = label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogItemCard(anime: SearchAnimeItem, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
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
                    url = MediaUrl.poster(anime.id),
                    contentDescription = anime.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                anime.score?.takeIf { it > 0.0 }?.let { score ->
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.92f),
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            WaveIcon(
                                icon = WaveIcons.StarFilled,
                                contentDescription = null,
                                tint = RatingStarColor,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = String.format(Locale.US, "%.1f", score),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }
        Text(
            text = anime.title,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
        val meta = buildString {
            append(MediaUrl.formatLabel(anime.format))
            anime.releaseYear?.let { append(" • $it") }
        }
        Text(
            text = meta,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
    }
}
