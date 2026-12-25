package com.waveanime

import com.waveanime.data.api.ApiClient
import com.waveanime.data.model.EpisodeDetailResponse
import com.waveanime.data.model.EpisodeFullInfo
import com.waveanime.data.model.EpisodeInfo
import com.waveanime.data.model.EpisodeProgression
import com.waveanime.data.model.HomeResponse
import com.waveanime.data.model.ReleasedEpisodeItem
import com.waveanime.data.model.ResumeItem
import com.waveanime.data.model.SerieInfo
import com.waveanime.data.model.SeriesDetailResponse
import com.waveanime.data.model.UserPreferences
import com.waveanime.data.model.UserProfile
import com.waveanime.data.model.extractRemoteActivationCode
import com.waveanime.data.model.formatEpisodeNumber
import com.waveanime.data.util.DateFormatters
import com.waveanime.data.util.MediaUrl
import com.waveanime.ui.components.formatEpisodeDuration
import com.waveanime.ui.components.formatProgressMinutes
import com.waveanime.ui.components.toEpisodeCardData
import com.waveanime.ui.screens.watch.SkipChapterType
import com.waveanime.ui.screens.watch.activeChapterAt
import com.waveanime.ui.screens.watch.buildChapterMarkers
import com.waveanime.ui.screens.watch.formatBitrate
import com.waveanime.ui.screens.watch.formatMediaTime
import com.waveanime.ui.screens.watch.formatTrackLabel
import com.waveanime.ui.screens.watch.getStandardHeight
import com.waveanime.ui.screens.watch.hdrBadgeForCodec
import com.waveanime.ui.screens.watch.isHdrCodec
import com.waveanime.ui.screens.watch.parseColorInfoCodec
import com.waveanime.ui.screens.watch.qualityBadgeForHeight
import com.waveanime.ui.screens.watch.resolvePreferredAudioLanguage
import com.waveanime.ui.screens.watch.resolvePreferredSubtitleLanguage
import com.waveanime.ui.screens.watch.resolveSupportedAudioLang
import com.waveanime.ui.screens.watch.resolveSupportedSubtitleTrack
import com.waveanime.ui.screens.watch.shortCodecName
import com.waveanime.ui.screens.watch.shouldAutoSkip
import com.waveanime.ui.screens.watch.toIso639_2
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.time.ZoneOffset
import java.time.ZonedDateTime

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
        assertEquals(
            "https://waveanime.fr/serie/s1",
            MediaUrl.serieWebUrl("s1")
        )
        assertEquals(
            "https://waveanime.fr/watch/ep1",
            MediaUrl.episodeWebUrl("ep1")
        )
    }

    @Test
    fun episodeCardData_mapsAllSourcesAndFormatsDuration() {
        val released = ReleasedEpisodeItem(
            id = "e1",
            seasonId = "sea1",
            serieId = "s1",
            title = "Épisode 1",
            number = 1.0,
            hasThumbnail = true,
            duration = 1440.0,
            seasonNumber = 1,
            serieTitle = "Jujutsu Kaisen",
            recentEpisodeCount = 3
        ).toEpisodeCardData()
        assertNull(released.cleanEpisodeTitle)
        assertFalse(released.hasProgress)
        assertEquals(3, released.recentEpisodeCount)

        val resume = ResumeItem(
            id = "e2",
            seasonId = "sea1",
            serieId = "s1",
            title = "Ryômen Sukuna",
            number = 12.5,
            hasThumbnail = false,
            duration = 1500.0,
            seasonNumber = 2,
            serieTitle = "Jujutsu Kaisen",
            progressTime = 750.0
        ).toEpisodeCardData()
        assertEquals("Ryômen Sukuna", resume.cleanEpisodeTitle)
        assertTrue(resume.hasProgress)
        assertEquals(0.5f, resume.progressFraction, 0.001f)
        assertEquals("12.5", resume.formattedNumber)

        val detailEp = EpisodeInfo(
            id = "e3",
            serieId = "s1",
            seasonId = "sea1",
            title = "Final",
            number = 24.0,
            seasonNumber = 1,
            hasThumbnail = true,
            duration = 6300.0,
            views = 42
        ).toEpisodeCardData("Jujutsu Kaisen")
        assertEquals("Jujutsu Kaisen", detailEp.serieTitle)
        assertEquals(42L, detailEp.views)

        assertEquals("24 min", formatEpisodeDuration(1440.0))
        assertEquals("1h 45min", formatEpisodeDuration(6300.0))
        assertEquals("1h", formatEpisodeDuration(3600.0))
        assertEquals("", formatEpisodeDuration(0.0))
        assertEquals("9 sur 41 min", formatProgressMinutes(540.0, 2460.0))
    }

    @Test
    fun dateFormatters_groupDaysAndRelativeAges() {
        val zone = ZoneOffset.UTC
        val now = ZonedDateTime.of(2026, 12, 25, 14, 0, 0, 0, zone).toInstant().toEpochMilli()
        val sameDay = ZonedDateTime.of(2026, 12, 25, 9, 15, 0, 0, zone).toInstant().toEpochMilli()
        val yesterday = ZonedDateTime.of(2026, 12, 24, 14, 12, 0, 0, zone).toInstant().toEpochMilli()
        val twoDaysAgo = ZonedDateTime.of(2026, 12, 23, 3, 22, 0, 0, zone).toInstant().toEpochMilli()
        val sixMonthsAgo = now - (185L * 24L * 60L * 60L * 1000L)

        assertEquals("Aujourd'hui", DateFormatters.formatReleaseDayHeader(sameDay, now, zone))
        assertEquals("Hier", DateFormatters.formatReleaseDayHeader(yesterday, now, zone))
        assertEquals("Avant-hier", DateFormatters.formatReleaseDayHeader(twoDaysAgo, now, zone))
        assertEquals("14:12", DateFormatters.formatReleaseHour(yesterday, zone))
        assertEquals("03:22", DateFormatters.formatReleaseHour(twoDaysAgo, zone))
        assertEquals("il y a 6 mois", DateFormatters.formatRelativeAge(sixMonthsAgo, now))
        assertTrue(DateFormatters.isRecentRelease(twoDaysAgo, now))
        assertFalse(DateFormatters.isRecentRelease(sixMonthsAgo, now))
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
    fun playerDevFormatters_formatCodecsAndBitrates() {
        assertEquals("AV1", shortCodecName("video/av01", "av01.0.08M.10"))
        assertEquals("HEVC", shortCodecName("video/hevc", "hvc1.2.4.L120.90"))
        assertEquals("H.264", shortCodecName("video/avc", "avc1.640028"))
        assertEquals("Opus", shortCodecName("audio/opus", "opus"))
        assertEquals("AAC", shortCodecName("audio/mp4a-latm", "mp4a.40.2"))

        assertEquals("—", formatBitrate(0L))
        assertEquals("512 kbps", formatBitrate(512_000L))
        assertEquals("4.85 Mbps", formatBitrate(4_850_000L))
    }

    @Test
    fun apiClient_mapsNetworkErrorsToFriendlyMessages() {
        assertTrue(ApiClient.toUserMessage(UnknownHostException()).contains("connexion"))
        assertTrue(ApiClient.toUserMessage(SocketTimeoutException()).contains("temps"))
    }

    @Test
    fun auth_buildsDiscordAuthorizeUrlAndParsesProfile() {
        val url = ApiClient.buildDiscordAuthorizeUrl()
        assertTrue(url.startsWith("https://discord.com/oauth2/authorize?"))
        assertTrue(url.contains("client_id=${ApiClient.DISCORD_CLIENT_ID}"))
        assertTrue(url.contains("response_type=code"))
        assertTrue(url.contains("scope=identify"))

        val profileJson = """
            {
              "id": "1234567890",
              "username": "mathis",
              "global_name": "Mathis",
              "avatar": "a_abcdef123",
              "flags": 1,
              "locale": "fr",
              "session_id": "sess_1",
              "preferences": {
                "locale": "fr",
                "audio_lang": "jpn",
                "subtitle_lang": "fra",
                "skip_op": false,
                "skip_ed": 1,
                "skip_prev": true
              }
            }
        """.trimIndent()
        val user = json.decodeFromString<UserProfile>(profileJson)
        assertEquals("Mathis", user.displayName)
        assertEquals("https://cdn.discordapp.com/avatars/1234567890/a_abcdef123.gif?size=256", user.avatarUrl)
        assertEquals("sess_1", user.sessionId)
        assertEquals(true, user.preferences?.skipEd)
        assertEquals(false, user.preferences?.skipOp)

        assertEquals("123456", extractRemoteActivationCode("https://waveanime.fr/activate?code=123456"))
        assertEquals("654321", extractRemoteActivationCode("https://waveanime.fr/activate?foo=bar&code=654321&x=1"))
        assertEquals("987654", extractRemoteActivationCode("987 654"))
        assertNull(extractRemoteActivationCode("https://example.com/nope"))
        assertNull(extractRemoteActivationCode("12345"))
    }

    @Test
    fun wavePlayer_parityHelpersResolveTracksChaptersAndHdrCorrectly() {
        assertEquals("jpn", toIso639_2("ja-JP"))
        assertEquals("fra", toIso639_2("fr"))
        assertEquals("kor", resolveSupportedAudioLang("ko"))
        assertEquals("jpn", resolveSupportedAudioLang("eng"))
        assertEquals("fra_full", resolveSupportedSubtitleTrack("fr", "Français", isDisabled = false))
        assertEquals("fra_forced", resolveSupportedSubtitleTrack("fra", "Français (Forced)", isDisabled = false))
        assertNull(resolveSupportedSubtitleTrack("fra", "Français", isDisabled = true))

        val prefsVo = UserPreferences(audioLang = "jpn", subtitleLang = "fra", skipOp = true, skipEd = false, skipPrev = true)
        val prefsVf = UserPreferences(audioLang = "fra", subtitleLang = "fra")
        val resumeProg = json.decodeFromString<EpisodeProgression>("""{"audio":"fra","subtitle":"none","time":125.5}""")
        assertEquals("fra", resolvePreferredAudioLanguage(prefsVo, resumeProg))
        assertNull(resolvePreferredSubtitleLanguage("fra", prefsVo, resumeProg))
        assertEquals("jpn", resolvePreferredAudioLanguage(prefsVo, null))
        assertEquals("fra", resolvePreferredSubtitleLanguage("jpn", prefsVo, null))
        assertNull(resolvePreferredSubtitleLanguage("fra", prefsVf, null))

        assertEquals(1080, getStandardHeight(1920, 800))
        assertEquals("FHD", qualityBadgeForHeight(1080))
        assertEquals("4K", qualityBadgeForHeight(2160))
        assertTrue(parseColorInfoCodec("av01.0.08M.10.0.110.09.16.09.0").contains("HDR10"))
        assertTrue(parseColorInfoCodec("dvh1.05.06").contains("Dolby Vision"))
        assertEquals("bt709 / bt709", parseColorInfoCodec("avc1.640028"))

        val ep = EpisodeFullInfo(
            id = "ep1",
            seasonId = "s1",
            serieId = "ser1",
            prevStart = 0.0,
            prevEnd = 30.0,
            opStart = 60.0,
            opEnd = 150.0,
            edStart = 1200.0,
            edEnd = 1290.0
        )
        assertEquals(SkipChapterType.RECAP, activeChapterAt(ep, 10.0)?.type)
        assertEquals(SkipChapterType.OPENING, activeChapterAt(ep, 90.0)?.type)
        assertEquals(SkipChapterType.ENDING, activeChapterAt(ep, 1250.0)?.type)
        assertNull(activeChapterAt(ep, 500.0))
        assertTrue(shouldAutoSkip(SkipChapterType.OPENING, prefsVo))
        assertFalse(shouldAutoSkip(SkipChapterType.ENDING, prefsVo))
        assertTrue(shouldAutoSkip(SkipChapterType.RECAP, prefsVo))

        // HDR detection & chapter timeline markers
        assertTrue(isHdrCodec("av01.0.08M.10.0.110.09.16.09.0"))
        assertEquals("HDR10", hdrBadgeForCodec("hvc1.2.4.L153.B0"))
        assertEquals("DV", hdrBadgeForCodec("dvh1.05.06"))
        assertFalse(isHdrCodec("avc1.640028"))
        assertNull(hdrBadgeForCodec("avc1.640028"))

        val markers = buildChapterMarkers(ep, durationMs = 1_500_000L)
        assertEquals(3, markers.size)
        assertEquals(SkipChapterType.RECAP, markers[0].type)
        assertEquals(SkipChapterType.OPENING, markers[1].type)
        assertEquals(SkipChapterType.ENDING, markers[2].type)
        assertTrue(markers[1].startFraction > markers[0].endFraction)
    }
}
