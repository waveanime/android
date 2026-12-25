package com.waveanime.ui.screens.profile

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.waveanime.ui.components.WaveAsyncImage
import com.waveanime.ui.theme.WaveIcon
import com.waveanime.ui.theme.WaveIcons
import com.waveanime.ui.util.tvFocusOutline

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SignedOutContent(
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
                color = MaterialTheme.colorScheme.surfaceContainer,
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
                        WaveIcon(
                            icon = WaveIcons.AccountCircleFilled,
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
                            WaveIcon(
                                icon = WaveIcons.Forum,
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
                            WaveIcon(
                                icon = WaveIcons.QrCode2,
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
                val qrBitmap = remember(remoteState.code) {
                    generateQrBitmap("https://waveanime.fr/activate?code=${remoteState.code}", 320)
                }
                if (qrBitmap != null) {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.size(172.dp)
                    ) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "QR code d'activation",
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(10.dp)
                        )
                    }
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
                        modifier = Modifier.padding(vertical = 14.dp, horizontal = 16.dp)
                    )
                }
                Text(
                    text = "Scanne ce QR code depuis WaveAnime Mobile (Toi → Connecter un appareil) ou saisis le code sur waveanime.fr/activate.",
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
