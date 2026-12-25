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

internal data class CodecOption(
    val label: String,
    val subtitle: String? = null,
    val isSelected: Boolean,
    val trackGroup: TrackGroup?,
    val supportedTrackIndices: List<Int> = emptyList(),
    val codecShortName: String = "—",
)

internal data class VideoHdrState(
    val hasHdrAndSdr: Boolean = false,
    val isHdrActive: Boolean = false,
    val hdrBadge: String = "HDR",
    val preferredHdrGroup: TrackGroup? = null,
    val preferredHdrIndices: List<Int> = emptyList(),
    val preferredSdrGroup: TrackGroup? = null,
    val preferredSdrIndices: List<Int> = emptyList()
)

internal data class ChapterMarker(
    val startFraction: Float,
    val endFraction: Float,
    val type: SkipChapterType
)

internal fun buildChapterMarkers(episode: EpisodeFullInfo, durationMs: Long): List<ChapterMarker> {
    if (durationMs <= 0L) return emptyList()
    val durationSec = durationMs / 1000.0
    val markers = mutableListOf<ChapterMarker>()

    fun add(start: Double?, end: Double?, type: SkipChapterType) {
        if (start == null || end == null || end <= start) return
        val s = (start / durationSec).toFloat().coerceIn(0f, 1f)
        val e = (end / durationSec).toFloat().coerceIn(s, 1f)
        if (e > s) markers.add(ChapterMarker(s, e, type))
    }

    add(episode.prevStart, episode.prevEnd, SkipChapterType.RECAP)
    add(episode.opStart, episode.opEnd, SkipChapterType.OPENING)
    add(episode.edStart, episode.edEnd, SkipChapterType.ENDING)
    return markers.sortedBy { it.startFraction }
}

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

