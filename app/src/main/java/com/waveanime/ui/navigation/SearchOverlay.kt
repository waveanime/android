package com.waveanime.ui.navigation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.waveanime.data.model.SearchAnimeItem
import com.waveanime.data.util.MediaUrl
import com.waveanime.ui.components.WaveAsyncImage
import com.waveanime.ui.components.WaveEmptyState
import com.waveanime.ui.components.WaveErrorState
import com.waveanime.ui.theme.RatingStarColor
import com.waveanime.ui.theme.WaveIcon
import com.waveanime.ui.theme.WaveIcons
import com.waveanime.ui.util.tvClickable
import com.waveanime.ui.util.tvFocusOutline
import java.util.Locale

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SearchScaffold(
    searchQuery: String,
    searchState: SearchUiState,
    isTv: Boolean,
    focusRequester: FocusRequester,
    keyboardController: SoftwareKeyboardController?,
    onQueryChange: (String) -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
    onAnimeSelect: (String) -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.tvFocusOutline(shape = CircleShape)
                        ) {
                            WaveIcon(WaveIcons.ArrowBack, contentDescription = "Retour")
                        }

                        TextField(
                            value = searchQuery,
                            onValueChange = onQueryChange,
                            placeholder = { Text("Rechercher un anime...") },
                            singleLine = true,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                disabledContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(focusRequester)
                        )

                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onQueryChange("") },
                                modifier = Modifier.tvFocusOutline(shape = CircleShape)
                            ) {
                                WaveIcon(WaveIcons.Close, contentDescription = "Effacer")
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        LaunchedEffect(Unit) {
            if (!isTv || searchQuery.isEmpty()) {
                try {
                    focusRequester.requestFocus()
                } catch (_: Exception) {
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (searchState) {
                is SearchUiState.Idle -> {
                    WaveEmptyState(
                        icon = WaveIcons.Search,
                        message = "Recherche un anime par son titre",
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                is SearchUiState.Loading -> {
                    ContainedLoadingIndicator(modifier = Modifier.align(Alignment.Center))
                }

                is SearchUiState.Error -> {
                    WaveErrorState(
                        message = searchState.message,
                        onRetry = onRetry,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                is SearchUiState.Success -> {
                    if (searchState.items.isEmpty()) {
                        WaveEmptyState(
                            icon = WaveIcons.Search,
                            message = "Aucun anime trouvé pour « $searchQuery »",
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(searchState.items, key = { it.id }) { anime ->
                                SearchResultRow(
                                    anime = anime,
                                    onClick = {
                                        keyboardController?.hide()
                                        onAnimeSelect(anime.id)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultRow(anime: SearchAnimeItem, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = shape,
        modifier = Modifier
            .fillMaxWidth()
            .tvClickable(shape = shape, focusedScale = 1.02f, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            WaveAsyncImage(
                url = MediaUrl.poster(anime.id),
                contentDescription = anime.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(58.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(12.dp))
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = anime.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = buildString {
                            append(MediaUrl.formatLabel(anime.format))
                            anime.releaseYear?.let { append(" • $it") }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    anime.score?.takeIf { it > 0.0 }?.let { score ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            WaveIcon(
                                icon = WaveIcons.StarFilled,
                                contentDescription = null,
                                tint = RatingStarColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = String.format(Locale.US, "%.1f", score),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}
