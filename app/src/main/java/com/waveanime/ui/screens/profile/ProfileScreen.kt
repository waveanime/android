package com.waveanime.ui.screens.profile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.waveanime.data.model.UpdatePreferencesRequest
import com.waveanime.data.model.UserPreferences
import com.waveanime.data.model.UserProfile
import com.waveanime.ui.components.WaveAsyncImage
import com.waveanime.ui.util.rememberIsTv
import com.waveanime.ui.util.tvFocusOutline

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ProfileScreen(
    authViewModel: AuthViewModel,
    onOpenDiscordLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by authViewModel.uiState.collectAsState()
    val isAuthenticating by authViewModel.isAuthenticating.collectAsState()
    val errorMessage by authViewModel.errorMessage.collectAsState()
    val remoteState by authViewModel.remoteLoginState.collectAsState()
    val isTv = rememberIsTv()

    // On Android TV, automatically initiate the 6-digit remote pairing code when signed out
    LaunchedEffect(isTv, state) {
        if (isTv && state is AuthUiState.SignedOut && remoteState is RemoteLoginState.Idle) {
            authViewModel.startRemoteLogin()
        } else if (state is AuthUiState.SignedIn) {
            authViewModel.stopRemoteLogin()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            authViewModel.stopRemoteLogin()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        when (val s = state) {
            is AuthUiState.Loading -> {
                ContainedLoadingIndicator(modifier = Modifier.align(Alignment.Center))
            }

            is AuthUiState.SignedOut -> {
                SignedOutContent(
                    isTv = isTv,
                    isAuthenticating = isAuthenticating,
                    errorMessage = errorMessage,
                    remoteState = remoteState,
                    onDiscordClick = {
                        authViewModel.clearError()
                        onOpenDiscordLogin()
                    },
                    onStartRemoteLogin = { authViewModel.startRemoteLogin() },
                    onCancelRemoteLogin = { authViewModel.stopRemoteLogin() }
                )
            }

            is AuthUiState.SignedIn -> {
                SignedInContent(
                    user = s.user,
                    isTv = isTv,
                    isBusy = isAuthenticating,
                    errorMessage = errorMessage,
                    onUpdatePreferences = { authViewModel.updatePreferences(it) },
                    onLogout = { authViewModel.logout() }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SignedOutContent(
    isTv: Boolean,
    isAuthenticating: Boolean,
    errorMessage: String?,
    remoteState: RemoteLoginState,
    onDiscordClick: () -> Unit,
    onStartRemoteLogin: () -> Unit,
    onCancelRemoteLogin: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 20.dp,
            bottom = if (isTv) 32.dp else 116.dp
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(68.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(16.dp)
                        )
                    }

                    Text(
                        text = "Connexion à WaveAnime",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "Connecte ton compte pour synchroniser ta progression, tes Wavelists et tes préférences de lecture.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    if (!errorMessage.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    if (isAuthenticating) {
                        ContainedLoadingIndicator(modifier = Modifier.padding(vertical = 12.dp))
                    } else if (isTv || remoteState !is RemoteLoginState.Idle) {
                        // Remote 6-digit pairing card (default on Android TV, optional on mobile)
                        RemoteLoginBlock(
                            remoteState = remoteState,
                            showCancel = !isTv,
                            onRetry = onStartRemoteLogin,
                            onCancel = onCancelRemoteLogin
                        )
                    } else {
                        // Primary Auth Provider: Discord
                        Button(
                            onClick = onDiscordClick,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF5865F2),
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .tvFocusOutline(shape = CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Forum,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Continuer avec Discord",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        // Secondary pairing method already supported by waveanime-api
                        FilledTonalButton(
                            onClick = onStartRemoteLogin,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .tvFocusOutline(shape = CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCode2,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Connexion par code distant")
                        }

                        Text(
                            text = "D'autres méthodes (mot de passe, Fluxer) arriveront prochainement.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RemoteLoginBlock(
    remoteState: RemoteLoginState,
    showCancel: Boolean,
    onRetry: () -> Unit,
    onCancel: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (remoteState) {
            is RemoteLoginState.Idle, is RemoteLoginState.Connecting -> {
                ContainedLoadingIndicator(modifier = Modifier.padding(vertical = 8.dp))
                Text(
                    text = "Génération du code...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            is RemoteLoginState.WaitingForClaim -> {
                val formattedCode = if (remoteState.code.length == 6) {
                    "${remoteState.code.substring(0, 3)} ${remoteState.code.substring(3)}"
                } else {
                    remoteState.code
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = formattedCode,
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 4.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 18.dp, horizontal = 16.dp)
                    )
                }
                Text(
                    text = "Connecte-toi sur waveanime.fr depuis un autre appareil et saisis ce code pour appairer cet écran.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            is RemoteLoginState.Claimed -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    remoteState.user.avatarUrl?.let { url ->
                        WaveAsyncImage(
                            url = url,
                            contentDescription = remoteState.user.username,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                        )
                    }
                    Text(
                        text = "En attente de confirmation par ${remoteState.user.username}...",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                ContainedLoadingIndicator()
            }

            is RemoteLoginState.Error -> {
                Text(
                    text = remoteState.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onRetry,
                    shape = CircleShape,
                    modifier = Modifier.tvFocusOutline(shape = CircleShape)
                ) {
                    Text("Générer un nouveau code")
                }
            }
        }

        if (showCancel) {
            TextButton(
                onClick = onCancel,
                modifier = Modifier.tvFocusOutline(shape = CircleShape)
            ) {
                Text("Retour")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SignedInContent(
    user: UserProfile,
    isTv: Boolean,
    isBusy: Boolean,
    errorMessage: String?,
    onUpdatePreferences: (UpdatePreferencesRequest) -> Unit,
    onLogout: () -> Unit
) {
    var showLogoutDialog by remember { mutableStateOf(false) }
    val prefs = user.preferences ?: UserPreferences()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = if (isTv) 32.dp else 116.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Profile Header Card
        item(key = "profile_header") {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (user.avatarUrl != null) {
                        WaveAsyncImage(
                            url = user.avatarUrl!!,
                            contentDescription = user.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(68.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = user.displayName.take(1).uppercase(),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = user.displayName,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "@${user.username}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = CircleShape,
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Text(
                                text = "Connecté via Discord",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            item(key = "error") {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        // Playback Preferences Card (synced with /api/me/preferences)
        item(key = "preferences") {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Préférences de lecture",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    // Audio language MD3E Connected Button Group
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Audio par défaut",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val audioOptions = listOf(
                            "jpn" to "Japonais",
                            "fra" to "Français",
                            "kor" to "Coréen",
                            "zho" to "Chinois"
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
                        ) {
                            audioOptions.forEachIndexed { index, (code, label) ->
                                val shapes = when (index) {
                                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                    audioOptions.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                }
                                FilledTonalToggleButton(
                                    checked = prefs.audioLang == code,
                                    onCheckedChange = {
                                        if (it) onUpdatePreferences(UpdatePreferencesRequest(audioLang = code))
                                    },
                                    shapes = shapes,
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .tvFocusOutline(shape = RoundedCornerShape(14.dp), focusedScale = 1.03f)
                                ) {
                                    Text(
                                        text = label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    // Auto-skip switches
                    PreferenceSwitchRow(
                        title = "Passer le récap automatiquement",
                        checked = prefs.skipPrev,
                        onCheckedChange = {
                            onUpdatePreferences(UpdatePreferencesRequest(skipPrev = it))
                        }
                    )
                    PreferenceSwitchRow(
                        title = "Passer l'intro automatiquement",
                        checked = prefs.skipOp,
                        onCheckedChange = {
                            onUpdatePreferences(UpdatePreferencesRequest(skipOp = it))
                        }
                    )
                    PreferenceSwitchRow(
                        title = "Passer l'outro automatiquement",
                        checked = prefs.skipEd,
                        onCheckedChange = {
                            onUpdatePreferences(UpdatePreferencesRequest(skipEd = it))
                        }
                    )
                }
            }
        }

        // Logout button
        item(key = "logout") {
            FilledTonalButton(
                onClick = { showLogoutDialog = true },
                enabled = !isBusy,
                shape = CircleShape,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .tvFocusOutline(shape = CircleShape)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Se déconnecter",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            icon = { Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null) },
            title = { Text("Se déconnecter ?") },
            text = { Text("Ta session sera fermée sur cet appareil.") },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.tvFocusOutline(shape = CircleShape)
                ) {
                    Text("Déconnexion")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showLogoutDialog = false },
                    modifier = Modifier.tvFocusOutline(shape = CircleShape)
                ) {
                    Text("Annuler")
                }
            }
        )
    }
}

@Composable
private fun PreferenceSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f).padding(end = 12.dp)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.tvFocusOutline(shape = CircleShape)
        )
    }
}
