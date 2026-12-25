package com.waveanime.ui.navigation

import androidx.activity.BackEventCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.waveanime.data.api.ApiClient
import com.waveanime.data.auth.AuthCallbackBus
import com.waveanime.data.auth.OAuthCallbackEvent
import com.waveanime.data.model.GenreItem
import com.waveanime.ui.screens.catalog.CatalogScreen
import com.waveanime.ui.screens.catalog.CatalogViewModel
import com.waveanime.ui.screens.detail.SeriesDetailScreen
import com.waveanime.ui.screens.home.HomeScreen
import com.waveanime.ui.screens.home.HomeViewModel
import com.waveanime.ui.screens.profile.AuthUiState
import com.waveanime.ui.screens.profile.AuthViewModel
import com.waveanime.ui.screens.profile.ProfileScreen
import com.waveanime.ui.screens.profile.QrScannerScreen
import com.waveanime.ui.screens.profile.SessionsScreen
import com.waveanime.ui.screens.watch.WatchScreen
import com.waveanime.ui.theme.WaveIcons
import com.waveanime.ui.util.openExternalUrl
import com.waveanime.ui.util.rememberIsTv
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.CancellationException

private sealed interface AppOverlay {
    data object Search : AppOverlay
    data object QrScanner : AppOverlay
    data object Sessions : AppOverlay
    data class SeriesDetail(val serieId: String) : AppOverlay
    data class Watch(val episodeId: String) : AppOverlay
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MainScreen(
    searchViewModel: SearchViewModel = viewModel(),
    catalogViewModel: CatalogViewModel = viewModel(),
    homeViewModel: HomeViewModel = viewModel(),
    authViewModel: AuthViewModel = viewModel()
) {
    val isTv = rememberIsTv()
    val context = LocalContext.current

    var selectedTab by rememberSaveable { mutableStateOf(NavItem.HOME) }
    val overlayStack = remember { mutableStateListOf<AppOverlay>() }
    val authState by authViewModel.uiState.collectAsState()
    val signedInUser = (authState as? AuthUiState.SignedIn)?.user
    val userAvatarUrl = signedInUser?.avatarUrl
    val authVersion by authViewModel.authVersion.collectAsState()
    val pendingOAuthEvent by AuthCallbackBus.pendingEvent.collectAsState()

    // Handle Discord OAuth deep link callback returning from Chrome Custom Tabs
    LaunchedEffect(pendingOAuthEvent) {
        when (val event = pendingOAuthEvent) {
            is OAuthCallbackEvent.Code -> {
                AuthCallbackBus.consume()
                selectedTab = NavItem.PROFILE
                authViewModel.completeDiscordOAuth(event.code)
            }

            is OAuthCallbackEvent.Error -> {
                AuthCallbackBus.consume()
                selectedTab = NavItem.PROFILE
                authViewModel.reportAuthError(event.message)
            }

            null -> Unit
        }
    }

    // Refresh home feed automatically after login/logout so resumes & suggestions sync immediately
    LaunchedEffect(authVersion) {
        if (authVersion > 0) {
            homeViewModel.refresh()
        }
    }

    fun startDiscordLogin() {
        if (ApiClient.DISCORD_CLIENT_ID.isBlank()) {
            authViewModel.reportAuthError("Connexion Discord non configurée (WAVEANIME_DISCORD_CLIENT_ID manquant dans .env.properties).")
            return
        }
        val opened = openExternalUrl(context, ApiClient.buildDiscordAuthorizeUrl())
        if (!opened) {
            authViewModel.reportAuthError("Aucun navigateur disponible pour ouvrir Discord.")
        }
    }

    val searchQuery by searchViewModel.query.collectAsState()
    val searchState by searchViewModel.uiState.collectAsState()
    val searchFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    fun pushOverlay(overlay: AppOverlay) {
        if (overlayStack.lastOrNull() != overlay) {
            overlayStack.add(overlay)
        }
    }

    fun popOverlay() {
        if (overlayStack.isNotEmpty()) {
            val popped = overlayStack.removeAt(overlayStack.lastIndex)
            if (popped is AppOverlay.Search) {
                searchViewModel.onQueryChange("")
            } else if (popped is AppOverlay.Watch) {
                homeViewModel.refresh()
            }
        }
    }

    fun openGenreInCatalog(genre: GenreItem) {
        overlayStack.clear()
        searchViewModel.onQueryChange("")
        selectedTab = NavItem.CATALOG
        catalogViewModel.selectGenreFromDetail(genre)
    }

    val topOverlay = overlayStack.lastOrNull()
    val previousOverlay = overlayStack.getOrNull(overlayStack.lastIndex - 1)
    val supportsPredictiveBack = topOverlay is AppOverlay.SeriesDetail ||
        topOverlay is AppOverlay.Search ||
        topOverlay is AppOverlay.Sessions

    var backProgress by remember { mutableFloatStateOf(0f) }
    var backSwipeEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }

