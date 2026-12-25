package com.waveanime.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class EpisodeDetailResponse(
    val episode: EpisodeFullInfo,
    val tracks: List<MediaTrack> = emptyList(),
    val votes: EpisodeVotes? = null,
    val nextEpisode: NextEpisodeInfo? = null
)

@Serializable
data class EpisodeFullInfo(
    val id: String,
    @SerialName("season_id") val seasonId: String,
    @SerialName("serie_id") val serieId: String,
    @SerialName("created_timestamp") val createdTimestamp: Long? = null,
    @SerialName("released_timestamp") val releasedTimestamp: Long? = null,
    val title: String? = null,
    val number: Double = 1.0,
    @SerialName("op_start") val opStart: Double? = null,
    @SerialName("op_end") val opEnd: Double? = null,
    @SerialName("ed_start") val edStart: Double? = null,
    @SerialName("ed_end") val edEnd: Double? = null,
    @SerialName("prev_start") val prevStart: Double? = null,
    @SerialName("prev_end") val prevEnd: Double? = null,
    @Serializable(with = FlexibleBooleanSerializer::class)
    @SerialName("has_thumbnail") val hasThumbnail: Boolean = false,
    val duration: Double = 0.0,
    @SerialName("season_number") val seasonNumber: Int = 1,
    @SerialName("serie_title") val serieTitle: String = ""
) {
    val formattedNumber: String get() = formatEpisodeNumber(number)
}

@Serializable
data class MediaTrack(
    @SerialName("episode_id") val episodeId: String,
    val type: String, // "video", "audio" ou "subtitle"
    val language: String,
    val flags: Int = 0
)

@Serializable
data class EpisodeVotes(
    val likes: Int = 0,
    val dislikes: Int = 0,
    val me: Int = 0
)

@Serializable
data class NextEpisodeInfo(
    val id: String,
    val number: Double = 1.0,
    @SerialName("season_number") val seasonNumber: Int = 1,
    val title: String? = null,
    @Serializable(with = FlexibleBooleanSerializer::class)
    @SerialName("has_thumbnail") val hasThumbnail: Boolean = false,
    val duration: Double = 0.0
) {
    val formattedNumber: String get() = formatEpisodeNumber(number)
}

@Serializable
data class EpisodeProgression(
    val audio: String? = null,
    val subtitle: String? = null,
    val time: Double? = null
)
