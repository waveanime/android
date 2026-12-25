package com.waveanime.data.auth

import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface OAuthCallbackEvent {
    data class Code(val code: String) : OAuthCallbackEvent
    data class Error(val message: String) : OAuthCallbackEvent
}

object AuthCallbackBus {
    private val _pendingEvent = MutableStateFlow<OAuthCallbackEvent?>(null)
    val pendingEvent = _pendingEvent.asStateFlow()

    fun handleUri(uri: Uri?): Boolean {
        if (uri == null) return false
        val isCustomCallback = uri.scheme.equals("waveanime", ignoreCase = true) &&
            uri.host.equals("auth", ignoreCase = true) &&
            (uri.path?.startsWith("/callback") == true)
        if (!isCustomCallback) return false

        val code = uri.getQueryParameter("code")
        val error = uri.getQueryParameter("error")
        val errorDesc = uri.getQueryParameter("error_description")

        return when {
            !code.isNullOrBlank() -> {
                _pendingEvent.value = OAuthCallbackEvent.Code(code)
                true
            }

            !error.isNullOrBlank() -> {
                val msg = if (error == "access_denied") {
                    "Connexion Discord annulée."
                } else {
                    errorDesc?.takeIf { it.isNotBlank() } ?: "Erreur Discord ($error)."
                }
                _pendingEvent.value = OAuthCallbackEvent.Error(msg)
                true
            }

            else -> false
        }
    }

    fun consume() {
        _pendingEvent.value = null
    }
}