internal enum class SkipChapterType(val buttonLabel: String, val chapterTitle: String) {
    RECAP("Passer le récap", "Récapitulatif"),
    OPENING("Passer l'intro", "Opening"),
    ENDING("Passer l'outro", "Ending")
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

internal fun isHdrCodec(codec: String?): Boolean {
    val info = parseColorInfoCodec(codec)
    return info.contains("HDR10") || info.contains("HLG") || info.contains("Dolby Vision")
}

internal fun hdrBadgeForCodec(codec: String?): String? {
    val info = parseColorInfoCodec(codec)
    return when {
        info.contains("Dolby Vision") -> "DV"
        info.contains("HDR10") -> "HDR10"
        info.contains("HLG") -> "HLG"
        else -> null
    }
}

@OptIn(UnstableApi::class)
internal fun resolveVideoHdrState(
    tracks: Tracks,
    lockedVideoCodecGroup: TrackGroup?
): VideoHdrState {
    val videoGroups = tracks.groups.filter { group ->
        group.type == C.TRACK_TYPE_VIDEO && (0 until group.length).any { group.isTrackSupported(it) }
    }
    if (videoGroups.size < 2) return VideoHdrState()

    val activeGroup = resolveActiveVideoGroup(tracks, lockedVideoCodecGroup)

    fun groupPrimaryFormat(group: Tracks.Group) = (0 until group.length)
        .filter { group.isTrackSupported(it) }
        .map { group.getTrackFormat(it) }
        .maxByOrNull { it.height * 10_000L + it.bitrate }

    val hdrGroups = videoGroups.filter { g -> isHdrCodec(groupPrimaryFormat(g)?.codecs) }
    val sdrGroups = videoGroups.filter { g -> !isHdrCodec(groupPrimaryFormat(g)?.codecs) }
    if (hdrGroups.isEmpty() || sdrGroups.isEmpty()) return VideoHdrState()

    val bestHdr = hdrGroups.firstOrNull { it == activeGroup } ?: hdrGroups.first()
    val bestSdr = sdrGroups.firstOrNull { it == activeGroup } ?: sdrGroups.first()
    val hdrBadge = hdrBadgeForCodec(groupPrimaryFormat(bestHdr)?.codecs) ?: "HDR"
    val isActiveHdr = activeGroup != null && isHdrCodec(groupPrimaryFormat(activeGroup)?.codecs)

    return VideoHdrState(
        hasHdrAndSdr = true,
        isHdrActive = isActiveHdr,
        hdrBadge = hdrBadge,
        preferredHdrGroup = bestHdr.mediaTrackGroup,
        preferredHdrIndices = (0 until bestHdr.length).filter { bestHdr.isTrackSupported(it) },
        preferredSdrGroup = bestSdr.mediaTrackGroup,
        preferredSdrIndices = (0 until bestSdr.length).filter { bestSdr.isTrackSupported(it) }
    )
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
internal fun resolveActiveVideoGroup(
    tracks: Tracks,
    lockedVideoCodecGroup: TrackGroup?
): Tracks.Group? {
    val videoGroups = tracks.groups.filter { group ->
        group.type == C.TRACK_TYPE_VIDEO && (0 until group.length).any { group.isTrackSupported(it) }
    }
    if (videoGroups.isEmpty()) return null
    if (lockedVideoCodecGroup != null) {
        videoGroups.firstOrNull { it.mediaTrackGroup == lockedVideoCodecGroup }?.let { return it }
    }
    return videoGroups.firstOrNull { it.isSelected } ?: videoGroups.first()
}

/**
 * Lists ONLY the video qualities (resolutions/bitrates) belonging to the currently active
 * video codec adaptation set, plus an "Auto (ABR)" entry at the top.
 */
@OptIn(UnstableApi::class)
internal fun extractVideoTrackOptions(
    tracks: Tracks,
    lockedVideoCodecGroup: TrackGroup?,
    hasManualQualityLock: Boolean
): List<TrackOption> {
    val activeGroup = resolveActiveVideoGroup(tracks, lockedVideoCodecGroup) ?: return emptyList()
    val items = mutableListOf<TrackOption>()

    for (i in 0 until activeGroup.length) {
        if (!activeGroup.isTrackSupported(i)) continue
        val format = activeGroup.getTrackFormat(i)
        val stdHeight = getStandardHeight(format.width, format.height).takeIf { it > 0 }
        val badge = stdHeight?.let { qualityBadgeForHeight(it) }
        val bitrate = if (format.bitrate > 0) formatBitrate(format.bitrate.toLong()) else null
        val fps = if (format.frameRate > 0f) "${format.frameRate.toInt()} fps" else null
        val mainLabel = buildString {
            if (stdHeight != null) {
                append("${stdHeight}p")
                if (badge != null) append(" $badge")
            } else {
                append("Vidéo")
            }
            if (bitrate != null) append(" • $bitrate")
        }
        val subParts = listOfNotNull(
            if (format.width > 0 && format.height > 0) "${format.width}×${format.height}" else null,
            fps,
            format.id?.takeIf { it.isNotBlank() }?.let { "id:$it" }
        )
        val sortKey = (stdHeight?.toLong() ?: 0L) * 100_000_000L + format.bitrate.coerceAtLeast(0).toLong()
        items.add(
            TrackOption(
                label = mainLabel,
                subtitle = subParts.joinToString(" • ").takeIf { it.isNotBlank() },
                isSelected = hasManualQualityLock && activeGroup.isTrackSelected(i),
                trackGroup = activeGroup.mediaTrackGroup,
                trackIndex = i,
                sortKey = sortKey
            )
        )
    }

    items.sortByDescending { it.sortKey }
    if (items.isNotEmpty()) {
        val activeCodec = (0 until activeGroup.length)
            .firstOrNull { activeGroup.isTrackSupported(it) }
            ?.let { activeGroup.getTrackFormat(it) }
            ?.let { shortCodecName(it.sampleMimeType, it.codecs) }
        items.add(
            0,
            TrackOption(
                label = "Auto (ABR)",
                subtitle = if (activeCodec != null) {
                    "Adaptation automatique ($activeCodec)"
                } else {
                    "Adaptation automatique selon le réseau"
                },
                isSelected = !hasManualQualityLock,
                trackGroup = null,
                trackIndex = -1
            )
        )
    }
    return items
}

/**
 * Lists all supported video codec adaptation sets in the DASH manifest so the user can
 * switch codecs (e.g. AV1 / HEVC HDR10 / H.264) independently of resolution.
 */
@OptIn(UnstableApi::class)
internal fun extractVideoCodecOptions(
    tracks: Tracks,
    lockedVideoCodecGroup: TrackGroup?
): List<CodecOption> {
    val videoGroups = tracks.groups.filter { group ->
        group.type == C.TRACK_TYPE_VIDEO && (0 until group.length).any { group.isTrackSupported(it) }
    }
    if (videoGroups.isEmpty()) return emptyList()

    val activeGroup = resolveActiveVideoGroup(tracks, lockedVideoCodecGroup)
    val result = mutableListOf<CodecOption>()

    if (videoGroups.size > 1) {
        result.add(
            CodecOption(
                label = "Auto",
                subtitle = "Laisse ExoPlayer choisir le meilleur codec",
                isSelected = lockedVideoCodecGroup == null,
                trackGroup = null,
                codecShortName = "Auto"
            )
        )
    }

    videoGroups.forEach { group ->
        val supportedIndices = (0 until group.length).filter { group.isTrackSupported(it) }
        val formats = supportedIndices.map { group.getTrackFormat(it) }
        val primary = formats.maxByOrNull { it.height * 10_000L + it.bitrate } ?: formats.first()
        val codecShort = shortCodecName(primary.sampleMimeType, primary.codecs)
        val colorInfo = parseColorInfoCodec(primary.codecs)
        val dynamicRangeTag = when {
            colorInfo.contains("Dolby Vision") -> "DV"
            colorInfo.contains("HDR10") -> "HDR10"
            colorInfo.contains("HLG") -> "HLG"
            else -> null
        }
        val maxStdHeight = formats.maxOfOrNull { getStandardHeight(it.width, it.height) }?.takeIf { it > 0 }
        val label = buildString {
            append(codecShort)
            if (dynamicRangeTag != null) append(" ($dynamicRangeTag)")
        }
        val subtitleParts = listOfNotNull(
            maxStdHeight?.let { "jusqu'à ${it}p" },
            "${supportedIndices.size} qualité${if (supportedIndices.size > 1) "s" else ""}",
            primary.codecs?.substringBefore('.')?.takeIf { it.isNotBlank() }
        )
        val isSelected = if (lockedVideoCodecGroup != null) {
            group.mediaTrackGroup == lockedVideoCodecGroup
        } else {
            videoGroups.size == 1 && group == activeGroup
        }
        result.add(
            CodecOption(
                label = label,
                subtitle = subtitleParts.joinToString(" • ").takeIf { it.isNotBlank() },
                isSelected = isSelected,
                trackGroup = group.mediaTrackGroup,
                supportedTrackIndices = supportedIndices,
                codecShortName = label
            )
        )
    }

    return result
}

/**
 * Lists deduplicated audio languages (one row per language), picking the track matching
 * the currently active audio codec whenever available so switching language keeps the codec.
 */
@OptIn(UnstableApi::class)
internal fun extractAudioLanguageOptions(tracks: Tracks): List<TrackOption> {
    val audioGroups = tracks.groups.filter { group ->
        group.type == C.TRACK_TYPE_AUDIO && (0 until group.length).any { group.isTrackSupported(it) }
    }
    if (audioGroups.isEmpty()) return emptyList()

    val activeAudioFormat = audioGroups
        .firstOrNull { it.isSelected }
        ?.let { g -> (0 until g.length).firstOrNull { g.isTrackSelected(it) }?.let { g.getTrackFormat(it) } }
    val activeAudioCodec = activeAudioFormat?.let { shortCodecName(it.sampleMimeType, it.codecs) }

    data class AudioCandidate(
        val group: Tracks.Group,
        val trackIndex: Int,
        val langKey: String,
        val rawLanguage: String?,
        val label: String?,
        val codecShort: String,
        val isSelected: Boolean,
        val bitrate: Int
    )

    val candidates = mutableListOf<AudioCandidate>()
    audioGroups.forEachIndexed { gIdx, group ->
        for (i in 0 until group.length) {
            if (!group.isTrackSupported(i)) continue
            val f = group.getTrackFormat(i)
            val normLang = toIso639_2(f.language) ?: f.language?.lowercase(Locale.US) ?: "track_${gIdx}_$i"
            candidates.add(
                AudioCandidate(
                    group = group,
                    trackIndex = i,
                    langKey = normLang,
                    rawLanguage = f.language,
                    label = f.label,
                    codecShort = shortCodecName(f.sampleMimeType, f.codecs),
                    isSelected = group.isTrackSelected(i),
                    bitrate = f.bitrate.coerceAtLeast(0)
                )
            )
        }
    }

    return candidates
        .groupBy { it.langKey }
        .values
        .mapIndexed { idx, groupCandidates ->
            val chosen = groupCandidates.firstOrNull { it.isSelected }
                ?: groupCandidates.firstOrNull { activeAudioCodec != null && it.codecShort == activeAudioCodec }
                ?: groupCandidates.maxByOrNull { it.bitrate }
                ?: groupCandidates.first()
            TrackOption(
                label = formatTrackLabel(chosen.rawLanguage, chosen.label, idx + 1),
                isSelected = groupCandidates.any { it.isSelected },
                trackGroup = chosen.group.mediaTrackGroup,
                trackIndex = chosen.trackIndex,
                language = chosen.rawLanguage
            )
        }
}

/**
 * Lists ONLY the audio codecs available for the currently active audio language
 * (e.g. Opus vs AAC for the active language, mirroring WavePlayer web).
 */
@OptIn(UnstableApi::class)
internal fun extractAudioCodecOptions(tracks: Tracks): List<CodecOption> {
    val audioGroups = tracks.groups.filter { group ->
        group.type == C.TRACK_TYPE_AUDIO && (0 until group.length).any { group.isTrackSupported(it) }
    }
    if (audioGroups.isEmpty()) return emptyList()

    val activeGroup = audioGroups.firstOrNull { it.isSelected } ?: audioGroups.first()
    val activeIdx = (0 until activeGroup.length).firstOrNull { activeGroup.isTrackSelected(it) }
        ?: (0 until activeGroup.length).firstOrNull { activeGroup.isTrackSupported(it) }
        ?: return emptyList()
    val activeFormat = activeGroup.getTrackFormat(activeIdx)
    val activeLangKey = toIso639_2(activeFormat.language) ?: activeFormat.language?.lowercase(Locale.US)

    val options = mutableListOf<CodecOption>()
    audioGroups.forEach { group ->
        for (i in 0 until group.length) {
            if (!group.isTrackSupported(i)) continue
            val f = group.getTrackFormat(i)
            val langKey = toIso639_2(f.language) ?: f.language?.lowercase(Locale.US)
            if (activeLangKey != null && langKey != activeLangKey) continue

            val codecShort = shortCodecName(f.sampleMimeType, f.codecs)
            val ch = when (f.channelCount) {
                1 -> "1.0 Mono"
                2 -> "2.0 Stereo"
                6 -> "5.1 Surround"
                8 -> "7.1 Surround"
                in 3..Int.MAX_VALUE -> "${f.channelCount}ch"
                else -> null
            }
            val sr = if (f.sampleRate > 0) "${f.sampleRate / 1000} kHz" else null
            val br = if (f.bitrate > 0) formatBitrate(f.bitrate.toLong()) else null
            val subtitle = listOfNotNull(
                ch,
                sr,
                br,
                f.codecs?.takeIf { it.isNotBlank() }
            ).joinToString(" • ").takeIf { it.isNotBlank() }

            options.add(
                CodecOption(
                    label = codecShort,
                    subtitle = subtitle,
                    isSelected = group.isTrackSelected(i),
                    trackGroup = group.mediaTrackGroup,
                    supportedTrackIndices = listOf(i),
                    codecShortName = codecShort
                )
            )
        }
    }
    return options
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
