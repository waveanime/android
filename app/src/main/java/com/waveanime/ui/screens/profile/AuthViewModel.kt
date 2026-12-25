package com.waveanime.ui.screens.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.waveanime.data.api.ApiClient
import com.waveanime.data.auth.SessionStore
import com.waveanime.data.model.RemoteClaimedPayload
import com.waveanime.data.model.UpdatePreferencesRequest
import com.waveanime.data.model.UserProfile
import io.ktor.client.plugins.ClientRequestException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface AuthUiState {
    data object Loading : AuthUiState
    data object SignedOut : AuthUiState
    data class SignedIn(val user: UserProfile) : AuthUiState
}

sealed interface RemoteLoginState {
    data object Idle : RemoteLoginState
    data object Connecting : RemoteLoginState
    data class WaitingForClaim(val code: String) : RemoteLoginState
    data class Claimed(val code: String, val user: RemoteClaimedPayload) : RemoteLoginState
    data class Error(val message: String) : RemoteLoginState
}

class AuthViewModel : ViewModel() {

    private val _uiState = MutableStateFlow<AuthUiState>(AuthUiState.Loading)
    val uiState = _uiState.asStateFlow()

    private val _isAuthenticating = MutableStateFlow(false)
    val isAuthenticating = _isAuthenticating.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage = _errorMessage.asStateFlow()

    private val _remoteLoginState = MutableStateFlow<RemoteLoginState>(RemoteLoginState.Idle)
    val remoteLoginState = _remoteLoginState.asStateFlow()

    private val _authVersion = MutableStateFlow(0)
    val authVersion = _authVersion.asStateFlow()

    private var remoteLoginJob: Job? = null

    init {
        loadCurrentUser()
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun reportAuthError(message: String) {
        _errorMessage.value = message
    }

    fun loadCurrentUser() {
        val token = SessionStore.getToken()
        if (token.isNullOrBlank()) {
            _uiState.value = AuthUiState.SignedOut
            return
        }

        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            try {
                val user = ApiClient.getMe()
                _uiState.value = AuthUiState.SignedIn(user)
            } catch (e: CancellationException) {
                throw e
            } catch (e: ClientRequestException) {
                if (e.response.status.value == 401) {
                    SessionStore.clearToken()
                    _uiState.value = AuthUiState.SignedOut
                } else {
                    _errorMessage.value = ApiClient.toUserMessage(e)
                    _uiState.value = AuthUiState.SignedOut
                }
            } catch (e: Exception) {
                _errorMessage.value = ApiClient.toUserMessage(e)
                _uiState.value = AuthUiState.SignedOut
            }
        }
    }

    fun completeDiscordOAuth(code: String) {
        viewModelScope.launch {
            _isAuthenticating.value = true
            _errorMessage.value = null
            try {
                val tokenResp = ApiClient.exchangeDiscordCode(code)
                completeLoginWithToken(tokenResp.token)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorMessage.value = ApiClient.toUserMessage(e)
            } finally {
                _isAuthenticating.value = false
            }
        }
    }

    fun startRemoteLogin() {
        stopRemoteLogin()
        _errorMessage.value = null
        remoteLoginJob = viewModelScope.launch {
            _remoteLoginState.value = RemoteLoginState.Connecting
            var latestCode = ""
            try {
                ApiClient.streamRemoteLogin(
                    onCode = { code ->
                        latestCode = code
                        _remoteLoginState.value = RemoteLoginState.WaitingForClaim(code)
                    },
                    onClaimed = { user ->
                        _remoteLoginState.value = RemoteLoginState.Claimed(latestCode, user)
                    },
                    onApproved = { token ->
                        viewModelScope.launch {
                            _isAuthenticating.value = true
                            try {
                                completeLoginWithToken(token)
                                _remoteLoginState.value = RemoteLoginState.Idle
                            } catch (e: Exception) {
                                _errorMessage.value = ApiClient.toUserMessage(e)
                                _remoteLoginState.value = RemoteLoginState.Idle
                            } finally {
                                _isAuthenticating.value = false
                            }
                        }
                    }
                )
                // Stream closed before approval (e.g. 5 min timeout or cancelled remotely)
                if (_uiState.value !is AuthUiState.SignedIn && _remoteLoginState.value !is RemoteLoginState.Idle) {
                    _remoteLoginState.value = RemoteLoginState.Error("Code expiré. Génère un nouveau code.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _remoteLoginState.value = RemoteLoginState.Error(ApiClient.toUserMessage(e))
            }
        }
    }

    fun stopRemoteLogin() {
        remoteLoginJob?.cancel()
        remoteLoginJob = null
        _remoteLoginState.value = RemoteLoginState.Idle
    }

    private suspend fun completeLoginWithToken(token: String) {
        SessionStore.saveToken(token)
        val user = ApiClient.getMe()
        _uiState.value = AuthUiState.SignedIn(user)
        _authVersion.value++
    }

    fun updatePreferences(request: UpdatePreferencesRequest) {
        val current = (_uiState.value as? AuthUiState.SignedIn)?.user ?: return
        viewModelScope.launch {
            try {
                val updated = ApiClient.updatePreferences(request)
                _uiState.value = AuthUiState.SignedIn(current.copy(preferences = updated))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorMessage.value = ApiClient.toUserMessage(e)
            }
        }
    }

    fun logout() {
        val currentUser = (_uiState.value as? AuthUiState.SignedIn)?.user
        viewModelScope.launch {
            _isAuthenticating.value = true
            try {
                currentUser?.sessionId?.let { sessionId ->
                    try {
                        ApiClient.deleteSession(sessionId)
                    } catch (_: Exception) {
                        // Proceed with local sign-out even if remote revocation fails
                    }
                }
                SessionStore.clearToken()
                _uiState.value = AuthUiState.SignedOut
                _authVersion.value++
            } finally {
                _isAuthenticating.value = false
            }
        }
    }

    override fun onCleared() {
        stopRemoteLogin()
        super.onCleared()
    }
}
