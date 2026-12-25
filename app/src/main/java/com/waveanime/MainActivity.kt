package com.waveanime

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.waveanime.data.auth.AuthCallbackBus
import com.waveanime.data.auth.SessionStore
import com.waveanime.data.player.PlayerDevPrefs
import com.waveanime.data.theme.AppThemePrefs
import com.waveanime.data.theme.ThemeMode
import com.waveanime.ui.components.WaveImageLoader
import com.waveanime.ui.navigation.MainScreen
import com.waveanime.ui.theme.WaveAnimeTheme
import com.waveanime.ui.util.LocalIsTv
import com.waveanime.ui.util.detectIsTv

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SessionStore.init(applicationContext)
        PlayerDevPrefs.init(applicationContext)
        AppThemePrefs.init(applicationContext)
        WaveImageLoader.init(applicationContext)
        AuthCallbackBus.handleUri(intent?.data)
        val isTv = detectIsTv(applicationContext)
        enableEdgeToEdge()
        setContent {
            val themeConfig by AppThemePrefs.config.collectAsState()
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (themeConfig.mode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }

            LaunchedEffect(darkTheme) {
                val barStyle = if (darkTheme) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }

            CompositionLocalProvider(LocalIsTv provides isTv) {
                WaveAnimeTheme(themeConfig = themeConfig) {
                    MainScreen()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        AuthCallbackBus.handleUri(intent.data)
    }
}
