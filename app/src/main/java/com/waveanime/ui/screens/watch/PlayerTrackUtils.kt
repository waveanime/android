package com.waveanime.ui.screens.watch

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import com.waveanime.data.model.EpisodeFullInfo
import com.waveanime.data.model.EpisodeProgression
import com.waveanime.data.model.UserPreferences
import com.waveanime.data.player.AbrStrategy
import com.waveanime.data.player.PlayerDevConfig
import com.waveanime.ui.util.copyToClipboard
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

internal val PLAYBACK_SPEEDS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

internal val MAX_BITRATE_OPTIONS_KBPS: List<Pair<Int?, String>> = listOf(
    null to "Illimité",
    1_500 to "1.5 Mbps",
    3_000 to "3 Mbps",
    6_000 to "6 Mbps",
    12_000 to "12 Mbps"
)

internal const val PROGRESSION_SAVE_INTERVAL_SEC = 6
internal const val MIN_PLAYBACK_TIME_FOR_SAVE_MS = 20_000L

private val STANDARD_HEIGHTS = listOf(2160, 1440, 1080, 720, 480, 360, 240, 144)
private val SUPPORTED_AUDIO_LANGS = setOf("jpn", "fra", "kor", "zho")
private val SUPPORTED_SUBTITLE_TRACKS = setOf("fra_full", "fra_forced")

internal data class TrackOption(
    val label: String,
    val isSelected: Boolean,
    val trackGroup: TrackGroup?,
    val trackIndex: Int,
    val subtitle: String? = null,
    val sortKey: Long = 0L,
    val language: String? = null,
)

internal data class PlayerStatsSnapshot(
    val episodeId: String = "",
    val manifestUrl: String = "",
    val resolutionFps: String = "—",
    val videoCodec: String = "—",
    val colorSpace: String = "—",
    val videoBitrate: String = "—",
    val videoRepId: String = "—",
    val videoDecoder: String = "—",
    val framesInfo: String = "—",
    val audioInfo: String = "—",
    val audioDecoder: String = "—",
    val bandwidthEstimate: String = "—",
    val bufferAheadSec: Float = 0f,
    val dashMode: String = "Auto (ABR)"
)

internal enum class SkipChapterType(val buttonLabel: String) {
    RECAP("Passer le récap"),
    OPENING("Passer l'intro"),
    ENDING("Passer l'outro")
}

internal data class ActiveSkipChapter(
    val type: SkipChapterType,
    val targetSeconds: Double
)

internal fun activeChapterAt(episode: EpisodeFullInfo, currentSec: Double): ActiveSkipChapter? {
    return when {
        episode.prevStart != null && episode.prevEnd != null &&
            currentSec >= episode.prevStart && currentSec < episode.prevEnd ->
            ActiveSkipChapter(SkipChapterType.RECAP, episode.prevEnd)

        episode.opStart != null && episode.opEnd != null &&
            currentSec >= episode.opStart && currentSec < episode.opEnd ->
            ActiveSkipChapter(SkipChapterType.OPENING, episode.opEnd)

        episode.edStart != null && episode.edEnd != null &&
            currentSec >= episode.edStart && currentSec < episode.edEnd ->
            ActiveSkipChapter(SkipChapterType.ENDING, episode.edEnd)

        else -> null
    }
}

internal fun shouldAutoSkip(type: SkipChapterType, prefs: UserPreferences?): Boolean = when (type) {
    SkipChapterType.RECAP -> prefs?.skipPrev ?: true
    SkipChapterType.OPENING -> prefs?.skipOp ?: false
    SkipChapterType.ENDING -> prefs?.skipEd ?: false
}

/**
 * Normalizes BCP-47 / ISO-639-1 language codes (e.g. "ja", "fr") to ISO-639-2
 * codes expected by the WaveAnime backend ("jpn", "fra", "kor", "zho").
 */
internal fun toIso639_2(lang: String?): String? {
    val clean = lang?.lowercase(Locale.US)?.substringBefore('-')?.trim().orEmpty()
    if (clean.isEmpty() || clean == "und") return null
    return when (clean) {
        "ja", "jpn" -> "jpn"
        "fr", "fra", "fre" -> "fra"
        "ko", "kor" -> "kor"
        "zh", "zho", "chi" -> "zho"
        "en", "eng" -> "eng"
        else -> clean
    }
}

