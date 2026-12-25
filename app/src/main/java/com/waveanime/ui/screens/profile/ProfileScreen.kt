package com.waveanime.ui.screens.profile

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.waveanime.BuildConfig
import com.waveanime.data.model.UpdatePreferencesRequest
import com.waveanime.data.model.UserPreferences
import com.waveanime.data.model.UserProfile
import com.waveanime.data.model.UserSession
import com.waveanime.data.model.extractRemoteActivationCode
import com.waveanime.data.util.DateFormatters
import com.waveanime.ui.components.WaveAsyncImage
import com.waveanime.ui.util.rememberIsTv
import com.waveanime.ui.util.tvClickable
import com.waveanime.ui.util.tvFocusOutline

private const val REPO_GITHUB_URL = "https://github.com/waveanime/android"

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ProfileScreen(
    authViewModel: AuthViewModel,
    onOpenDiscordLogin: () -> Unit,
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
                    onRefreshSessions = { authViewModel.loadSessions() },
                    onRevokeSession = { authViewModel.revokeSession(it) },
                    onClaimRemoteCode = { authViewModel.claimRemoteCode(it) },
                    onApproveRemoteCode = { authViewModel.approveRemoteCode(it) },
                    onCancelRemoteCode = { authViewModel.cancelRemoteCode(it) },
                    onResetRemoteApprove = { authViewModel.resetRemoteApproveState() },
                    onReportRemoteApproveError = { authViewModel.reportRemoteApproveError(it) },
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
                        RemoteLoginBlock(
                            remoteState = remoteState,
                            showCancel = !isTv,
                            onRetry = onStartRemoteLogin,
                            onCancel = onCancelRemoteLogin
                        )
                    } else {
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
                    text = "Ouvre WaveAnime sur ton téléphone (Toi → Connecter un appareil) ou waveanime.fr/activate et saisis ce code.",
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

// --- Material 3 Expressive Segmented Settings Shapes ---
private val TopGroupShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
private val MiddleGroupShape = RoundedCornerShape(6.dp)
private val BottomGroupShape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
private val SingleGroupShape = RoundedCornerShape(24.dp)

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
    onRefreshSessions: () -> Unit,
    onRevokeSession: (String) -> Unit,
    onClaimRemoteCode: (String) -> Unit,
    onApproveRemoteCode: (String) -> Unit,
    onCancelRemoteCode: (String?) -> Unit,
    onResetRemoteApprove: () -> Unit,
    onReportRemoteApproveError: (String) -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showSessionsSheet by remember { mutableStateOf(false) }
    var showPairDeviceDialog by remember { mutableStateOf(false) }

    val prefs = user.preferences ?: UserPreferences()
    val refreshState = rememberPullToRefreshState()

    val settingsList: @Composable () -> Unit = {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = if (isTv) 32.dp else 116.dp
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // 1. Expressive Profile Hero Card (with animated Discord banner & avatar)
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
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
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

            // 2. Lecture (Audio, Subtitles, Auto-Skip)
            item(key = "playback_section") {
                SettingsSection(title = "Lecture") {
                    Surface(
                        shape = TopGroupShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                SettingsIconBadge(
                                    icon = Icons.Rounded.RecordVoiceOver,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Langue audio par défaut",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = audioLangLabel(prefs.audioLang),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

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
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Surface(
                        shape = MiddleGroupShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                SettingsIconBadge(
                                    icon = Icons.Rounded.Subtitles,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Sous-titres par défaut",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (prefs.subtitleLang == "fra") "Français" else "Désactivés",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
                            ) {
                                FilledTonalToggleButton(
                                    checked = prefs.subtitleLang == "fra",
                                    onCheckedChange = {
                                        if (it) {
                                            onUpdatePreferences(
                                                UpdatePreferencesRequest(subtitleLang = "fra", updateSubtitleLang = true)
                                            )
                                        }
                                    },
                                    shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .tvFocusOutline(shape = RoundedCornerShape(14.dp), focusedScale = 1.03f)
                                ) {
                                    Text("Français", style = MaterialTheme.typography.labelMedium)
                                }
                                FilledTonalToggleButton(
                                    checked = prefs.subtitleLang == null,
                                    onCheckedChange = {
                                        if (it) {
                                            onUpdatePreferences(
                                                UpdatePreferencesRequest(subtitleLang = null, updateSubtitleLang = true)
                                            )
                                        }
                                    },
                                    shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .tvFocusOutline(shape = RoundedCornerShape(14.dp), focusedScale = 1.03f)
                                ) {
                                    Text("Désactivés", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }

                    SettingsSwitchItem(
                        shape = MiddleGroupShape,
                        icon = Icons.Rounded.History,
                        title = "Passer le récapitulatif",
                        subtitle = "Saute automatiquement le résumé au début",
                        checked = prefs.skipPrev,
                        onCheckedChange = { onUpdatePreferences(UpdatePreferencesRequest(skipPrev = it)) }
                    )

                    SettingsSwitchItem(
                        shape = MiddleGroupShape,
                        icon = Icons.Rounded.SkipNext,
                        title = "Passer l'intro (OP)",
                        subtitle = "Saute automatiquement le générique de début",
                        checked = prefs.skipOp,
                        onCheckedChange = { onUpdatePreferences(UpdatePreferencesRequest(skipOp = it)) }
                    )

                    SettingsSwitchItem(
                        shape = BottomGroupShape,
                        icon = Icons.Rounded.FastForward,
                        title = "Passer l'outro (ED)",
                        subtitle = "Saute automatiquement le générique de fin",
                        checked = prefs.skipEd,
                        onCheckedChange = { onUpdatePreferences(UpdatePreferencesRequest(skipEd = it)) }
                    )
                }
            }

            // 3. Appareils & Sessions
            item(key = "devices_section") {
                SettingsSection(title = "Appareils et sessions") {
                    if (!isTv) {
                        SettingsActionItem(
                            shape = TopGroupShape,
                            icon = Icons.Rounded.QrCodeScanner,
                            iconContainer = MaterialTheme.colorScheme.tertiaryContainer,
                            iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                            title = "Connecter un appareil",
                            subtitle = "Scanne un QR code ou saisis le code à 6 chiffres",
                            onClick = {
                                onResetRemoteApprove()
                                showPairDeviceDialog = true
                            }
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
                        icon = Icons.Rounded.Devices,
                        iconContainer = MaterialTheme.colorScheme.secondaryContainer,
                        iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                        title = "Sessions actives",
                        subtitle = sessionSubtitle,
                        onClick = {
                            onRefreshSessions()
                            showSessionsSheet = true
                        }
                    )
                }
            }

            // 4. À propos & Compte
            item(key = "about_and_account") {
                SettingsSection(title = "À propos") {
                    SettingsActionItem(
                        shape = TopGroupShape,
                        icon = Icons.Rounded.Code,
                        iconContainer = MaterialTheme.colorScheme.surfaceContainerHighest,
                        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                        title = "WaveAnime v${BuildConfig.VERSION_NAME}",
                        subtitle = "Voir le code source sur GitHub",
                        trailingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                        onClick = { openExternalUrl(context, REPO_GITHUB_URL) }
                    )

                    SettingsActionItem(
                        shape = BottomGroupShape,
                        icon = Icons.AutoMirrored.Rounded.Logout,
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

    // --- Active Sessions Sheet / Dialog (Scrollable LazyColumn so last item is never squished) ---
    if (showSessionsSheet) {
        val sessionsBody: @Composable () -> Unit = {
            if (isLoadingSessions && sessions.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    ContainedLoadingIndicator()
                }
            } else if (sessions.isEmpty()) {
                Text(
                    text = "Aucune session trouvée.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    items(sessions, key = { it.id }) { session ->
                        SessionRow(
                            session = session,
                            isCurrent = session.id == user.sessionId,
                            onRevoke = { onRevokeSession(session.id) }
                        )
                    }
                }
            }
        }

        if (isTv) {
            AlertDialog(
                onDismissRequest = { showSessionsSheet = false },
                title = { Text("Sessions actives") },
                text = { sessionsBody() },
                confirmButton = {
                    TextButton(
                        onClick = { showSessionsSheet = false },
                        modifier = Modifier.tvFocusOutline(shape = CircleShape)
                    ) {
                        Text("Fermer")
                    }
                }
            )
        } else {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { showSessionsSheet = false },
                sheetState = sheetState,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Sessions actives (${sessions.size})",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = onRefreshSessions) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Actualiser")
                        }
                    }
                    sessionsBody()
                }
            }
        }
    }

    // --- Pair Remote Device Dialog (QR Code Scanner primary + Manual 6-digit fallback) ---
    if (showPairDeviceDialog) {
        PairRemoteDeviceDialog(
            state = remoteApproveState,
            onLaunchQrScan = {
                launchQrCodeScanner(
                    context = context,
                    onCodeScanned = { code -> onClaimRemoteCode(code) },
                    onError = { msg -> onReportRemoteApproveError(msg) }
                )
            },
            onClaim = onClaimRemoteCode,
            onApprove = onApproveRemoteCode,
            onDismiss = { activeCode ->
                onCancelRemoteCode(activeCode)
                showPairDeviceDialog = false
            }
        )
    }

    // --- Logout Confirmation Dialog ---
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
private fun ProfileHeroCard(user: UserProfile) {
    val hasBanner = user.bannerUrl != null
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (hasBanner) 118.dp else 64.dp)
            ) {
                if (hasBanner) {
                    WaveAsyncImage(
                        url = user.bannerUrl!!,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f)
                                    )
                                )
                            )
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f)
                                    )
                                )
                            )
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 18.dp,
                        end = 18.dp,
                        top = if (hasBanner) 80.dp else 28.dp,
                        bottom = 18.dp
                    ),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val avatarModifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .border(3.dp, MaterialTheme.colorScheme.surfaceContainerLow, CircleShape)

                if (user.avatarUrl != null) {
                    WaveAsyncImage(
                        url = user.avatarUrl!!,
                        contentDescription = user.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = avatarModifier
                    )
                } else {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = avatarModifier
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = user.displayName.take(1).uppercase(),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = user.displayName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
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
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 6.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = CircleShape
                        ) {
                            Text(
                                text = "Discord",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                        if (user.isStaff) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = "Staff",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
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
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 12.dp, bottom = 6.dp)
        )
        content()
    }
}

