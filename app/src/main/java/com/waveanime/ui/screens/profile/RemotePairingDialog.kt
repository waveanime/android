package com.waveanime.ui.screens.profile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.waveanime.ui.theme.WaveIcon
import com.waveanime.ui.theme.WaveIcons

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PairRemoteDeviceDialog(
    state: RemoteApproveState,
    onLaunchQrScan: () -> Unit,
    onClaim: (String) -> Unit,
    onApprove: (String) -> Unit,
    onDismiss: (String?) -> Unit
) {
    var codeInput by remember { mutableStateOf("") }
    val activeClaimedCode = (state as? RemoteApproveState.ReadyToApprove)?.code

    AlertDialog(
        onDismissRequest = { onDismiss(activeClaimedCode) },
        icon = { WaveIcon(WaveIcons.QrCodeScanner, contentDescription = null) },
        title = { Text("Connecter un appareil") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                when (state) {
                    is RemoteApproveState.Idle, is RemoteApproveState.ManualEntry, is RemoteApproveState.Error -> {
                        Text(
                            text = "Entre le code à 6 chiffres affiché sur l'écran à connecter.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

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

                        TextButton(onClick = onLaunchQrScan) {
                            WaveIcon(
                                icon = WaveIcons.QrCodeScanner,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Scanner un QR code")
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
                        WaveIcon(
                            icon = WaveIcons.CheckCircle,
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
                is RemoteApproveState.Idle, is RemoteApproveState.ManualEntry, is RemoteApproveState.Error -> {
                    Button(
                        onClick = { onClaim(codeInput) },
                        enabled = codeInput.length == 6,
                        shape = CircleShape
                    ) {
                        Text("Continuer")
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
