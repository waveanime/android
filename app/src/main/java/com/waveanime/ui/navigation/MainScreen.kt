package com.waveanime.ui.navigation

import android.content.Intent
import android.net.Uri
import androidx.activity.BackEventCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.annotation.DrawableRes
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.waveanime.R
import com.waveanime.data.api.ApiClient
import com.waveanime.data.auth.AuthCallbackBus
import com.waveanime.data.auth.OAuthCallbackEvent
import com.waveanime.data.model.GenreItem
import com.waveanime.data.model.SearchAnimeItem
import com.waveanime.data.util.MediaUrl
import com.waveanime.ui.components.WaveAsyncImage
import com.waveanime.ui.screens.catalog.CatalogScreen
import com.waveanime.ui.screens.catalog.CatalogViewModel
import com.waveanime.ui.screens.detail.SeriesDetailScreen
import com.waveanime.ui.screens.home.HomeScreen
import com.waveanime.ui.screens.home.HomeViewModel
import com.waveanime.ui.screens.profile.AuthUiState
import com.waveanime.ui.screens.profile.AuthViewModel
import com.waveanime.ui.screens.profile.DiscordOAuthScreen
import com.waveanime.ui.screens.profile.ProfileScreen
import com.waveanime.ui.screens.profile.QrScannerScreen
import com.waveanime.ui.screens.profile.SessionsScreen
import com.waveanime.ui.screens.watch.WatchScreen
import com.waveanime.ui.theme.RatingStarColor
import com.waveanime.ui.theme.WaveIcon
import com.waveanime.ui.theme.WaveIcons
import com.waveanime.ui.util.rememberIsTv
import com.waveanime.ui.util.tvClickable
import com.waveanime.ui.util.tvFocusOutline
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.CancellationException
import java.util.Locale