internal fun resolveSupportedAudioLang(lang: String?, fallback: String = "jpn"): String {
    val iso2 = toIso639_2(lang)
    return if (iso2 != null && iso2 in SUPPORTED_AUDIO_LANGS) iso2 else fallback
}

internal fun resolveSupportedSubtitleTrack(
    language: String?,
    label: String?,
    isDisabled: Boolean
): String? {
    if (isDisabled) return null
    val iso2 = toIso639_2(language) ?: return null
    val isForced = label?.contains("forced", ignoreCase = true) == true ||
        label?.contains("forcé", ignoreCase = true) == true
    val candidate = "${iso2}_${if (isForced) "forced" else "full"}"
    return candidate.takeIf { it in SUPPORTED_SUBTITLE_TRACKS }
}

/**
 * Mirrors WavePlayer web (`getInitialTracks`):
 * Resume audio > User profile preference > "jpn".
 */
internal fun resolvePreferredAudioLanguage(
    userPreferences: UserPreferences?,
    progression: EpisodeProgression?
): String {
    return resolveSupportedAudioLang(
        progression?.audio ?: userPreferences?.audioLang ?: "jpn"
    )
}

/**
 * Mirrors WavePlayer web (`getInitialTracks`):
 * Returns ISO-639-2 subtitle language to prefer, or null when subtitles should start disabled.
 */
internal fun resolvePreferredSubtitleLanguage(
    preferredAudio: String,
    userPreferences: UserPreferences?,
    progression: EpisodeProgression?
): String? {
    val resumeSub = progression?.subtitle?.trim()?.lowercase(Locale.US)
    if (resumeSub != null) {
        if (resumeSub == "none") return null
        val lang = resumeSub.substringBefore('_')
        return toIso639_2(lang)
    }
    val prefSub = toIso639_2(userPreferences?.subtitleLang)
    if (prefSub == null) return null
    return if (preferredAudio != prefSub) prefSub else null
}

/**
 * Standardizes non-16:9 cinema crops (e.g. 1920x800 -> 1080p) like WavePlayer web.
 */
internal fun getStandardHeight(width: Int, height: Int): Int {
    if (width <= 0 || height <= 0) return height.coerceAtLeast(0)
    val isStandardRatio = abs((width.toDouble() / height.toDouble()) - (16.0 / 9.0)) < 0.1
    if (isStandardRatio) return height
    return STANDARD_HEIGHTS.firstOrNull { h -> width >= (h * (16.0 / 9.0)).roundToInt() - 10 }
        ?: (width / (16.0 / 9.0)).roundToInt()
}

internal fun qualityBadgeForHeight(stdHeight: Int): String? = when (stdHeight) {
    2160 -> "4K"
    1440 -> "QHD"
    1080 -> "FHD"
    720 -> "HD"
    else -> null
}

/**
 * Parses HDR / color primaries from RFC 6381 codec strings (mirrors WavePlayer web).
 */
internal fun parseColorInfoCodec(codec: String?): String {
    val c = codec?.trim().orEmpty()
    if (c.isEmpty()) return "bt709 / bt709"
    if (Regex("^(?:dvh1|dvhe|dav1)", RegexOption.IGNORE_CASE).containsMatchIn(c)) {
        return "bt2020 / Dolby Vision (DV)"
    }
    val av1Match = Regex(
        "^av01\\.\\d+\\.\\w+\\.\\d+\\.\\d+\\.\\d{3}\\.(\\d+)\\.(\\d+)",
        RegexOption.IGNORE_CASE
    ).find(c)
    if (av1Match != null) {
        val pNum = av1Match.groupValues[1].toIntOrNull() ?: 1
        val tNum = av1Match.groupValues[2].toIntOrNull() ?: 1
        val primStr = when (pNum) {
            1 -> "bt709"
            9 -> "bt2020"
            12 -> "display-p3"
            else -> "prim($pNum)"
        }
        val transStr = when (tNum) {
            1 -> "bt709"
            16 -> "smpte2084"
            18 -> "arib-std-b67"
            else -> "transfer($tNum)"
        }
        return when (tNum) {
            16 -> "$primStr / $transStr (HDR10)"
            18 -> "$primStr / $transStr (HLG)"
            else -> "$primStr / $transStr"
        }
    }
    if (Regex("^vp09\\.0[23]", RegexOption.IGNORE_CASE).containsMatchIn(c) ||
        Regex("^(?:hvc1|hev1)\\.2\\.", RegexOption.IGNORE_CASE).containsMatchIn(c)
    ) {
        return "bt2020 / smpte2084 (HDR10)"
    }
    return "bt709 / bt709"
}

