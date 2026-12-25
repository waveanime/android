package com.waveanime.data.player

import android.content.Context
import android.content.SharedPreferences
import androidx.media3.common.MimeTypes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class VideoCodecPreference(val label: String, val mimeType: String?) {
    AUTO("Auto", null),
    AV1("AV1", MimeTypes.VIDEO_AV1),
    HEVC("HEVC (H.265)", MimeTypes.VIDEO_H265),
    AVC("AVC (H.264)", MimeTypes.VIDEO_H264);

    companion object {
        fun fromName(name: String?): VideoCodecPreference =
            entries.firstOrNull { it.name == name } ?: AUTO
    }
}

enum class AbrStrategy(val label: String) {
    AUTO("Auto (ABR)"),
    HIGHEST("Qualité max"),
    LOWEST("Débit min");

    companion object {
        fun fromName(name: String?): AbrStrategy =
            entries.firstOrNull { it.name == name } ?: AUTO
    }
}

data class PlayerDevConfig(
    val statsForNerds: Boolean = false,
    val preferredCodec: VideoCodecPreference = VideoCodecPreference.AUTO,
    val abrStrategy: AbrStrategy = AbrStrategy.AUTO,
    val maxBitrateKbps: Int? = null
)

object PlayerDevPrefs {
    private const val PREFS_NAME = "waveanime_player_dev_prefs"
    private const val KEY_STATS = "stats_for_nerds"
    private const val KEY_CODEC = "preferred_codec"
    private const val KEY_ABR = "abr_strategy"
    private const val KEY_MAX_BITRATE = "max_bitrate_kbps"

    private var prefs: SharedPreferences? = null

    private val _config = MutableStateFlow(PlayerDevConfig())
    val config = _config.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = sp
        val savedBitrate = sp.getInt(KEY_MAX_BITRATE, 0).takeIf { it > 0 }
        _config.value = PlayerDevConfig(
            statsForNerds = sp.getBoolean(KEY_STATS, false),
            preferredCodec = VideoCodecPreference.fromName(sp.getString(KEY_CODEC, null)),
            abrStrategy = AbrStrategy.fromName(sp.getString(KEY_ABR, null)),
            maxBitrateKbps = savedBitrate
        )
    }

    fun setStatsForNerds(enabled: Boolean) {
        update(_config.value.copy(statsForNerds = enabled))
    }

    fun setPreferredCodec(codec: VideoCodecPreference) {
        update(_config.value.copy(preferredCodec = codec))
    }

    fun setAbrStrategy(strategy: AbrStrategy) {
        update(_config.value.copy(abrStrategy = strategy))
    }

    fun setMaxBitrateKbps(kbps: Int?) {
        update(_config.value.copy(maxBitrateKbps = kbps))
    }

    private fun update(next: PlayerDevConfig) {
        _config.value = next
        prefs?.edit()
            ?.putBoolean(KEY_STATS, next.statsForNerds)
            ?.putString(KEY_CODEC, next.preferredCodec.name)
            ?.putString(KEY_ABR, next.abrStrategy.name)
            ?.putInt(KEY_MAX_BITRATE, next.maxBitrateKbps ?: 0)
            ?.apply()
    }
}