private sealed interface AppOverlay {
    data object Search : AppOverlay
    data object DiscordLogin : AppOverlay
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
    val userAvatarUrl = (authState as? AuthUiState.SignedIn)?.user?.avatarUrl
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
        if (ApiClient.usesExternalBrowserOAuth) {
            val authUri = Uri.parse(ApiClient.buildDiscordAuthorizeUrl())
            try {
                CustomTabsIntent.Builder()
                    .setShowTitle(true)
                    .build()
                    .launchUrl(context, authUri)
            } catch (_: Exception) {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, authUri))
                } catch (_: Exception) {
                    authViewModel.reportAuthError("Aucun navigateur disponible pour ouvrir Discord.")
                }
            }
        } else {
            if (overlayStack.lastOrNull() != AppOverlay.DiscordLogin) {
                overlayStack.add(AppOverlay.DiscordLogin)
            }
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

    // Predictive back gesture for top overlay: scales, rounds corners, and reveals previous screen live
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

            is AppOverlay.DiscordLogin -> {
                DiscordOAuthScreen(
                    onCodeReceived = { code ->
                        popOverlay()
                        authViewModel.completeDiscordOAuth(code)
                    },
                    onCancel = { popOverlay() }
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
                    onAnimeSelect = { id -> pushOverlay(AppOverlay.SeriesDetail(id)) }
                )
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (isTv) {
            // Android TV: render only the active screen so D-Pad focus never leaks or gets lost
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
            Scaffold(
                modifier = Modifier.fillMaxSize(),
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
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                            )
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

            // Underlying previous overlay (visible live during mobile predictive back when stack depth >= 2)
            if (previousOverlay != null && backProgress > 0f) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxSize()
                ) {
                    RenderOverlay(previousOverlay)
                }
            }

            // Active top overlay with live mobile predictive back scale / corner / shift animation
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TvTopNavigationBar(
    selectedTab: NavItem,
    userAvatarUrl: String?,
    onSelectTab: (NavItem) -> Unit,
    onSearchClick: () -> Unit
) {
    val tabFocusRequesters = remember { NavItem.entries.associateWith { FocusRequester() } }
    val activeTabRequester = tabFocusRequesters.getValue(selectedTab)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .focusRestorer(activeTabRequester)
            .focusGroup()
            .padding(horizontal = 32.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Brand logo on the left
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(36.dp)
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
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        // Centered MD3 Expressive floating pill bar for D-Pad navigation
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                CircleShape
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                NavItem.entries.forEach { item ->
                    val isSelected = selectedTab == item
                    val tabRequester = tabFocusRequesters.getValue(item)
                    val bgColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            Color.Transparent
                        },
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "tvTopTabBg"
                    )
                    val fgColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "tvTopTabFg"
                    )

                    Surface(
                        color = bgColor,
                        shape = CircleShape,
                        modifier = Modifier
                            .focusRequester(tabRequester)
                            .tvClickable(
                                shape = CircleShape,
                                focusedScale = 1.06f,
                                onClick = { onSelectTab(item) }
                            )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (item == NavItem.PROFILE && userAvatarUrl != null) {
                                NavbarUserAvatar(
                                    avatarUrl = userAvatarUrl,
                                    isSelected = isSelected,
                                    size = 22.dp
                                )
                            } else {
                                WaveIcon(
                                    icon = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.title,
                                    tint = fgColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = fgColor
                            )
                        }
                    }
                }
            }
        }

        // Detached Search pill on the right
        FilledTonalButton(
            onClick = onSearchClick,
            shape = CircleShape,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            modifier = Modifier.tvFocusOutline(shape = CircleShape, focusedScale = 1.06f)
        ) {
            WaveIcon(
                icon = WaveIcons.Search,
                contentDescription = "Rechercher",
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Rechercher",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressiveFloatingBottomNavigation(
    selectedTab: NavItem,
    userAvatarUrl: String?,
    hazeState: HazeState,
    onSelectTab: (NavItem) -> Unit,
    onSearchClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val pillBaseColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val pillHazeStyle = HazeStyle(
        backgroundColor = pillBaseColor,
        blurRadius = 22.dp,
        noiseFactor = 0.04f,
        tints = listOf(
            HazeTint(pillBaseColor.copy(alpha = if (isDark) 0.56f else 0.68f))
        )
    )
    val fabBaseColor = MaterialTheme.colorScheme.primaryContainer
    val fabHazeStyle = HazeStyle(
        backgroundColor = fabBaseColor,
        blurRadius = 22.dp,
        noiseFactor = 0.03f,
        tints = listOf(
            HazeTint(fabBaseColor.copy(alpha = if (isDark) 0.72f else 0.80f))
        )
    )
    val glassBorderBrush = Brush.verticalGradient(
        colors = if (isDark) {
            listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.06f))
        } else {
            listOf(Color.White.copy(alpha = 0.72f), MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        }
    )

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Frosted glass floating pill with fixed width so switching tabs never shifts the detached FAB
        Box(
            modifier = Modifier
                .height(58.dp)
                .clip(CircleShape)
                .hazeEffect(state = hazeState, style = pillHazeStyle)
                .border(1.dp, glassBorderBrush, CircleShape)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier.width(256.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NavItem.entries.forEach { item ->
                    val isSelected = selectedTab == item
                    val itemWeight by animateFloatAsState(
                        targetValue = if (isSelected) 2.2f else 1f,
                        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                        label = "floatingNavWeight"
                    )
                    val labelAlpha by animateFloatAsState(
                        targetValue = if (isSelected) 1f else 0f,
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "floatingNavLabelAlpha"
                    )
                    val containerColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.86f)
                        } else {
                            Color.Transparent
                        },
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "floatingNavBg"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "floatingNavContent"
                    )
                    val interactionSource = remember(item) { MutableInteractionSource() }

                    Surface(
                        color = containerColor,
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(itemWeight)
                            .height(44.dp)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = ripple(),
                                onClick = { onSelectTab(item) }
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            if (item == NavItem.PROFILE && userAvatarUrl != null) {
                                NavbarUserAvatar(
                                    avatarUrl = userAvatarUrl,
                                    isSelected = isSelected,
                                    size = 22.dp
                                )
                            } else {
                                WaveIcon(
                                    icon = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.title,
                                    tint = contentColor,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            if (labelAlpha > 0.05f) {
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = contentColor,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Clip,
                                    modifier = Modifier.graphicsLayer { alpha = labelAlpha }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Detached frosted glass Search FAB
        val fabInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .hazeEffect(state = hazeState, style = fabHazeStyle)
                .border(1.dp, glassBorderBrush, CircleShape)
                .clickable(
                    interactionSource = fabInteraction,
                    indication = ripple(),
                    onClick = onSearchClick
                ),
            contentAlignment = Alignment.Center
        ) {
            WaveIcon(
                icon = WaveIcons.Search,
                contentDescription = "Rechercher",
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun NavbarUserAvatar(
    avatarUrl: String,
    isSelected: Boolean,
    size: Dp
) {
    WaveAsyncImage(
        url = avatarUrl,
        contentDescription = "Profil",
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .then(
                if (isSelected) {
                    Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                } else {
                    Modifier
                }
            )
    )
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SearchScaffold(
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
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.size(64.dp)
                        ) {
                            WaveIcon(
                                icon = WaveIcons.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                        Text(
                            text = "Recherche un anime par son titre",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                is SearchUiState.Loading -> {
                    ContainedLoadingIndicator(modifier = Modifier.align(Alignment.Center))
                }

                is SearchUiState.Error -> {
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
                        Text(
                            text = searchState.message,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onRetry,
                            modifier = Modifier.tvFocusOutline(shape = CircleShape)
                        ) {
                            Text("Réessayer")
                        }
                    }
                }

                is SearchUiState.Success -> {
                    if (searchState.items.isEmpty()) {
                        Text(
                            text = "Aucun anime trouvé pour « $searchQuery »",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(24.dp)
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

@Composable
private fun ComingSoonScreen(
    @DrawableRes icon: Int,
    title: String,
    description: String
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.widthIn(max = 380.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 32.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.size(72.dp)
                ) {
                    WaveIcon(
                        icon = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(18.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = "Bientôt disponible",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}
