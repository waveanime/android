package com.waveanime.ui.screens.profile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.waveanime.BuildConfig
import com.waveanime.data.model.UpdatePreferencesRequest
import com.waveanime.data.model.UserPreferences
import com.waveanime.data.model.UserProfile
import com.waveanime.data.model.UserSession
import com.waveanime.data.theme.AppThemePrefs
import com.waveanime.data.theme.ThemeMode
import com.waveanime.data.theme.ThemePalette
import com.waveanime.ui.theme.WaveIcon
import com.waveanime.ui.theme.WaveIcons
import com.waveanime.ui.util.openExternalUrl
import com.waveanime.ui.util.rememberIsTv
import com.waveanime.ui.util.tvFocusOutline
import com.waveanime.ui.util.tvScrollToTopOnFocus

private const val REPO_GITHUB_URL = "https://github.com/waveanime/android"

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ProfileScreen(
    authViewModel: AuthViewModel,
    onOpenDiscordLogin: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onOpenSessions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by authViewModel.uiState.collectAsState()
    val isAuthenticating by authViewModel.isAuthenticating.collectAsState()
    val isRefreshingProfile by authViewModel.isRefreshingProfile.collectAsState()
    val errorMessage by authViewModel.errorMessage.collectAsState()
    val remoteState by authViewModel.remoteLoginState.collectAsState()
    val sessions by authViewModel.sessions.collectAsState()
    val isLoadingSessions by authViewModel.isLoadingSessions.collectAsState()
    val remoteApproveState by authViewModel.remoteApproveState.collectAsState()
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
                SignedInSettingsContent(
                    user = s.user,
                    sessions = sessions,
                    isLoadingSessions = isLoadingSessions,
                    isRefreshing = isRefreshingProfile,
                    remoteApproveState = remoteApproveState,
                    isTv = isTv,
                    isBusy = isAuthenticating,
                    errorMessage = errorMessage,
                    onUpdatePreferences = { authViewModel.updatePreferences(it) },
                    onRefreshProfile = { authViewModel.refreshProfile() },
                    onClaimRemoteCode = { authViewModel.claimRemoteCode(it) },
                    onApproveRemoteCode = { authViewModel.approveRemoteCode(it) },
                    onCancelRemoteCode = { authViewModel.cancelRemoteCode(it) },
                    onOpenQrScanner = onOpenQrScanner,
                    onOpenSessions = onOpenSessions,
                    onLogout = { authViewModel.logout() }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SignedInSettingsContent(
    user: UserProfile,
    sessions: List<UserSession>,
    isLoadingSessions: Boolean,
    isRefreshing: Boolean,
    remoteApproveState: RemoteApproveState,
    isTv: Boolean,
    isBusy: Boolean,
    errorMessage: String?,
    onUpdatePreferences: (UpdatePreferencesRequest) -> Unit,
    onRefreshProfile: () -> Unit,
    onClaimRemoteCode: (String) -> Unit,
    onApproveRemoteCode: (String) -> Unit,
    onCancelRemoteCode: (String?) -> Unit,
    onOpenQrScanner: () -> Unit,
    onOpenSessions: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    var showLogoutDialog by remember { mutableStateOf(false) }

    val prefs = user.preferences ?: UserPreferences()
    val themeConfig by AppThemePrefs.config.collectAsState()
    val refreshState = rememberPullToRefreshState()
    val listState = rememberLazyListState()

    val settingsList: @Composable () -> Unit = {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = if (isTv) 32.dp else 116.dp
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item(key = "profile_hero") {
                ProfileHeroCard(user = user)
            }

            if (!errorMessage.isNullOrBlank()) {
                item(key = "error") {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            WaveIcon(
                                icon = WaveIcons.Error,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = errorMessage,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            item(key = "playback_section") {
                val audioOptions = remember {
                    listOf(
                        "jpn" to "Japonais (VO)",
                        "fra" to "Français (VF)",
                        "kor" to "Coréen",
                        "zho" to "Chinois"
                    )
                }
                val subtitleOptions = remember {
                    listOf(
                        "fra" to "Français",
                        null to "Désactivés"
                    )
                }

                SettingsSection(title = "Lecture") {
                    SettingsDropdownItem(
                        shape = TopGroupShape,
                        icon = WaveIcons.RecordVoiceOver,
                        iconContainer = MaterialTheme.colorScheme.primaryContainer,
                        iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                        title = "Langue audio par défaut",
                        selectedLabel = audioLangLabel(prefs.audioLang),
                        options = audioOptions,
                        selectedValue = prefs.audioLang,
                        modifier = Modifier.tvScrollToTopOnFocus(listState),
                        onSelect = { code ->
                            onUpdatePreferences(UpdatePreferencesRequest(audioLang = code))
                        }
                    )

                    SettingsDropdownItem(
                        shape = MiddleGroupShape,
                        icon = WaveIcons.Subtitles,
                        iconContainer = MaterialTheme.colorScheme.secondaryContainer,
                        iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                        title = "Sous-titres par défaut",
                        selectedLabel = if (prefs.subtitleLang == "fra") "Français" else "Désactivés",
                        options = subtitleOptions,
                        selectedValue = prefs.subtitleLang,
                        onSelect = { lang ->
                            onUpdatePreferences(
                                UpdatePreferencesRequest(subtitleLang = lang, updateSubtitleLang = true)
                            )
                        }
                    )

                    SettingsSwitchItem(
                        shape = MiddleGroupShape,
                        icon = WaveIcons.History,
                        title = "Passer le récapitulatif",
                        subtitle = "Saute automatiquement le résumé au début",
                        checked = prefs.skipPrev,
                        onCheckedChange = { onUpdatePreferences(UpdatePreferencesRequest(skipPrev = it)) }
                    )

                    SettingsSwitchItem(
                        shape = MiddleGroupShape,
                        icon = WaveIcons.SkipNext,
                        title = "Passer l'intro (OP)",
                        subtitle = "Saute automatiquement le générique de début",
                        checked = prefs.skipOp,
                        onCheckedChange = { onUpdatePreferences(UpdatePreferencesRequest(skipOp = it)) }
                    )

                    SettingsSwitchItem(
                        shape = BottomGroupShape,
                        icon = WaveIcons.FastForward,
                        title = "Passer l'outro (ED)",
                        subtitle = "Saute automatiquement le générique de fin",
                        checked = prefs.skipEd,
                        onCheckedChange = { onUpdatePreferences(UpdatePreferencesRequest(skipEd = it)) }
                    )
                }
            }

            item(key = "appearance_section") {
                val themeModeOptions = remember { ThemeMode.entries.map { it to it.label } }
                val paletteOptions = remember { ThemePalette.entries.map { it to it.label } }

                SettingsSection(title = "Apparence") {
                    SettingsDropdownItem(
                        shape = TopGroupShape,
                        icon = WaveIcons.Tune,
                        iconContainer = MaterialTheme.colorScheme.primaryContainer,
                        iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                        title = "Thème",
                        selectedLabel = themeConfig.mode.label,
                        options = themeModeOptions,
                        selectedValue = themeConfig.mode,
                        onSelect = { AppThemePrefs.setMode(it) }
                    )

                    SettingsDropdownItem(
                        shape = BottomGroupShape,
                        icon = WaveIcons.StarFilled,
                        iconContainer = MaterialTheme.colorScheme.tertiaryContainer,
                        iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                        title = "Couleurs",
                        selectedLabel = themeConfig.palette.label,
                        options = paletteOptions,
                        selectedValue = themeConfig.palette,
                        onSelect = { AppThemePrefs.setPalette(it) }
                    )
                }
            }

            item(key = "devices_section") {
                SettingsSection(title = "Appareils et sessions") {
                    if (!isTv) {
                        SettingsActionItem(
                            shape = TopGroupShape,
                            icon = WaveIcons.QrCodeScanner,
                            iconContainer = MaterialTheme.colorScheme.tertiaryContainer,
                            iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                            title = "Connecter un appareil",
                            subtitle = "Scanne un QR code ou saisis le code à 6 chiffres",
                            onClick = onOpenQrScanner
                        )
                    }

                    val sessionSubtitle = when {
                        isLoadingSessions && sessions.isEmpty() -> "Chargement des sessions..."
                        sessions.isEmpty() -> "Gérer les appareils connectés"
                        sessions.size == 1 -> "1 appareil connecté"
                        else -> "${sessions.size} appareils connectés"
                    }

                    SettingsActionItem(
                        shape = if (isTv) SingleGroupShape else BottomGroupShape,
                        icon = WaveIcons.Devices,
                        iconContainer = MaterialTheme.colorScheme.secondaryContainer,
                        iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                        title = "Sessions actives",
                        subtitle = sessionSubtitle,
                        onClick = onOpenSessions
                    )
                }
            }

            item(key = "about_and_account") {
                SettingsSection(title = "À propos") {
                    SettingsActionItem(
                        shape = TopGroupShape,
                        icon = WaveIcons.Code,
                        iconContainer = MaterialTheme.colorScheme.surfaceContainerHighest,
                        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                        title = "WaveAnime v${BuildConfig.VERSION_NAME}",
                        subtitle = "Voir le code source sur GitHub",
                        trailingIcon = WaveIcons.OpenInNew,
                        onClick = { openExternalUrl(context, REPO_GITHUB_URL) }
                    )

                    SettingsActionItem(
                        shape = BottomGroupShape,
                        icon = WaveIcons.Logout,
                        iconContainer = MaterialTheme.colorScheme.errorContainer,
                        iconTint = MaterialTheme.colorScheme.onErrorContainer,
                        title = "Se déconnecter",
                        subtitle = "Fermer la session sur cet appareil",
                        titleColor = MaterialTheme.colorScheme.error,
                        enabled = !isBusy,
                        onClick = { showLogoutDialog = true }
                    )
                }
            }
        }
    }

    if (isTv) {
        settingsList()
    } else {
        PullToRefreshBox(
            state = refreshState,
            isRefreshing = isRefreshing,
            onRefresh = onRefreshProfile,
            indicator = {
                PullToRefreshDefaults.LoadingIndicator(
                    state = refreshState,
                    isRefreshing = isRefreshing,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            },
            modifier = Modifier.fillMaxSize()
        ) {
            settingsList()
        }
    }

    if (remoteApproveState !is RemoteApproveState.Idle) {
        PairRemoteDeviceDialog(
            state = remoteApproveState,
            onLaunchQrScan = onOpenQrScanner,
            onClaim = onClaimRemoteCode,
            onApprove = onApproveRemoteCode,
            onDismiss = { activeCode -> onCancelRemoteCode(activeCode) }
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            icon = { WaveIcon(WaveIcons.Logout, contentDescription = null) },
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