@Composable
private fun SettingsIconBadge(
    icon: ImageVector,
    containerColor: Color,
    iconTint: Color
) {
    Surface(
        shape = CircleShape,
        color = containerColor,
        modifier = Modifier.size(40.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun SettingsSwitchItem(
    shape: Shape,
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .tvClickable(shape = shape, focusedScale = 1.01f) { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SettingsIconBadge(
                icon = icon,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                iconTint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange
            )
        }
    }
}

@Composable
private fun SettingsActionItem(
    shape: Shape,
    icon: ImageVector,
    iconContainer: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    trailingIcon: ImageVector? = Icons.Rounded.ChevronRight,
    enabled: Boolean = true,
    onClick: (() -> Unit)?
) {
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null && enabled) {
                    Modifier.tvClickable(shape = shape, focusedScale = 1.01f, onClick = onClick)
                } else {
                    Modifier
                }
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SettingsIconBadge(
                icon = icon,
                containerColor = iconContainer,
                iconTint = iconTint
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = titleColor
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (trailingIcon != null && onClick != null) {
                Icon(
                    imageVector = trailingIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun SessionRow(
    session: UserSession,
    isCurrent: Boolean,
    onRevoke: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isCurrent) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (session.os?.contains("Android", ignoreCase = true) == true) {
                    Icons.Rounded.PhoneAndroid
                } else {
                    Icons.Rounded.Devices
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = session.deviceLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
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
                val details = listOfNotNull(
                    session.locationLabel,
                    session.lastUsedTimestamp?.let { DateFormatters.formatRelativeAge(it) }
                ).joinToString(" • ")
                if (details.isNotBlank()) {
                    Text(
                        text = details,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (!isCurrent) {
                IconButton(onClick = onRevoke) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Révoquer la session",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PairRemoteDeviceDialog(
    state: RemoteApproveState,
    onLaunchQrScan: () -> Unit,
    onClaim: (String) -> Unit,
    onApprove: (String) -> Unit,
    onDismiss: (String?) -> Unit
) {
    var codeInput by remember { mutableStateOf("") }
    var showManualInput by remember { mutableStateOf(false) }
    val activeClaimedCode = (state as? RemoteApproveState.ReadyToApprove)?.code

    AlertDialog(
        onDismissRequest = { onDismiss(activeClaimedCode) },
        icon = { Icon(Icons.Rounded.QrCodeScanner, contentDescription = null) },
        title = { Text("Connecter un appareil") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                when (state) {
                    is RemoteApproveState.Idle, is RemoteApproveState.Error -> {
                        Text(
                            text = "Scanne le QR code affiché sur l'écran à connecter ou saisis le code à 6 chiffres manuellement.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        Button(
                            onClick = onLaunchQrScan,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCodeScanner,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Scanner un QR code",
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (!showManualInput) {
                            TextButton(onClick = { showManualInput = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.Keyboard,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Saisir le code manuellement")
                            }
                        } else {
                            OutlinedTextField(
                                value = codeInput,
                                onValueChange = { input ->
                                    codeInput = input.filter { it.isDigit() }.take(6)
                                },
                                label = { Text("Code à 6 chiffres") },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { if (codeInput.length == 6) onClaim(codeInput) }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (state is RemoteApproveState.Error) {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    is RemoteApproveState.Loading -> {
                        ContainedLoadingIndicator(modifier = Modifier.padding(vertical = 12.dp))
                    }

                    is RemoteApproveState.ReadyToApprove -> {
                        val deviceText = listOfNotNull(
                            state.meta?.device?.browser,
                            state.meta?.device?.os
                        ).joinToString(" sur ").ifBlank { "Nouvel appareil" }
                        val locationText = listOfNotNull(
                            state.meta?.location?.city,
                            state.meta?.location?.country
                        ).joinToString(", ")

                        Text(
                            text = "Autoriser la connexion de cet appareil ?",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = deviceText,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                if (locationText.isNotBlank()) {
                                    Text(
                                        text = locationText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }

                    is RemoteApproveState.Approved -> {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "Appareil connecté avec succès !",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        },
        confirmButton = {
            when (state) {
                is RemoteApproveState.Idle, is RemoteApproveState.Error -> {
                    if (showManualInput) {
                        Button(
                            onClick = { onClaim(codeInput) },
                            enabled = codeInput.length == 6,
                            shape = CircleShape
                        ) {
                            Text("Continuer")
                        }
                    }
                }

                is RemoteApproveState.ReadyToApprove -> {
                    Button(
                        onClick = { onApprove(state.code) },
                        shape = CircleShape
                    ) {
                        Text("Autoriser")
                    }
                }

                is RemoteApproveState.Approved -> {
                    Button(
                        onClick = { onDismiss(null) },
                        shape = CircleShape
                    ) {
                        Text("Terminer")
                    }
                }

                is RemoteApproveState.Loading -> Unit
            }
        },
        dismissButton = {
            if (state !is RemoteApproveState.Approved) {
                TextButton(onClick = { onDismiss(activeClaimedCode) }) {
                    Text("Annuler")
                }
            }
        }
    )
}

private fun launchQrCodeScanner(
    context: Context,
    onCodeScanned: (String) -> Unit,
    onError: (String) -> Unit
) {
    val options = GmsBarcodeScannerOptions.Builder()
        .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
        .enableAutoZoom()
        .build()

    try {
        GmsBarcodeScanning.getClient(context, options)
            .startScan()
            .addOnSuccessListener { barcode ->
                val extracted = extractRemoteActivationCode(barcode.rawValue)
                if (extracted != null) {
                    onCodeScanned(extracted)
                } else {
                    onError("QR code invalide. Scanne un QR code WaveAnime (/activate?code=XXXXXX).")
                }
            }
            .addOnFailureListener {
                onError("Scanner indisponible sur cet appareil. Utilise la saisie manuelle ci-dessous.")
            }
    } catch (_: Exception) {
        onError("Scanner indisponible sur cet appareil. Utilise la saisie manuelle ci-dessous.")
    }
}

private fun openExternalUrl(context: Context, url: String) {
    val uri = Uri.parse(url)
    try {
        CustomTabsIntent.Builder()
            .setShowTitle(true)
            .build()
            .launchUrl(context, uri)
    } catch (_: Exception) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: Exception) {
        }
    }
}

private fun audioLangLabel(code: String): String = when (code) {
    "jpn" -> "Japonais (VO)"
    "fra" -> "Français (VF)"
    "kor" -> "Coréen"
    "zho" -> "Chinois"
    else -> code.uppercase()
}
