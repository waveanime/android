package com.waveanime.ui.screens.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.waveanime.data.api.ApiClient
import com.waveanime.data.auth.SessionStore
import com.waveanime.data.model.RemoteClaimMeta
import com.waveanime.data.model.RemoteClaimedPayload
import com.waveanime.data.model.UpdatePreferencesRequest
import com.waveanime.data.model.UserProfile
import com.waveanime.data.model.UserSession
import io.ktor.client.plugins.ClientRequestException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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

sealed interface RemoteApproveState {
    data object Idle : RemoteApproveState
    data object ManualEntry : RemoteApproveState
    data object Loading : RemoteApproveState
    data class ReadyToApprove(val code: String, val meta: RemoteClaimMeta?) : RemoteApproveState
    data object Approved : RemoteApproveState
    data class Error(val message: String) : RemoteApproveState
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

    private val _sessions = MutableStateFlow<List<UserSession>>(emptyList())
    val sessions = _sessions.asStateFlow()

    private val _isLoadingSessions = MutableStateFlow(false)
    val isLoadingSessions = _isLoadingSessions.asStateFlow()

    private val _isRefreshingProfile = MutableStateFlow(false)
    val isRefreshingProfile = _isRefreshingProfile.asStateFlow()

    private val _remoteApproveState = MutableStateFlow<RemoteApproveState>(RemoteApproveState.Idle)
    val remoteApproveState = _remoteApproveState.asStateFlow()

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
            _sessions.value = emptyList()
            return
        }

        viewModelScope.launch {
            if (_uiState.value !is AuthUiState.SignedIn) {
                _uiState.value = AuthUiState.Loading
            }
            try {
                val user = ApiClient.getMe()
                _uiState.value = AuthUiState.SignedIn(user)
                loadSessions()
            } catch (e: CancellationException) {
                throw e
            } catch (e: ClientRequestException) {
                if (e.response.status.value == 401) {
                    SessionStore.clearToken()
                    _uiState.value = AuthUiState.SignedOut
                    _sessions.value = emptyList()
                } else {
                    _errorMessage.value = ApiClient.toUserMessage(e)
                    if (_uiState.value !is AuthUiState.SignedIn) {
                        _uiState.value = AuthUiState.SignedOut
                    }
                }
            } catch (e: Exception) {
                _errorMessage.value = ApiClient.toUserMessage(e)
                if (_uiState.value !is AuthUiState.SignedIn) {
                    _uiState.value = AuthUiState.SignedOut
                }
            }
        }
    }

    fun refreshProfile() {
        val token = SessionStore.getToken()
        if (token.isNullOrBlank()) return
        viewModelScope.launch {
            _isRefreshingProfile.value = true
            try {
                val user = ApiClient.getMe()
                _uiState.value = AuthUiState.SignedIn(user)
                loadSessions()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorMessage.value = ApiClient.toUserMessage(e)
            } finally {
                _isRefreshingProfile.value = false
            }
        }
    }

    fun loadSessions() {
        viewModelScope.launch {
            _isLoadingSessions.value = true
            try {
                _sessions.value = ApiClient.getSessions()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep previous sessions list on transient error
            } finally {
                _isLoadingSessions.value = false
            }
        }
    }

    fun revokeSession(sessionId: String) {
        val currentSessionId = (_uiState.value as? AuthUiState.SignedIn)?.user?.sessionId
        if (sessionId == currentSessionId) {
            logout()
            return
        }
        viewModelScope.launch {
            try {
                ApiClient.deleteSession(sessionId)
                _sessions.value = _sessions.value.filterNot { it.id == sessionId }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorMessage.value = ApiClient.toUserMessage(e)
            }
        }
    }

    fun revokeAllOtherSessions() {
        val currentSessionId = (_uiState.value as? AuthUiState.SignedIn)?.user?.sessionId
        val targets = _sessions.value.filter { it.id != currentSessionId }
        if (targets.isEmpty()) return
        viewModelScope.launch {
            _isLoadingSessions.value = true
            try {
                coroutineScope {
                    targets.map { session ->
                        async {
                            try {
                                ApiClient.deleteSession(session.id)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                            }
                        }
                    }.awaitAll()
                }
                loadSessions()
            } finally {
                _isLoadingSessions.value = false
            }
        }
    }

    fun claimRemoteCode(rawCode: String) {
        val code = rawCode.filter { it.isDigit() }
        if (code.length != 6) {
            _remoteApproveState.value = RemoteApproveState.Error("Saisis un code à 6 chiffres.")
            return
        }
        viewModelScope.launch {
            _remoteApproveState.value = RemoteApproveState.Loading
            try {
                val response = ApiClient.claimRemoteCode(code)
                _remoteApproveState.value = RemoteApproveState.ReadyToApprove(code, response.meta)
            } catch (e: CancellationException) {
                throw e
            } catch (e: ClientRequestException) {
                val msg = when (e.response.status.value) {
                    400 -> "Code invalide ou expiré."
                    409 -> "Ce code est déjà en cours d'utilisation."
                    else -> ApiClient.toUserMessage(e)
                }
                _remoteApproveState.value = RemoteApproveState.Error(msg)
            } catch (e: Exception) {
                _remoteApproveState.value = RemoteApproveState.Error(ApiClient.toUserMessage(e))
            }
        }
    }

    fun approveRemoteCode(code: String) {
        viewModelScope.launch {
            _remoteApproveState.value = RemoteApproveState.Loading
            try {
                ApiClient.approveRemoteCode(code)
                _remoteApproveState.value = RemoteApproveState.Approved
                loadSessions()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _remoteApproveState.value = RemoteApproveState.Error(ApiClient.toUserMessage(e))
            }
        }
    }

    fun cancelRemoteCode(code: String?) {
        val activeCode = code?.takeIf { it.length == 6 }
        _remoteApproveState.value = RemoteApproveState.Idle
        if (activeCode != null) {
            viewModelScope.launch {
                try {
                    ApiClient.cancelRemoteCode(activeCode)
                } catch (_: Exception) {
                }
            }
        }
    }

    fun resetRemoteApproveState() {
        _remoteApproveState.value = RemoteApproveState.Idle
    }

    fun openManualRemoteEntry() {
        _remoteApproveState.value = RemoteApproveState.ManualEntry
    }

    fun reportRemoteApproveError(message: String) {
        _remoteApproveState.value = RemoteApproveState.Error(message)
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
        loadSessions()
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
                    }
                }
                SessionStore.clearToken()
                _sessions.value = emptyList()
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
