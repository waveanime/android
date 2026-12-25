package com.waveanime.data.theme

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val key: String, val label: String) {
    SYSTEM("system", "Système"),
    DARK("dark", "Sombre"),
    LIGHT("light", "Clair");

    companion object {
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

enum class ThemePalette(val key: String, val label: String) {
    MATERIAL_YOU("material_you", "Material You (dynamique)"),
    WAVEANIME("waveanime", "WaveAnime (bleu)"),
    MATERIAL_DEFAULT("material_default", "Material 3 standard");

    companion object {
        fun fromKey(key: String?): ThemePalette = entries.firstOrNull { it.key == key } ?: MATERIAL_YOU
    }
}

data class AppThemeConfig(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val palette: ThemePalette = ThemePalette.MATERIAL_YOU
)

object AppThemePrefs {
    private const val PREFS_NAME = "waveanime_theme_prefs"
    private const val KEY_MODE = "theme_mode"
    private const val KEY_PALETTE = "theme_palette"

    @Volatile
    private var prefs: SharedPreferences? = null

    private val _config = MutableStateFlow(AppThemeConfig())
    val config: StateFlow<AppThemeConfig> = _config.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = p
        _config.value = AppThemeConfig(
            mode = ThemeMode.fromKey(p.getString(KEY_MODE, null)),
            palette = ThemePalette.fromKey(p.getString(KEY_PALETTE, null))
        )
    }

    fun setMode(mode: ThemeMode) {
        _config.value = _config.value.copy(mode = mode)
        prefs?.edit()?.putString(KEY_MODE, mode.key)?.apply()
    }

    fun setPalette(palette: ThemePalette) {
        _config.value = _config.value.copy(palette = palette)
        prefs?.edit()?.putString(KEY_PALETTE, palette.key)?.apply()
    }
}
