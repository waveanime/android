package com.waveanime

import com.waveanime.data.api.ApiClient
import com.waveanime.data.model.SerieInfo
import com.waveanime.data.util.MediaUrl
import com.waveanime.ui.screens.watch.formatMediaTime
import com.waveanime.ui.screens.watch.formatTrackLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class WaveAnimeUnitTests {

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
    fun mediaUrl_mapsSeasonNames() {
        assertEquals("Hiver", MediaUrl.getSeasonName(1))
        assertEquals("Printemps", MediaUrl.getSeasonName(2))
        assertEquals("Été", MediaUrl.getSeasonName(3))
        assertEquals("Automne", MediaUrl.getSeasonName(4))
        assertEquals("", MediaUrl.getSeasonName(null))
        assertEquals("", MediaUrl.getSeasonName(99))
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
