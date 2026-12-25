package com.waveanime.data.auth

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object SessionStore {
    private const val PREFS_NAME = "waveanime_auth_prefs"
    private const val KEY_TOKEN = "auth_jwt_token"

    @Volatile
    private var prefs: SharedPreferences? = null

    private val _token = MutableStateFlow<String?>(null)
    val token: StateFlow<String?> = _token.asStateFlow()

    fun init(context: Context) {
        if (prefs == null) {
            val appPrefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs = appPrefs
            _token.value = appPrefs.getString(KEY_TOKEN, null)?.takeIf { it.isNotBlank() }
        }
    }

    fun getToken(): String? = _token.value

    fun saveToken(jwt: String) {
        val clean = jwt.trim()
        _token.value = clean
        prefs?.edit()?.putString(KEY_TOKEN, clean)?.apply()
    }

    fun clearToken() {
        _token.value = null
        prefs?.edit()?.remove(KEY_TOKEN)?.apply()
    }
}