@OptIn(UnstableApi::class)
internal fun applyDevTrackSelection(
    base: TrackSelectionParameters,
    config: PlayerDevConfig,
    keepManualVideoOverride: Boolean
): TrackSelectionParameters {
    val builder = base.buildUpon()
    if (!keepManualVideoOverride) {
        builder.clearOverridesOfType(C.TRACK_TYPE_VIDEO)
    }
    if (config.preferredCodec.mimeType != null) {
        builder.setPreferredVideoMimeType(config.preferredCodec.mimeType)
    } else {
        builder.setPreferredVideoMimeTypes()
    }
    builder.setForceHighestSupportedBitrate(config.abrStrategy == AbrStrategy.HIGHEST)
    builder.setForceLowestBitrate(config.abrStrategy == AbrStrategy.LOWEST)
    builder.setMaxVideoBitrate(
        config.maxBitrateKbps?.let { it * 1000 } ?: Int.MAX_VALUE
    )
    return builder.build()
}

@OptIn(UnstableApi::class)
internal fun extractVideoTrackOptions(
    tracks: Tracks,
    hasManualVideoLock: Boolean
): List<TrackOption> {
    val items = mutableListOf<TrackOption>()

    tracks.groups
        .filter { it.type == C.TRACK_TYPE_VIDEO }
        .forEach { group ->
            for (i in 0 until group.length) {
                if (!group.isTrackSupported(i)) continue
                val format = group.getTrackFormat(i)
                val stdHeight = getStandardHeight(format.width, format.height).takeIf { it > 0 }
                val badge = stdHeight?.let { qualityBadgeForHeight(it) }
                val codec = shortCodecName(format.sampleMimeType, format.codecs)
                val bitrate = if (format.bitrate > 0) formatBitrate(format.bitrate.toLong()) else null
                val fps = if (format.frameRate > 0f) "${format.frameRate.toInt()} fps" else null
                val mainLabel = buildString {
                    if (stdHeight != null) {
                        append("${stdHeight}p")
                        if (badge != null) append(" $badge")
                    } else {
                        append("Vidéo")
                    }
                    append(" • $codec")
                    if (bitrate != null) append(" • $bitrate")
                }
                val subParts = listOfNotNull(
                    if (format.width > 0 && format.height > 0) "${format.width}×${format.height}" else null,
                    fps,
                    format.codecs?.takeIf { it.isNotBlank() },
                    format.id?.takeIf { it.isNotBlank() }?.let { "id:$it" }
                )
                val sortKey = (stdHeight?.toLong() ?: 0L) * 100_000_000L + format.bitrate.coerceAtLeast(0).toLong()
                items.add(
                    TrackOption(
                        label = mainLabel,
                        subtitle = subParts.joinToString(" • ").takeIf { it.isNotBlank() },
                        isSelected = hasManualVideoLock && group.isTrackSelected(i),
                        trackGroup = group.mediaTrackGroup,
                        trackIndex = i,
                        sortKey = sortKey
                    )
                )
            }
        }

    items.sortByDescending { it.sortKey }
    if (items.isNotEmpty()) {
        items.add(
            0,
            TrackOption(
                label = "Auto (ABR)",
                subtitle = "Adaptation automatique selon le réseau",
                isSelected = !hasManualVideoLock,
                trackGroup = null,
                trackIndex = -1
            )
        )
    }
    return items
}

internal fun shortCodecName(mimeType: String?, codecs: String?): String {
    val c = codecs?.lowercase(Locale.US).orEmpty()
    return when {
        mimeType == MimeTypes.VIDEO_AV1 || c.startsWith("av01") -> "AV1"
        mimeType == MimeTypes.VIDEO_H265 || c.startsWith("hvc1") || c.startsWith("hev1") -> "HEVC"
        mimeType == MimeTypes.VIDEO_H264 || c.startsWith("avc1") -> "H.264"
        mimeType == MimeTypes.VIDEO_VP9 || c.startsWith("vp09") || c.startsWith("vp9") -> "VP9"
        mimeType == MimeTypes.AUDIO_OPUS || c.startsWith("opus") -> "Opus"
        mimeType == MimeTypes.AUDIO_AAC || c.startsWith("mp4a") -> "AAC"
        mimeType == MimeTypes.AUDIO_E_AC3 || mimeType == MimeTypes.AUDIO_E_AC3_JOC -> "E-AC-3"
        mimeType == MimeTypes.AUDIO_AC3 -> "AC-3"
        mimeType == MimeTypes.AUDIO_FLAC -> "FLAC"
        !mimeType.isNullOrBlank() -> mimeType.substringAfter('/').uppercase(Locale.US)
        else -> "—"
    }
}