    LaunchedEffect(topOverlay) {
        backProgress = 0f
    }

    PredictiveBackHandler(enabled = supportsPredictiveBack) { progressFlow ->
        try {
            progressFlow.collect { event ->
                backSwipeEdge = event.swipeEdge
                backProgress = event.progress
            }
            backProgress = 0f
            popOverlay()
        } catch (_: CancellationException) {
            backProgress = 0f
        }
    }

    BackHandler(enabled = topOverlay == null && selectedTab != NavItem.HOME) {
        selectedTab = NavItem.HOME
    }

    @Composable
    fun RenderOverlay(overlay: AppOverlay) {
        when (overlay) {
            is AppOverlay.Watch -> {
                WatchScreen(
                    episodeId = overlay.episodeId,
                    userPreferences = signedInUser?.preferences,
                    isSignedIn = signedInUser != null,
                    onBackClick = { popOverlay() },
                    onNextEpisodeClick = { nextId ->
                        if (overlayStack.isNotEmpty()) {
                            overlayStack[overlayStack.lastIndex] = AppOverlay.Watch(nextId)
                        }
                    }
                )
            }

            is AppOverlay.SeriesDetail -> {
                SeriesDetailScreen(
                    serieId = overlay.serieId,
                    onBackClick = { popOverlay() },
                    onEpisodeClick = { epId -> pushOverlay(AppOverlay.Watch(epId)) },
                    onGenreClick = { genre -> openGenreInCatalog(genre) }
                )
            }

            is AppOverlay.QrScanner -> {
                QrScannerScreen(
                    onCodeScanned = { code ->
                        popOverlay()
                        authViewModel.claimRemoteCode(code)
                    },
                    onManualEntryClick = {
                        popOverlay()
                        authViewModel.openManualRemoteEntry()
                    },
                    onClose = { popOverlay() }
                )
            }

            is AppOverlay.Sessions -> {
                SessionsScreen(
                    authViewModel = authViewModel,
                    onBackClick = { popOverlay() }
                )
            }

            is AppOverlay.Search -> {
                SearchScaffold(
                    searchQuery = searchQuery,
                    searchState = searchState,
                    isTv = isTv,
                    focusRequester = searchFocusRequester,
                    keyboardController = keyboardController,
                    onQueryChange = { searchViewModel.onQueryChange(it) },
                    onRetry = { searchViewModel.retry() },
                    onClose = { popOverlay() },
                    onAnimeSelect = { serieId -> pushOverlay(AppOverlay.SeriesDetail(serieId)) }
                )
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (isTv) {
            // TV: Render ONLY the active screen so D-Pad focus stays 100% trapped inside the visible layer
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxSize()
            ) {
                if (topOverlay != null) {
                    key(topOverlay) {
                        RenderOverlay(topOverlay)
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        TvTopNavigationBar(
                            selectedTab = selectedTab,
                            userAvatarUrl = userAvatarUrl,
                            onSelectTab = { selectedTab = it },
                            onSearchClick = { pushOverlay(AppOverlay.Search) }
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            ScreenContent(
                                selectedItem = selectedTab,
                                catalogViewModel = catalogViewModel,
                                homeViewModel = homeViewModel,
                                authViewModel = authViewModel,
                                onAnimeClick = { pushOverlay(AppOverlay.SeriesDetail(it)) },
                                onEpisodeClick = { pushOverlay(AppOverlay.Watch(it)) },
                                onSearchClick = { pushOverlay(AppOverlay.Search) },
                                onOpenDiscordLogin = { startDiscordLogin() },
                                onOpenQrScanner = {
                                    authViewModel.resetRemoteApproveState()
                                    pushOverlay(AppOverlay.QrScanner)
                                },
                                onOpenSessions = { pushOverlay(AppOverlay.Sessions) }
                            )
                        }
                    }
                }
            }
        } else {
            // Mobile: Base tab navigation stays mounted underneath so scroll state persists & predictive back reveals it
            val hazeState = rememberHazeState()
            val mobileTopBarScrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
            LaunchedEffect(selectedTab) {
                mobileTopBarScrollBehavior.state.heightOffset = 0f
            }
            Scaffold(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (selectedTab != NavItem.HOME) {
                            Modifier.nestedScroll(mobileTopBarScrollBehavior.nestedScrollConnection)
                        } else {
                            Modifier
                        }
                    ),
                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    if (selectedTab != NavItem.HOME) {
                        TopAppBar(
                            title = {
                                Text(
                                    text = selectedTab.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                            ),
                            scrollBehavior = mobileTopBarScrollBehavior
                        )
                    }
                },
                bottomBar = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        ExpressiveFloatingBottomNavigation(
                            selectedTab = selectedTab,
                            userAvatarUrl = userAvatarUrl,
                            hazeState = hazeState,
                            onSelectTab = { selectedTab = it },
                            onSearchClick = { pushOverlay(AppOverlay.Search) }
                        )
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .hazeSource(state = hazeState)
                        .padding(
                            top = if (selectedTab == NavItem.HOME) 0.dp else innerPadding.calculateTopPadding()
                        )
                ) {
                    ScreenContent(
                        selectedItem = selectedTab,
                        catalogViewModel = catalogViewModel,
                        homeViewModel = homeViewModel,
                        authViewModel = authViewModel,
                        onAnimeClick = { pushOverlay(AppOverlay.SeriesDetail(it)) },
                        onEpisodeClick = { pushOverlay(AppOverlay.Watch(it)) },
                        onSearchClick = { pushOverlay(AppOverlay.Search) },
                        onOpenDiscordLogin = { startDiscordLogin() },
                        onOpenQrScanner = {
                            authViewModel.resetRemoteApproveState()
                            pushOverlay(AppOverlay.QrScanner)
                        },
                        onOpenSessions = { pushOverlay(AppOverlay.Sessions) }
                    )
                }
            }

            if (previousOverlay != null && backProgress > 0f) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxSize()
                ) {
                    RenderOverlay(previousOverlay)
                }
            }

            if (topOverlay != null) {
                if (backProgress > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = (1f - backProgress) * 0.35f))
                    )
                }
                val overlayScale = 1f - (backProgress * 0.10f)
                val cornerDp = (backProgress * 28f).dp
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shape = RoundedCornerShape(cornerDp),
                    shadowElevation = if (backProgress > 0f) 14.dp else 0.dp,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = overlayScale
                            scaleY = overlayScale
                            val direction = if (backSwipeEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
                            translationX = direction * backProgress * 42.dp.toPx()
                        }
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    awaitPointerEvent()
                                }
                            }
                        }
                ) {
                    key(topOverlay) {
                        RenderOverlay(topOverlay)
                    }
                }
            }
        }
    }
}

