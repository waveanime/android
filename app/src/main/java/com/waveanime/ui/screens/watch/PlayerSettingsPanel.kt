package com.waveanime.ui.screens.watch

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.waveanime.data.player.AbrStrategy
import com.waveanime.data.player.PlayerDevConfig
import com.waveanime.data.player.VideoCodecPreference
import com.waveanime.ui.theme.WaveIcon
import com.waveanime.ui.theme.WaveIcons
import com.waveanime.ui.util.tvClickable
import com.waveanime.ui.util.tvFocusOutline
import kotlinx.coroutines.delay

internal enum class PlayerSettingsPage(val title: String) {
    ROOT("Paramètres"),
    QUALITY("Qualité"),
    AUDIO("Audio"),
    SUBTITLES("Sous-titres"),
    SPEED("Vitesse de lecture"),
    DEV("Avancé & Développeur"),
    VIDEO_CODEC("Codec vidéo"),
    AUDIO_CODEC("Codec audio"),
    DEV_CODEC("Codec vidéo par défaut"),
    DEV_ABR("Stratégie ABR"),
    DEV_BITRATE("Plafond débit vidéo")
}

@Composable
internal fun PlayerSettingsSidePanel(
    initialPage: PlayerSettingsPage = PlayerSettingsPage.ROOT,
    videoTracks: List<TrackOption>,
    activeVideoSummary: String,
    hdrState: VideoHdrState,
    videoCodecs: List<CodecOption>,
    activeVideoCodecSummary: String,
    audioTracks: List<TrackOption>,
    audioCodecs: List<CodecOption>,
    activeAudioCodecSummary: String,
    subtitleTracks: List<TrackOption>,
    currentSpeed: Float,
    devConfig: PlayerDevConfig,
    isTv: Boolean,
    onSelectVideo: (TrackOption) -> Unit,
    onToggleHdr: (Boolean) -> Unit,
    onSelectVideoCodec: (CodecOption) -> Unit,
    onSelectAudio: (TrackOption) -> Unit,
    onSelectAudioCodec: (CodecOption) -> Unit,
    onSelectSubtitle: (TrackOption) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onToggleStats: (Boolean) -> Unit,
    onSelectPreferredCodec: (VideoCodecPreference) -> Unit,
    onSelectAbrStrategy: (AbrStrategy) -> Unit,
    onSelectMaxBitrate: (Int?) -> Unit,
    onCopyDebugInfo: () -> Unit,
    onDismiss: () -> Unit
) {
    var currentPage by remember(initialPage) { mutableStateOf(initialPage) }
    val firstItemFocusRequester = remember { FocusRequester() }
    val headerFallbackFocusRequester = remember { FocusRequester() }

    fun navigateBack(fromSystemBack: Boolean = false) {
        if (fromSystemBack && currentPage == initialPage) {
            onDismiss()
            return
        }
        currentPage = when (currentPage) {
            PlayerSettingsPage.ROOT -> {
                onDismiss()
                return
            }

            PlayerSettingsPage.VIDEO_CODEC,
            PlayerSettingsPage.AUDIO_CODEC,
            PlayerSettingsPage.DEV_CODEC,
            PlayerSettingsPage.DEV_ABR,
            PlayerSettingsPage.DEV_BITRATE -> PlayerSettingsPage.DEV

            else -> PlayerSettingsPage.ROOT
        }
    }

    BackHandler(onBack = { navigateBack(fromSystemBack = true) })

    // Wait for AnimatedContent to attach the new page's LazyColumn before requesting focus
    LaunchedEffect(currentPage, isTv) {
        if (!isTv) return@LaunchedEffect
        withFrameNanos { }
        val focused = runCatching {
            firstItemFocusRequester.requestFocus()
            true
        }.getOrDefault(false)
        if (!focused) {
            delay(80)
            val retried = runCatching {
                firstItemFocusRequester.requestFocus()
                true
            }.getOrDefault(false)
            if (!retried) {
                runCatching { headerFallbackFocusRequester.requestFocus() }
            }
        }
    }

    val activeAudioLabel = audioTracks.firstOrNull { it.isSelected }?.label ?: "Par défaut"
    val activeSubtitleLabel = subtitleTracks.firstOrNull { it.isSelected }?.label ?: "Désactivés"
    val speedLabel = if (currentSpeed == 1.0f) "Normale" else "${currentSpeed}x"
    val bitrateCapLabel = MAX_BITRATE_OPTIONS_KBPS.firstOrNull { it.first == devConfig.maxBitrateKbps }?.second ?: "Illimité"

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .then(
                    if (!isTv) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismiss
                        )
                    } else {
                        Modifier
                    }
                )
        )

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.97f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            shadowElevation = 16.dp,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(16.dp)
                .width(if (isTv) 370.dp else 332.dp)
                .fillMaxHeight()
                .focusGroup()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (currentPage != PlayerSettingsPage.ROOT) {
                        IconButton(
                            onClick = { navigateBack(fromSystemBack = false) },
                            modifier = Modifier
                                .focusRequester(headerFallbackFocusRequester)
                                .tvFocusOutline(shape = CircleShape)
                        ) {
                            WaveIcon(WaveIcons.ArrowBack, contentDescription = "Retour")
                        }
                    } else {
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    Text(
                        text = currentPage.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .then(
                                if (currentPage == PlayerSettingsPage.ROOT) {
                                    Modifier.focusRequester(headerFallbackFocusRequester)
                                } else {
                                    Modifier
                                }
                            )
                            .tvFocusOutline(shape = CircleShape)
                    ) {
                        WaveIcon(WaveIcons.Close, contentDescription = "Fermer")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                AnimatedContent(
                    targetState = currentPage,
                    transitionSpec = {
                        val isGoingDeeper = targetState.ordinal > initialState.ordinal
                        if (isGoingDeeper) {
                            (slideInHorizontally { it / 4 } + fadeIn()) togetherWith
                                (slideOutHorizontally { -it / 4 } + fadeOut())
                        } else {
                            (slideInHorizontally { -it / 4 } + fadeIn()) togetherWith
                                (slideOutHorizontally { it / 4 } + fadeOut())
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    label = "YouTubeSettingsDrillDown"
                ) { page ->
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        when (page) {
                            PlayerSettingsPage.ROOT -> {
                                item(key = "root_quality") {
                                    YouTubeMenuRow(
                                        icon = WaveIcons.Tune,
                                        title = "Qualité",
                                        value = activeVideoSummary,
                                        modifier = Modifier.focusRequester(firstItemFocusRequester),
                                        onClick = { currentPage = PlayerSettingsPage.QUALITY }
                                    )
                                }
                                if (hdrState.hasHdrAndSdr) {
                                    item(key = "root_hdr") {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .tvClickable(shape = RoundedCornerShape(14.dp)) {
                                                    onToggleHdr(!hdrState.isHdrActive)
                                                }
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            WaveIcon(
                                                icon = WaveIcons.Movie,
                                                contentDescription = null,
                                                tint = if (hdrState.isHdrActive) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "HDR (${hdrState.hdrBadge})",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = if (hdrState.isHdrActive) "Flux HDR actif" else "Flux SDR actif",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Switch(
                                                checked = hdrState.isHdrActive,
                                                onCheckedChange = onToggleHdr
                                            )
                                        }
                                    }
                                }
                                item(key = "root_audio") {
                                    YouTubeMenuRow(
                                        icon = WaveIcons.RecordVoiceOver,
                                        title = "Audio",
                                        value = activeAudioLabel,
                                        onClick = { currentPage = PlayerSettingsPage.AUDIO }
                                    )
                                }
                                item(key = "root_subtitles") {
                                    YouTubeMenuRow(
                                        icon = WaveIcons.Subtitles,
                                        title = "Sous-titres",
                                        value = activeSubtitleLabel,
                                        onClick = { currentPage = PlayerSettingsPage.SUBTITLES }
                                    )
                                }
                                item(key = "root_speed") {
                                    YouTubeMenuRow(
                                        icon = WaveIcons.FastForward,
                                        title = "Vitesse de lecture",
                                        value = speedLabel,
                                        onClick = { currentPage = PlayerSettingsPage.SPEED }
                                    )
                                }
                                item(key = "root_divider") {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                    )
                                }
                                item(key = "root_dev") {
                                    YouTubeMenuRow(
                                        icon = WaveIcons.Code,
                                        title = "Avancé & Développeur",
                                        value = if (devConfig.statsForNerds) "Stats ON" else activeVideoCodecSummary,
                                        highlightValue = devConfig.statsForNerds,
                                        onClick = { currentPage = PlayerSettingsPage.DEV }
                                    )
                                }
                            }

                            PlayerSettingsPage.QUALITY -> {
                                if (videoTracks.isEmpty()) {
                                    item {
                                        Text(
                                            text = "Flux DASH adaptatif (Auto)",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                } else {
                                    items(videoTracks.indices.toList()) { idx ->
                                        val option = videoTracks[idx]
                                        SelectableOptionRow(
                                            label = option.label,
                                            subtitle = option.subtitle,
                                            selected = option.isSelected,
                                            modifier = if (idx == 0) Modifier.focusRequester(firstItemFocusRequester) else Modifier,
                                            onClick = {
                                                onSelectVideo(option)
                                                onDismiss()
                                            }
                                        )
                                    }
                                }
                            }

                            PlayerSettingsPage.AUDIO -> {
                                if (audioTracks.isEmpty()) {
                                    item {
                                        Text(
                                            text = "Piste audio par défaut",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                } else {
                                    items(audioTracks.indices.toList()) { idx ->
                                        val option = audioTracks[idx]
                                        SelectableOptionRow(
                                            label = option.label,
                                            selected = option.isSelected,
                                            modifier = if (idx == 0) Modifier.focusRequester(firstItemFocusRequester) else Modifier,
                                            onClick = {
                                                onSelectAudio(option)
                                                onDismiss()
                                            }
                                        )
                                    }
                                }
                            }

                            PlayerSettingsPage.SUBTITLES -> {
                                if (subtitleTracks.isEmpty()) {
                                    item {
                                        Text(
                                            text = "Aucun sous-titre disponible",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                } else {
                                    items(subtitleTracks.indices.toList()) { idx ->
                                        val option = subtitleTracks[idx]
                                        SelectableOptionRow(
                                            label = option.label,
                                            selected = option.isSelected,
                                            modifier = if (idx == 0) Modifier.focusRequester(firstItemFocusRequester) else Modifier,
                                            onClick = {
                                                onSelectSubtitle(option)
                                                onDismiss()
                                            }
                                        )
                                    }
                                }
                            }

                            PlayerSettingsPage.SPEED -> {
                                items(PLAYBACK_SPEEDS.indices.toList()) { idx ->
                                    val speed = PLAYBACK_SPEEDS[idx]
                                    val label = if (speed == 1.0f) "Normale (1x)" else "${speed}x"
                                    SelectableOptionRow(
                                        label = label,
                                        selected = currentSpeed == speed,
                                        modifier = if (idx == 0) Modifier.focusRequester(firstItemFocusRequester) else Modifier,
                                        onClick = {
                                            onSelectSpeed(speed)
                                            onDismiss()
                                        }
                                    )
                                }
                            }

                            PlayerSettingsPage.VIDEO_CODEC -> {
                                if (videoCodecs.isEmpty()) {
                                    item {
                                        Text(
                                            text = "Aucun autre codec vidéo disponible",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                } else {
                                    items(videoCodecs.indices.toList()) { idx ->
                                        val option = videoCodecs[idx]
                                        SelectableOptionRow(
                                            label = option.label,
                                            subtitle = option.subtitle,
                                            selected = option.isSelected,
                                            modifier = if (idx == 0) Modifier.focusRequester(firstItemFocusRequester) else Modifier,
                                            onClick = {
                                                onSelectVideoCodec(option)
                                                currentPage = PlayerSettingsPage.DEV
                                            }
                                        )
                                    }
                                }
                            }

                            PlayerSettingsPage.AUDIO_CODEC -> {
                                if (audioCodecs.isEmpty()) {
                                    item {
                                        Text(
                                            text = "Aucun autre codec audio disponible pour cette langue",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                } else {
                                    items(audioCodecs.indices.toList()) { idx ->
                                        val option = audioCodecs[idx]
                                        SelectableOptionRow(
                                            label = option.label,
                                            subtitle = option.subtitle,
                                            selected = option.isSelected,
                                            modifier = if (idx == 0) Modifier.focusRequester(firstItemFocusRequester) else Modifier,
                                            onClick = {
                                                onSelectAudioCodec(option)
                                                currentPage = PlayerSettingsPage.DEV
                                            }
                                        )
                                    }
                                }
                            }

                            PlayerSettingsPage.DEV -> {
                                item(key = "dev_video_codec") {
                                    YouTubeMenuRow(
                                        icon = WaveIcons.Movie,
                                        title = "Codec vidéo",
                                        value = activeVideoCodecSummary,
                                        modifier = Modifier.focusRequester(firstItemFocusRequester),
                                        onClick = { currentPage = PlayerSettingsPage.VIDEO_CODEC }
                                    )
                                }
                                item(key = "dev_audio_codec") {
                                    YouTubeMenuRow(
                                        icon = WaveIcons.RecordVoiceOver,
                                        title = "Codec audio",
                                        value = activeAudioCodecSummary,
                                        onClick = { currentPage = PlayerSettingsPage.AUDIO_CODEC }
                                    )
                                }
                                item(key = "dev_codecs_divider") {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                    )
                                }
                                item(key = "dev_stats") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .tvClickable(shape = RoundedCornerShape(14.dp)) {
                                                onToggleStats(!devConfig.statsForNerds)
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        WaveIcon(
                                            icon = WaveIcons.Info,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Stats for Nerds",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "HUD codec, débit, buffer & décodeur",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = devConfig.statsForNerds,
                                            onCheckedChange = onToggleStats
                                        )
                                    }
                                }
                                item(key = "dev_codec") {
                                    YouTubeMenuRow(
                                        icon = WaveIcons.Movie,
                                        title = "Codec vidéo préféré",
                                        value = devConfig.preferredCodec.label,
                                        onClick = { currentPage = PlayerSettingsPage.DEV_CODEC }
                                    )
                                }
                                item(key = "dev_abr") {
                                    YouTubeMenuRow(
                                        icon = WaveIcons.Tune,
                                        title = "Stratégie ABR",
                                        value = devConfig.abrStrategy.label,
                                        onClick = { currentPage = PlayerSettingsPage.DEV_ABR }
                                    )
                                }
                                item(key = "dev_bitrate") {
                                    YouTubeMenuRow(
                                        icon = WaveIcons.FastForward,
                                        title = "Plafond débit vidéo",
                                        value = bitrateCapLabel,
                                        onClick = { currentPage = PlayerSettingsPage.DEV_BITRATE }
                                    )
                                }
                                item(key = "dev_divider") {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                    )
                                }
                                item(key = "dev_copy") {
                                    YouTubeMenuRow(
                                        icon = WaveIcons.ContentCopy,
                                        title = "Copier les infos debug & MPD",
                                        value = null,
                                        showChevron = false,
                                        onClick = onCopyDebugInfo
                                    )
                                }
                            }

                            PlayerSettingsPage.DEV_CODEC -> {
                                items(VideoCodecPreference.entries.indices.toList()) { idx ->
                                    val codec = VideoCodecPreference.entries[idx]
                                    SelectableOptionRow(
                                        label = codec.label,
                                        subtitle = codec.mimeType ?: "Laisse ExoPlayer choisir le meilleur codec",
                                        selected = devConfig.preferredCodec == codec,
                                        modifier = if (idx == 0) Modifier.focusRequester(firstItemFocusRequester) else Modifier,
                                        onClick = {
                                            onSelectPreferredCodec(codec)
                                            currentPage = PlayerSettingsPage.DEV
                                        }
                                    )
                                }
                            }

                            PlayerSettingsPage.DEV_ABR -> {
                                items(AbrStrategy.entries.indices.toList()) { idx ->
                                    val strategy = AbrStrategy.entries[idx]
                                    SelectableOptionRow(
                                        label = strategy.label,
                                        selected = devConfig.abrStrategy == strategy,
                                        modifier = if (idx == 0) Modifier.focusRequester(firstItemFocusRequester) else Modifier,
                                        onClick = {
                                            onSelectAbrStrategy(strategy)
                                            currentPage = PlayerSettingsPage.DEV
                                        }
                                    )
                                }
                            }

                            PlayerSettingsPage.DEV_BITRATE -> {
                                items(MAX_BITRATE_OPTIONS_KBPS.indices.toList()) { idx ->
                                    val (kbps, label) = MAX_BITRATE_OPTIONS_KBPS[idx]
                                    SelectableOptionRow(
                                        label = label,
                                        selected = devConfig.maxBitrateKbps == kbps,
                                        modifier = if (idx == 0) Modifier.focusRequester(firstItemFocusRequester) else Modifier,
                                        onClick = {
                                            onSelectMaxBitrate(kbps)
                                            currentPage = PlayerSettingsPage.DEV
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun YouTubeMenuRow(
    @DrawableRes icon: Int,
    title: String,
    value: String?,
    modifier: Modifier = Modifier,
    highlightValue: Boolean = false,
    showChevron: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .tvClickable(shape = RoundedCornerShape(14.dp), onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        WaveIcon(
            icon = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (!value.isNullOrBlank()) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (highlightValue) FontWeight.Bold else FontWeight.Normal,
                color = if (highlightValue) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (showChevron) {
            WaveIcon(
                icon = WaveIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SelectableOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .tvClickable(shape = RoundedCornerShape(14.dp), onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (selected) {
            WaveIcon(
                icon = WaveIcons.Check,
                contentDescription = "Sélectionné",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        } else {
            Spacer(modifier = Modifier.size(18.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
