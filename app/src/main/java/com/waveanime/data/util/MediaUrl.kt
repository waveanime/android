package com.waveanime.data.util

object MediaUrl {
    private const val CDN_BASE = "https://waveanime.fr"

    fun poster(serieId: String, isLarge: Boolean = false): String {
        val size = if (isLarge) "large" else "small"
        return "$CDN_BASE/media/posters/$serieId-$size.jpeg"
    }

    fun cover(serieId: String, isLarge: Boolean = true): String {
        val size = if (isLarge) "large" else "small"
        return "$CDN_BASE/media/covers/$serieId-$size.jpeg"
    }

    fun thumbnail(
        episodeId: String,
        serieId: String? = null,
        hasThumbnail: Boolean = true,
        isLarge: Boolean = false
    ): String {
        val size = if (isLarge) "large" else "small"
        return if (hasThumbnail) {
            "$CDN_BASE/media/thumbnails/$episodeId-$size.jpeg"
        } else if (serieId != null) {
            cover(serieId, isLarge = false)
        } else {
            ""
        }
    }

    fun manifest(episodeId: String): String {
        return "$CDN_BASE/playback/$episodeId/manifest.mpd"
    }

    fun serieWebUrl(serieId: String): String = "$CDN_BASE/serie/$serieId"

    fun episodeWebUrl(episodeId: String): String = "$CDN_BASE/watch/$episodeId"

    /**
     * Seasons in waveanime-api are 0-indexed:
     * 0 = Hiver, 1 = Printemps, 2 = Été, 3 = Automne.
     */
    fun getSeasonName(seasonNum: Int?): String = when (seasonNum) {
        0 -> "Hiver"
        1 -> "Printemps"
        2 -> "Été"
        3 -> "Automne"
        else -> ""
    }

    fun formatLabel(format: String): String = when (format.lowercase()) {
        "movie" -> "Film"
        "kai" -> "Kai"
        else -> "Série"
    }
}
