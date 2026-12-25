package com.waveanime.ui.screens.catalog

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.waveanime.data.model.SearchAnimeItem
import com.waveanime.data.util.MediaUrl
import com.waveanime.ui.components.WaveAsyncImage
import com.waveanime.ui.theme.WaveRatingGold
import com.waveanime.ui.util.rememberIsTv
import com.waveanime.ui.util.tvClickable
import com.waveanime.ui.util.tvFocusOutline
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    var showFilterModal by remember { mutableStateOf(false) }

    val activeExtraFiltersCount = (if (selectedOrder != SortOrder.AZ) 1 else 0) +
        (if (selectedFormat != null) 1 else 0)

    Column(modifier = modifier.fillMaxSize()) {
        // Horizontal filter bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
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
                    modifier = Modifier.tvFocusOutline(shape = RoundedCornerShape(50))
                ) {
                    Icon(Icons.Rounded.FilterList, contentDescription = "Trier et filtrer")
                }
            }

            LazyRow(
                modifier = Modifier.weight(1f),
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
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.tvFocusOutline(shape = RoundedCornerShape(8.dp))
                        )
                    }
                }

                item(key = "all_genres") {
                    FilterChip(
                        selected = selectedGenre == null,
                        onClick = { viewModel.onGenreSelected(null) },
                        label = { Text("Tous") },
                        modifier = Modifier.tvFocusOutline(shape = RoundedCornerShape(8.dp))
                    )
                }
                items(genres, key = { it.id }) { genre ->
                    FilterChip(
                        selected = selectedGenre?.id == genre.id,
                        onClick = { viewModel.onGenreSelected(genre) },
                        label = { Text(genre.name) },
                        modifier = Modifier.tvFocusOutline(shape = RoundedCornerShape(8.dp))
                    )
                }
            }
        }

        // Results grid
        Box(modifier = Modifier.weight(1f)) {
            when (val state = uiState) {
                is CatalogUiState.Loading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }

                is CatalogUiState.Error -> {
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
                            modifier = Modifier.size(44.dp)
                        )
                        Text(text = state.message, color = MaterialTheme.colorScheme.onSurface)
                        Button(
                            onClick = { viewModel.loadSeries() },
                            modifier = Modifier.tvFocusOutline(shape = RoundedCornerShape(50))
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
                                    modifier = Modifier.tvFocusOutline(shape = RoundedCornerShape(50))
                                ) {
                                    Text("Effacer les filtres")
                                }
                            }
                        }
                    } else {
                        val grid: @Composable () -> Unit = {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(if (isTv) 140.dp else 112.dp),
                                contentPadding = PaddingValues(16.dp),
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
                                isRefreshing = isRefreshing,
                                onRefresh = { viewModel.refresh() },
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

    // Filter controls: TV-friendly AlertDialog on TV, ModalBottomSheet on Mobile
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
                    FilterOptionsContent(
                        selectedOrder = selectedOrder,
                        selectedFormat = selectedFormat,
                        onOrderSelected = { viewModel.onOrderSelected(it) },
                        onFormatSelected = { viewModel.onFormatSelected(it) }
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = { showFilterModal = false },
                        modifier = Modifier.tvFocusOutline(shape = RoundedCornerShape(50))
                    ) {
                        Text("Fermer")
                    }
                }
            )
        } else {
            ModalBottomSheet(onDismissRequest = { showFilterModal = false }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Trier & Filtrer",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    FilterOptionsContent(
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterOptionsContent(
    selectedOrder: SortOrder,
    selectedFormat: String?,
    onOrderSelected: (SortOrder) -> Unit,
    onFormatSelected: (String?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            text = "Ordre",
            style = MaterialTheme.typography.titleMedium
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SortOrder.entries.forEach { order ->
                FilterChip(
                    selected = selectedOrder == order,
                    onClick = { onOrderSelected(order) },
                    label = { Text(order.label) },
                    modifier = Modifier.tvFocusOutline(shape = RoundedCornerShape(8.dp))
                )
            }
        }

        Text(
            text = "Format",
            style = MaterialTheme.typography.titleMedium
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                null to "Tous",
                "serie" to "Séries",
                "movie" to "Films"
            ).forEach { (format, label) ->
                FilterChip(
                    selected = selectedFormat == format,
                    onClick = { onFormatSelected(format) },
                    label = { Text(label) },
                    modifier = Modifier.tvFocusOutline(shape = RoundedCornerShape(8.dp))
                )
            }
        }
    }
}

@Composable
private fun CatalogItemCard(anime: SearchAnimeItem, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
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
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = WaveRatingGold,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = String.format(Locale.US, "%.1f", score),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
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
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
        val meta = buildString {
            append(if (anime.format.equals("movie", ignoreCase = true)) "Film" else "Série")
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
