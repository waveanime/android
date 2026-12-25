package com.waveanime.ui.screens.profile

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.waveanime.data.model.UserSession
import com.waveanime.data.util.DateFormatters
import com.waveanime.ui.theme.WaveIcon
import com.waveanime.ui.theme.WaveIcons
import com.waveanime.ui.util.rememberIsTv
import com.waveanime.ui.util.tvFocusOutline
import kotlinx.coroutines.launch

private val SessionTopShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
private val SessionMiddleShape = RoundedCornerShape(6.dp)
private val SessionBottomShape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
private val SessionSingleShape = RoundedCornerShape(24.dp)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SessionsScreen(
    authViewModel: AuthViewModel,
    onBackClick: () -> Unit
) {
    val authState by authViewModel.uiState.collectAsState()
    val sessions by authViewModel.sessions.collectAsState()
    val isLoading by authViewModel.isLoadingSessions.collectAsState()
    val isTv = rememberIsTv()

    val currentSessionId = (authState as? AuthUiState.SignedIn)?.user?.sessionId
    val currentSession = remember(sessions, currentSessionId) {
        sessions.firstOrNull { it.id == currentSessionId }
    }
    val otherSessions = remember(sessions, currentSessionId) {
        sessions.filterNot { it.id == currentSessionId }
    }

    var sessionToRevoke by remember { mutableStateOf<UserSession?>(null) }
    var showRevokeAllDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        authViewModel.loadSessions()
    }

    val refreshState = rememberPullToRefreshState()
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    val bodyContent: @Composable () -> Unit = {
        if (isLoading && sessions.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                ContainedLoadingIndicator()
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = 32.dp
                ),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                if (currentSession != null) {
                    item(key = "current_section") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Cet appareil",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 12.dp)
                            )
                            SessionCard(
                                session = currentSession,
                                shape = SessionSingleShape,
                                isCurrent = true,
                                modifier = if (isTv) {
                                    Modifier
                                        .onFocusChanged { focus ->
                                            if (focus.isFocused && (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0)) {
                                                coroutineScope.launch { listState.animateScrollToItem(0) }
                                            }
                                        }
                                        .tvFocusOutline(shape = SessionSingleShape, focusedScale = 1.01f)
                                        .focusable()
                                } else {
                                    Modifier
                                },
                                onRevokeClick = null
                            )
                        }
                    }
                }

                item(key = "others_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Autres appareils (${otherSessions.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (otherSessions.size >= 2) {
                            TextButton(
                                onClick = { showRevokeAllDialog = true },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.tvFocusOutline(shape = CircleShape)
                            ) {
                                Text(
                                    text = "Tout déconnecter",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                if (otherSessions.isEmpty()) {
                    item(key = "empty_others") {
                        Surface(
                            shape = SessionSingleShape,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier.size(52.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        WaveIcon(
                                            icon = WaveIcons.Devices,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Aucun autre appareil connecté",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Seul cet appareil est actuellement connecté à ton compte WaveAnime.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    itemsIndexed(otherSessions, key = { _, item -> item.id }) { index, session ->
                        val shape = when {
                            otherSessions.size == 1 -> SessionSingleShape
                            index == 0 -> SessionTopShape
                            index == otherSessions.lastIndex -> SessionBottomShape
                            else -> SessionMiddleShape
                        }
                        Box(modifier = Modifier.padding(top = if (index == 0) 0.dp else 0.dp)) {
                            SessionCard(
                                session = session,
                                shape = shape,
                                isCurrent = false,
                                onRevokeClick = { sessionToRevoke = session }
                            )
                        }
                    }
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Sessions actives",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier
                            .onFocusChanged { focus ->
                                if (isTv && focus.isFocused && (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0)) {
                                    coroutineScope.launch { listState.animateScrollToItem(0) }
                                }
                            }
                            .tvFocusOutline(shape = CircleShape)
                    ) {
                        WaveIcon(WaveIcons.ArrowBack, contentDescription = "Retour")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { authViewModel.loadSessions() },
                        modifier = Modifier.tvFocusOutline(shape = CircleShape)
                    ) {
                        WaveIcon(WaveIcons.Refresh, contentDescription = "Actualiser")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                )
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (isTv) {
                bodyContent()
            } else {
                PullToRefreshBox(
                    state = refreshState,
                    isRefreshing = isLoading && sessions.isNotEmpty(),
                    onRefresh = { authViewModel.loadSessions() },
                    indicator = {
                        PullToRefreshDefaults.LoadingIndicator(
                            state = refreshState,
                            isRefreshing = isLoading && sessions.isNotEmpty(),
                            modifier = Modifier.align(Alignment.TopCenter)
                        )
                    },
                    modifier = Modifier.fillMaxSize()
                ) {
                    bodyContent()
                }
            }
        }
    }

    sessionToRevoke?.let { target ->
        AlertDialog(
            onDismissRequest = { sessionToRevoke = null },
            icon = { WaveIcon(WaveIcons.Delete, contentDescription = null) },
            title = { Text("Déconnecter cet appareil ?") },
            text = {
                Text("La session « ${target.deviceLabel} » sera immédiatement fermée.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        val id = target.id
                        sessionToRevoke = null
                        authViewModel.revokeSession(id)
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Déconnecter")
                }
            },
            dismissButton = {
                TextButton(onClick = { sessionToRevoke = null }) {
                    Text("Annuler")
                }
            }
        )
    }

    if (showRevokeAllDialog) {
        AlertDialog(
            onDismissRequest = { showRevokeAllDialog = false },
            icon = { WaveIcon(WaveIcons.Logout, contentDescription = null) },
            title = { Text("Déconnecter tous les autres appareils ?") },
            text = {
                Text("${otherSessions.size} sessions seront fermées. Cet appareil restera connecté.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRevokeAllDialog = false
                        authViewModel.revokeAllOtherSessions()
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Tout déconnecter")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRevokeAllDialog = false }) {
                    Text("Annuler")
                }
            }
        )
    }
}

@Composable
private fun SessionCard(
    session: UserSession,
    shape: Shape,
    isCurrent: Boolean,
    modifier: Modifier = Modifier,
    onRevokeClick: (() -> Unit)?
) {
    Surface(
        shape = shape,
        color = if (isCurrent) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.52f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = if (isCurrent) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    WaveIcon(
                        icon = if (session.os?.contains("Android", ignoreCase = true) == true) {
                            WaveIcons.PhoneAndroid
                        } else {
                            WaveIcons.Devices
                        },
                        contentDescription = null,
                        tint = if (isCurrent) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = session.deviceLabel,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isCurrent) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape
                        ) {
                            Text(
                                text = "Actuel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                val subtitleParts = buildList {
                    session.locationLabel?.let { add(it) }
                    session.lastUsedTimestamp?.let {
                        add("Actif ${DateFormatters.formatRelativeAge(it)}")
                    }
                }
                if (subtitleParts.isNotEmpty()) {
                    Text(
                        text = subtitleParts.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (onRevokeClick != null) {
                IconButton(
                    onClick = onRevokeClick,
                    modifier = Modifier.tvFocusOutline(shape = CircleShape)
                ) {
                    WaveIcon(
                        icon = WaveIcons.Delete,
                        contentDescription = "Déconnecter cet appareil",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
