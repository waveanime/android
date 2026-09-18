package com.waveanime.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class SeriesDetailResponse(
    val serie: SerieInfo,
    val genres: List<GenreItem> = emptyList(),
    val themes: List<GenreItem> = emptyList(),
    val ratings: RatingsInfo? = null,
    val seasons: List<SeasonInfo> = emptyList(),
    val episodes: List<EpisodeInfo> = emptyList(),
    @SerialName("user_notification") val userNotification: Boolean = false
)

@Serializable
data class SerieInfo(
    val id: String,
    @SerialName("created_timestamp") val createdTimestamp: Long? = null,
    @SerialName("title_jpn") val titleJpn: String? = null,
    @SerialName("title_eng") val titleEng: String? = null,
    @SerialName("title_fra") val titleFra: String? = null,
    val format: String = "serie"
) {
    val displayTitle: String
        get() = titleFra?.takeIf { it.isNotBlank() }
            ?: titleEng?.takeIf { it.isNotBlank() }
            ?: titleJpn?.takeIf { it.isNotBlank() }
            ?: "Titre inconnu"
}

@Serializable
data class RatingsInfo(
    val total: Int = 0,
    val average: Double = 0.0,
    val me: Int? = null,
    val distribution: Map<String, Int> = emptyMap()
)

@Serializable
data class SeasonInfo(
    val id: String,
    val number: Int,
    val title: String? = null,
    val synopsis: String? = null,
    @SerialName("release_year") val releaseYear: Int? = null,
    @SerialName("release_season") val releaseSeason: Int? = null
)

@Serializable
data class EpisodeInfo(
    val id: String,
    @SerialName("serie_id") val serieId: String,
    @SerialName("season_id") val seasonId: String,
    @SerialName("created_timestamp") val createdTimestamp: Long? = null,
    val title: String = "",
    val number: Int = 1,
    @SerialName("season_number") val seasonNumber: Int = 1,
    @SerialName("has_thumbnail") val hasThumbnail: Int = 0,
    val duration: Double = 0.0,
    @SerialName("progress_time") val progressTime: Double = 0.0,
    @SerialName("progress_edited_timestamp") val progressEditedTimestamp: Long? = null,
    val views: Long = 0
)