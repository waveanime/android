package com.waveanime

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import com.waveanime.data.auth.AuthCallbackBus
import com.waveanime.data.auth.SessionStore
import com.waveanime.data.player.PlayerDevPrefs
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
        WaveImageLoader.init(applicationContext)
        AuthCallbackBus.handleUri(intent?.data)
        val isTv = detectIsTv(applicationContext)
        enableEdgeToEdge()
        setContent {
            CompositionLocalProvider(LocalIsTv provides isTv) {
                WaveAnimeTheme {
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