@Composable
private fun ScreenContent(
    selectedItem: NavItem,
    catalogViewModel: CatalogViewModel,
    homeViewModel: HomeViewModel,
    authViewModel: AuthViewModel,
    onAnimeClick: (String) -> Unit,
    onEpisodeClick: (String) -> Unit,
    onSearchClick: () -> Unit,
    onOpenDiscordLogin: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onOpenSessions: () -> Unit
) {
    AnimatedContent(
        targetState = selectedItem,
        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
        modifier = Modifier.fillMaxSize(),
        label = "TabSwitch"
    ) { destination ->
        when (destination) {
            NavItem.HOME -> HomeScreen(
                onAnimeClick = onAnimeClick,
                onEpisodeClick = onEpisodeClick,
                onSearchClick = onSearchClick,
                viewModel = homeViewModel
            )

            NavItem.CATALOG -> CatalogScreen(
                onAnimeClick = onAnimeClick,
                viewModel = catalogViewModel
            )

            NavItem.WAVELISTS -> ComingSoonScreen(
                icon = WaveIcons.BookmarksFilled,
                title = "Mes Wavelists",
                description = "Crée et organise tes listes d'animes à regarder, en cours et terminés."
            )

            NavItem.PROFILE -> ProfileScreen(
                authViewModel = authViewModel,
                onOpenDiscordLogin = onOpenDiscordLogin,
                onOpenQrScanner = onOpenQrScanner,
                onOpenSessions = onOpenSessions
            )
        }
    }
}
