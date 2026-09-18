package com.waveanime.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Water
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.waveanime.data.model.SearchAnimeItem
import com.waveanime.data.util.MediaUrl
import com.waveanime.ui.screens.catalog.CatalogScreen
import com.waveanime.ui.screens.detail.SeriesDetailScreen
import com.waveanime.ui.screens.home.HomeScreen
import com.waveanime.ui.screens.watch.WatchScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(searchViewModel: SearchViewModel = viewModel()) {
    var selectedItem by remember { mutableStateOf(NavItem.HOME) }
    var isSearchActive by remember { mutableStateOf(false) }

    // États de navigation vers les pages spécifiques
    var selectedSerieId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedEpisodeId by rememberSaveable { mutableStateOf<String?>(null) }

    val searchQuery by searchViewModel.query.collectAsState()
    val searchResults by searchViewModel.results.collectAsState()
    val isSearching by searchViewModel.isLoading.collectAsState()

    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    // -------------------------------------------------------------
    // 1. Lecteur Vidéo (Priorité 1 : au-dessus de tout le reste)
    // -------------------------------------------------------------
    if (selectedEpisodeId != null) {
        WatchScreen(
            episodeId = selectedEpisodeId!!,
            onBackClick = { selectedEpisodeId = null },
            onNextEpisodeClick = { nextId -> selectedEpisodeId = nextId }
        )
        return
    }

    // -------------------------------------------------------------
    // 2. Fiche Série (Priorité 2 : par-dessus la bottom bar)
    // -------------------------------------------------------------
    if (selectedSerieId != null) {
        BackHandler { selectedSerieId = null }
        SeriesDetailScreen(
            serieId = selectedSerieId!!,
            onBackClick = { selectedSerieId = null },
            onEpisodeClick = { epId -> selectedEpisodeId = epId }
        )
        return
    }

    // -------------------------------------------------------------
    // 3. Barre de recherche plein écran
    // -------------------------------------------------------------
    BackHandler(enabled = isSearchActive) {
        isSearchActive = false
        searchViewModel.onQueryChange("")
    }

    if (isSearchActive) {
        SearchScaffold(
            searchQuery = searchQuery,
            searchResults = searchResults,
            isSearching = isSearching,
            focusRequester = focusRequester,
            keyboardController = keyboardController,
            onQueryChange = { searchViewModel.onQueryChange(it) },
            onClose = {
                isSearchActive = false
                searchViewModel.onQueryChange("")
            },
            onAnimeSelect = { id ->
                isSearchActive = false
                selectedSerieId = id
            }
        )
        return
    }

    // -------------------------------------------------------------
    // 4. Écran standard avec Bottom Navigation & TopBar adaptative
    // -------------------------------------------------------------
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            // Sur la page d'accueil, le Hero monte jusqu'en haut, donc on n'affiche la TopBar que sur les autres onglets
            if (selectedItem != NavItem.HOME) {
                TopAppBar(
                    title = {
                        Text(
                            text = selectedItem.title,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                    },
                    actions = {
                        IconButton(onClick = { isSearchActive = true }) {
                            Icon(Icons.Rounded.Search, contentDescription = "Recherche")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    )
                )
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 3.dp
            ) {
                NavItem.entries.forEach { item ->
                    val isSelected = selectedItem == item
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = { selectedItem = item },
                        icon = {
                            Icon(
                                imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = item.title
                            )
                        },
                        label = {
                            Text(
                                text = item.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    // Pour la Home on laisse le hero monter en haut (0.dp de padding top), mais on applique le padding top aux autres écrans (Catalogue, etc.) pour ne pas masquer le contenu
                    top = if (selectedItem == NavItem.HOME) 0.dp else innerPadding.calculateTopPadding(),
                    bottom = innerPadding.calculateBottomPadding()
                )
        ) {
            AnimatedContent(
                targetState = selectedItem,
                transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(200)) },
                modifier = Modifier.fillMaxSize(),
                label = "TabSwitch"
            ) { destination ->
                when (destination) {
                    NavItem.HOME -> HomeScreen(
                        onAnimeClick = { selectedSerieId = it },
                        onEpisodeClick = { selectedEpisodeId = it }
                    )
                    NavItem.CATALOG -> CatalogScreen(
                        onAnimeClick = { selectedSerieId = it }
                    )
                    NavItem.WAVELISTS -> PlaceholderScreen("Mes Wavelists")
                    NavItem.PLANNING -> PlaceholderScreen("Planning")
                    NavItem.PROFILE -> PlaceholderScreen("Profil")
                }
            }

            // TopBar flottante transparente exclusive à la Home
            if (selectedItem == NavItem.HOME) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Water,
                            contentDescription = "WaveAnime",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = "WaveAnime",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = Color.White
                        )
                    }

                    IconButton(
                        onClick = { isSearchActive = true },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = Color.Black.copy(alpha = 0.4f),
                            contentColor = Color.White
                        )
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = "Rechercher")
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchScaffold(
    searchQuery: String,
    searchResults: List<SearchAnimeItem>,
    isSearching: Boolean,
    focusRequester: FocusRequester,
    keyboardController: androidx.compose.ui.platform.SoftwareKeyboardController?,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    onAnimeSelect: (String) -> Unit
) {
    Scaffold(
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour")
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
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Effacer")
                        }
                    }
                }
            }
        }
    ) { padding ->
        LaunchedEffect(Unit) {
            focusRequester.requestFocus()
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (isSearching) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            } else if (searchQuery.isNotBlank() && searchResults.isEmpty()) {
                Text(
                    text = "Aucun anime trouvé",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(searchResults, key = { it.id }) { anime ->
                        SearchResultRow(anime = anime, onClick = { onAnimeSelect(anime.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultRow(anime: SearchAnimeItem, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = MediaUrl.poster(anime.id),
            contentDescription = anime.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .width(60.dp)
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(8.dp))
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = anime.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = buildString {
                    append(anime.format.uppercase())
                    anime.releaseYear?.let { append(" • $it") }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PlaceholderScreen(name: String) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(text = name, style = MaterialTheme.typography.titleMedium)
    }
}