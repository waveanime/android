package com.waveanime

import com.waveanime.data.api.ApiClient
import com.waveanime.data.model.EpisodeDetailResponse
import com.waveanime.data.model.HomeResponse
import com.waveanime.data.model.SerieInfo
import com.waveanime.data.model.SeriesDetailResponse
import com.waveanime.data.model.formatEpisodeNumber
import com.waveanime.data.util.MediaUrl
import com.waveanime.ui.screens.watch.formatMediaTime
import com.waveanime.ui.screens.watch.formatTrackLabel
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class WaveAnimeUnitTests {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    @Test
    fun mediaUrl_buildsExpectedUrls() {
        assertEquals(
            "https://waveanime.fr/media/posters/abc-small.jpeg",
            MediaUrl.poster("abc")
        )
        assertEquals(
            "https://waveanime.fr/media/posters/abc-large.jpeg",
            MediaUrl.poster("abc", isLarge = true)
        )
        assertEquals(
            "https://waveanime.fr/media/covers/abc-large.jpeg",
            MediaUrl.cover("abc")
        )
        assertEquals(
            "https://waveanime.fr/media/thumbnails/ep1-small.jpeg",
            MediaUrl.thumbnail("ep1", serieId = "s1", hasThumbnail = true)
        )
        assertEquals(
            "https://waveanime.fr/media/covers/s1-small.jpeg",
            MediaUrl.thumbnail("ep1", serieId = "s1", hasThumbnail = false)
        )
        assertEquals(
            "https://waveanime.fr/playback/ep1/manifest.mpd",
            MediaUrl.manifest("ep1")
        )
    }

    @Test
    fun mediaUrl_mapsZeroIndexedSeasonNamesAndFormats() {
        assertEquals("Hiver", MediaUrl.getSeasonName(0))
        assertEquals("Printemps", MediaUrl.getSeasonName(1))
        assertEquals("Été", MediaUrl.getSeasonName(2))
        assertEquals("Automne", MediaUrl.getSeasonName(3))
        assertEquals("", MediaUrl.getSeasonName(null))
        assertEquals("", MediaUrl.getSeasonName(99))

        assertEquals("Film", MediaUrl.formatLabel("movie"))
        assertEquals("Kai", MediaUrl.formatLabel("kai"))
        assertEquals("Série", MediaUrl.formatLabel("serie"))
    }

    @Test
    fun formatEpisodeNumber_handlesIntegersAndDecimals() {
        assertEquals("1", formatEpisodeNumber(1.0))
        assertEquals("100", formatEpisodeNumber(100.0))
        assertEquals("12.5", formatEpisodeNumber(12.5))
    }

    @Test
    fun homeResponse_deserializesLiveApiSchemaWithBooleansAndDecimals() {
        val sampleJson = """
            {
              "heroes": [
                {
                  "id": "HsJ4Ww0elfK",
                  "title": "Jujutsu Kaisen",
                  "format": "serie",
                  "synopsis": "Synopsis",
                  "release_season": 0,
                  "release_year": 2026,
                  "has_episodes": 1,
                  "score": 98.5,
                  "genres": [{"id": 1, "name": "Action"}],
                  "in_wavelist": false
                }
              ],
              "selections": {
                "resumes": [],
                "released_episodes": [
                  {
                    "id": "BHPpWWlk6w-",
                    "season_id": "NX3cIvoidjf",
                    "serie_id": "SYXaLYd_snw",
                    "title": null,
                    "number": 12.5,
                    "has_thumbnail": false,
                    "duration": 2498.91,
                    "season_number": 1,
                    "serie_title": "Arcane",
                    "recent_episode_count": 1
                  }
                ],
                "populars": [
                  {
                    "id": "HsJ4Ww0elfK",
                    "title": "Jujutsu Kaisen",
                    "format": "serie",
                    "has_episodes": 1,
                    "score": 98.5
                  }
                ]
              },
              "current_release_date": {"release_year": 2026, "release_season": 3}
            }
        """.trimIndent()

        val parsed = json.decodeFromString<HomeResponse>(sampleJson)
        assertEquals(1, parsed.heroes.size)
        assertTrue(parsed.heroes[0].hasEpisodes)
        assertFalse(parsed.heroes[0].inWavelist)
        assertEquals(98.5, parsed.heroes[0].score)
        assertEquals(1, parsed.selections.releasedEpisodes.size)
        assertFalse(parsed.selections.releasedEpisodes[0].hasThumbnail)
        assertEquals("12.5", parsed.selections.releasedEpisodes[0].formattedNumber)
        assertNull(parsed.selections.releasedEpisodes[0].title)
        assertEquals("Automne", MediaUrl.getSeasonName(parsed.currentReleaseDate?.releaseSeason))
    }

    @Test
    fun seriesAndEpisodeDetail_deserializesLiveApiNullablesAndBooleans() {
        val seriesJson = """
            {
              "serie": {"id": "s1", "title_jpn": "JJK", "title_eng": null, "title_fra": null, "format": "serie"},
              "genres": [],
              "themes": [],
              "ratings": {"total": 11, "average": 5, "me": 0, "distribution": {"5": 100}},
              "seasons": [{"id": "sea1", "number": 1}],
              "episodes": [
                {
                  "id": "ep1",
                  "serie_id": "s1",
                  "season_id": "sea1",
                  "title": null,
                  "number": 1,
                  "season_number": 1,
                  "has_thumbnail": true,
                  "duration": 1435,
                  "progress_time": null,
                  "progress_edited_timestamp": null,
                  "views": 22
                }
              ],
              "user_notification": null
            }
        """.trimIndent()

        val detail = json.decodeFromString<SeriesDetailResponse>(seriesJson)
        assertNull(detail.userNotification)
        assertTrue(detail.episodes[0].hasThumbnail)
        assertNull(detail.episodes[0].progressTime)

        val epJson = """
            {
              "episode": {
                "id": "ep1",
                "season_id": "sea1",
                "serie_id": "s1",
                "title": null,
                "number": 1,
                "has_thumbnail": true,
                "duration": 1435,
                "season_number": 1,
                "serie_title": "JJK"
              },
              "tracks": [],
              "votes": {"likes": 2, "dislikes": 0, "me": 0},
              "nextEpisode": {
                "id": "ep2",
                "number": 2.5,
                "season_number": 1,
                "title": null,
                "has_thumbnail": false,
                "duration": 1435
              }
            }
        """.trimIndent()

        val epDetail = json.decodeFromString<EpisodeDetailResponse>(epJson)
        assertTrue(epDetail.episode.hasThumbnail)
        assertFalse(epDetail.nextEpisode!!.hasThumbnail)
        assertEquals("2.5", epDetail.nextEpisode.formattedNumber)
    }

    @Test
    fun serieInfo_displayTitleFallbacks() {
        assertEquals(
            "Attaque des Titans",
            SerieInfo(id = "1", titleFra = "Attaque des Titans", titleEng = "Attack on Titan", titleJpn = "Shingeki").displayTitle
        )
        assertEquals(
            "Attack on Titan",
            SerieInfo(id = "1", titleFra = "  ", titleEng = "Attack on Titan", titleJpn = "Shingeki").displayTitle
        )
        assertEquals(
            "Shingeki",
            SerieInfo(id = "1", titleFra = null, titleEng = "", titleJpn = "Shingeki").displayTitle
        )
        assertEquals(
            "Titre inconnu",
            SerieInfo(id = "1").displayTitle
        )
    }

    @Test
    fun formatMediaTime_supportsMinutesAndHours() {
        assertEquals("00:00", formatMediaTime(0L))
        assertEquals("00:00", formatMediaTime(-5000L))
        assertEquals("01:05", formatMediaTime(65_000L))
        assertEquals("24:10", formatMediaTime(1_450_000L))
        assertEquals("1:45:03", formatMediaTime(6_303_000L))
    }

    @Test
    fun formatTrackLabel_formatsLanguagesProperly() {
        assertEquals("Japonais (VO)", formatTrackLabel("jpn", null, 1))
        assertEquals("Français", formatTrackLabel("fra", null, 1))
        assertEquals("Français • Complet", formatTrackLabel("fr", "Complet", 1))
        assertEquals("Piste 2", formatTrackLabel("und", null, 2))
    }

    @Test
    fun apiClient_mapsNetworkErrorsToFriendlyMessages() {
        assertTrue(ApiClient.toUserMessage(UnknownHostException()).contains("connexion"))
        assertTrue(ApiClient.toUserMessage(SocketTimeoutException()).contains("temps"))
    }
}