internal fun formatBitrate(bps: Long): String {
    if (bps <= 0L) return "—"
    return if (bps >= 1_000_000L) {
        String.format(Locale.US, "%.2f Mbps", bps / 1_000_000.0)
    } else {
        "${bps / 1_000L} kbps"
    }
}

internal fun formatDecoderLabel(decoderName: String): String {
    val isSoftware = decoderName.startsWith("c2.android.", ignoreCase = true) ||
        decoderName.startsWith("OMX.google.", ignoreCase = true) ||
        decoderName.contains("dav1d", ignoreCase = true) ||
        decoderName.contains("sw", ignoreCase = true)
    return "$decoderName (${if (isSoftware) "SW" else "HW"})"
}

internal fun copyPlayerDebugStats(context: Context, stats: PlayerStatsSnapshot) {
    val text = buildString {
        appendLine("WaveAnime Player Debug")
        appendLine("Episode: ${stats.episodeId} (Rep: ${stats.videoRepId})")
        appendLine("Manifest: ${stats.manifestUrl}")
        appendLine("DASH: ${stats.dashMode}")
        appendLine("Video: ${stats.resolutionFps} | ${stats.videoCodec} | ${stats.videoBitrate}")
        appendLine("Color: ${stats.colorSpace}")
        appendLine("Video Decoder: ${stats.videoDecoder} | ${stats.framesInfo}")
        appendLine("Audio: ${stats.audioInfo} | Decoder: ${stats.audioDecoder}")
        appendLine(String.format(Locale.US, "Bandwidth: %s | Buffer: %.1fs", stats.bandwidthEstimate, stats.bufferAheadSec))
    }
    copyToClipboard(context, "WaveAnime Debug", text, "Infos debug copiées")
}

@OptIn(UnstableApi::class)
internal fun extractTrackOptions(
    tracks: Tracks,
    trackType: Int,
    includeOffOption: Boolean
): List<TrackOption> {
    val result = mutableListOf<TrackOption>()
    var anySelected = false

    tracks.groups
        .filter { it.type == trackType }
        .forEach { group ->
            for (i in 0 until group.length) {
                if (!group.isTrackSupported(i)) continue
                val format = group.getTrackFormat(i)
                val selected = group.isTrackSelected(i)
                if (selected) anySelected = true

                val label = formatTrackLabel(format.language, format.label, result.size + 1)
                result.add(
                    TrackOption(
                        label = label,
                        isSelected = selected,
                        trackGroup = group.mediaTrackGroup,
                        trackIndex = i,
                        language = format.language
                    )
                )
            }
        }

    if (includeOffOption && result.isNotEmpty()) {
        result.add(
            0,
            TrackOption(
                label = "Désactivés",
                isSelected = !anySelected,
                trackGroup = null,
                trackIndex = -1
            )
        )
    }

    return result
}

internal fun formatTrackLabel(language: String?, label: String?, fallbackIndex: Int): String {
    val langName = when (language?.lowercase(Locale.US)) {
        "jpn", "ja" -> "Japonais (VO)"
        "fra", "fre", "fr" -> "Français"
        "kor", "ko" -> "Coréen"
        "zho", "chi", "zh" -> "Chinois"
        "eng", "en" -> "Anglais"
        "spa", "es" -> "Espagnol"
        "deu", "ger", "de" -> "Allemand"
        "ita", "it" -> "Italien"
        null, "", "und" -> null
        else -> language.uppercase(Locale.US)
    }
    return when {
        langName != null && !label.isNullOrBlank() && !label.equals(langName, ignoreCase = true) ->
            "$langName • $label"
        langName != null -> langName
        !label.isNullOrBlank() -> label
        else -> "Piste $fallbackIndex"
    }
}

internal fun formatMediaTime(millis: Long): String {
    val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
