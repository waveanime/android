package com.waveanime.data.api

import com.waveanime.BuildConfig
import com.waveanime.data.auth.SessionStore
import com.waveanime.data.model.EpisodeDetailResponse
import com.waveanime.data.model.EpisodeProgression
import com.waveanime.data.model.GenreItem
import com.waveanime.data.model.HomeResponse
import com.waveanime.data.model.RemoteClaimResponse
import com.waveanime.data.model.RemoteClaimedPayload
import com.waveanime.data.model.RemoteHelloPayload
import com.waveanime.data.model.SearchAnimeItem
import com.waveanime.data.model.SeriesDetailResponse
import com.waveanime.data.model.TokenResponse
import com.waveanime.data.model.UpdatePreferencesRequest
import com.waveanime.data.model.UserPreferences
import com.waveanime.data.model.UserProfile
import com.waveanime.data.model.UserSession
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.ServerResponseException
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.appendPathSegments
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.ConnectException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

object ApiClient {
    private val BASE_URL: String = BuildConfig.API_BASE_URL.trimEnd('/')
    val DISCORD_CLIENT_ID: String = BuildConfig.DISCORD_CLIENT_ID
    val DISCORD_REDIRECT_URI: String = BuildConfig.DISCORD_REDIRECT_URI

    private val jsonConfig = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
        encodeDefaults = false
        explicitNulls = false
    }

    /**
     * Prefer IPv4 addresses over IPv6 while preserving IPv6 fallback (fixes Android TV
     * emulator & dual-stack routers where virtual/broken IPv6 routes stall TCP connect).
     */
    val preferIpv4Dns: Dns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            return Dns.SYSTEM.lookup(hostname).sortedBy { it !is Inet4Address }
        }
    }

    private val apiOkHttpClient = OkHttpClient.Builder()
        .dns(preferIpv4Dns)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val client = HttpClient(OkHttp) {
        engine {
            preconfigured = apiOkHttpClient
        }
        expectSuccess = true
        install(HttpTimeout) {
            connectTimeoutMillis = 10_000
            requestTimeoutMillis = 20_000
            socketTimeoutMillis = 20_000
        }
        install(ContentNegotiation) {
            json(jsonConfig)
        }
        defaultRequest {
            SessionStore.getToken()?.let { token ->
                header(HttpHeaders.Authorization, "Bearer $token")
            }
        }
    }

    private val sseOkHttpClient = OkHttpClient.Builder()
        .dns(preferIpv4Dns)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.MINUTES)
        .build()

    fun buildDiscordAuthorizeUrl(): String {
        val encodedRedirect = URLEncoder.encode(DISCORD_REDIRECT_URI, "UTF-8")
        return "https://discord.com/oauth2/authorize" +
            "?client_id=$DISCORD_CLIENT_ID" +
            "&response_type=code" +
            "&redirect_uri=$encodedRedirect" +
            "&scope=identify"
    }

    suspend fun getHome(): HomeResponse = client.get("$BASE_URL/home").body()

    suspend fun getGenres(): List<GenreItem> = client.get("$BASE_URL/genres").body()

    suspend fun getSeries(
        query: String? = null,
        order: String = "a-z",
        format: String? = null,
        genre: Int? = null,
        limit: Int = 30
    ): List<SearchAnimeItem> {
        return client.get("$BASE_URL/series") {
            query?.takeIf { it.isNotBlank() }?.let { parameter("query", it) }
            parameter("order", order)
            format?.takeIf { it.isNotBlank() }?.let { parameter("format", it) }
            genre?.let { parameter("genre", it) }
            parameter("limit", limit)
        }.body()
    }

    suspend fun getSeriesDetail(serieId: String): SeriesDetailResponse {
        return client.get(BASE_URL) {
            url {
                appendPathSegments("series", serieId)
            }
        }.body()
    }

    suspend fun getEpisodeDetail(episodeId: String): EpisodeDetailResponse {
        return client.get(BASE_URL) {
            url {
                appendPathSegments("episodes", episodeId)
            }
        }.body()
    }

    suspend fun getEpisodeProgression(episodeId: String): EpisodeProgression? {
        return try {
            client.get(BASE_URL) {
                url {
                    appendPathSegments("me", "progressions", episodeId)
                }
            }.body()
        } catch (e: ClientRequestException) {
            if (e.response.status.value == 404 || e.response.status.value == 401) null else throw e
        }
    }

    suspend fun saveEpisodeProgression(
        episodeId: String,
        audio: String,
        subtitle: String?,
        timeSeconds: Int
    ) {
        val payload = buildJsonObject {
            put("audio", audio)
            if (subtitle == null) {
                put("subtitle", JsonNull)
            } else {
                put("subtitle", subtitle)
            }
            put("time", timeSeconds.coerceAtLeast(0))
        }
        client.put(BASE_URL) {
            url {
                appendPathSegments("me", "progressions", episodeId)
            }
            contentType(ContentType.Application.Json)
            setBody(payload)
        }
    }

    // --- Auth & Account ---

    suspend fun exchangeDiscordCode(
        code: String,
        redirectUri: String = DISCORD_REDIRECT_URI
    ): TokenResponse {
        return client.get("$BASE_URL/auth/discord-callback") {
            parameter("code", code)
            parameter("redirect_uri", redirectUri)
        }.body()
    }

    suspend fun getMe(): UserProfile = client.get("$BASE_URL/me").body()

    suspend fun getSessions(): List<UserSession> = client.get("$BASE_URL/me/sessions").body()

    suspend fun deleteSession(sessionId: String) {
        client.delete(BASE_URL) {
            url {
                appendPathSegments("me", "sessions", sessionId)
            }
        }
    }

    suspend fun updatePreferences(request: UpdatePreferencesRequest): UserPreferences {
        val payload = buildJsonObject {
            request.audioLang?.let { put("audio_lang", it) }
            if (request.updateSubtitleLang) {
                if (request.subtitleLang == null) {
                    put("subtitle_lang", JsonNull)
                } else {
                    put("subtitle_lang", request.subtitleLang)
                }
            }
            request.skipOp?.let { put("skip_op", it) }
            request.skipEd?.let { put("skip_ed", it) }
            request.skipPrev?.let { put("skip_prev", it) }
        }
        return client.patch("$BASE_URL/me/preferences") {
            contentType(ContentType.Application.Json)
            setBody(payload)
        }.body()
    }

    suspend fun claimRemoteCode(code: String): RemoteClaimResponse {
        return client.post("$BASE_URL/auth/remote/claim") {
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject { put("code", code) })
        }.body()
    }

    suspend fun approveRemoteCode(code: String) {
        client.post("$BASE_URL/auth/remote/approve") {
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject { put("code", code) })
        }
    }

    suspend fun cancelRemoteCode(code: String) {
        client.post("$BASE_URL/auth/remote/cancel") {
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject { put("code", code) })
        }
    }

    /**
     * Streams SSE events from /api/auth/remote/events for 6-digit remote device login
     * (Android TV or secondary device pairing).
     */
    suspend fun streamRemoteLogin(
        onCode: (String) -> Unit,
        onClaimed: (RemoteClaimedPayload) -> Unit,
        onApproved: (String) -> Unit
    ) = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$BASE_URL/auth/remote/events")
            .header("Accept", "text/event-stream")
            .build()

        val call = sseOkHttpClient.newCall(request)
        val cancelHandle = currentCoroutineContext()[Job]?.invokeOnCompletion {
            call.cancel()
        }
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code}")
                }
                val source = response.body?.source() ?: throw IOException("Empty SSE stream")
                var currentEvent: String? = null
                val dataBuffer = StringBuilder()

                while (currentCoroutineContext().isActive) {
                    val line = source.readUtf8Line() ?: break
                    when {
                        line.startsWith("event:") -> {
                            currentEvent = line.removePrefix("event:").trim()
                        }

                        line.startsWith("data:") -> {
                            if (dataBuffer.isNotEmpty()) dataBuffer.append('\n')
                            dataBuffer.append(line.removePrefix("data:").trim())
                        }

                        line.isEmpty() -> {
                            if (currentEvent != null && dataBuffer.isNotEmpty()) {
                                val payload = dataBuffer.toString()
                                when (currentEvent) {
                                    "hello" -> {
                                        val hello = jsonConfig.decodeFromString<RemoteHelloPayload>(payload)
                                        onCode(hello.code)
                                    }

                                    "claimed" -> {
                                        val claimed = jsonConfig.decodeFromString<RemoteClaimedPayload>(payload)
                                        onClaimed(claimed)
                                    }

                                    "approved" -> {
                                        val approved = jsonConfig.decodeFromString<TokenResponse>(payload)
                                        onApproved(approved.token)
                                        return@withContext
                                    }
                                }
                            }
                            currentEvent = null
                            dataBuffer.setLength(0)
                        }
                    }
                }
            }
        } finally {
            cancelHandle?.dispose()
            call.cancel()
        }
    }

    fun toUserMessage(error: Throwable): String = when (error) {
        is UnknownHostException, is ConnectException ->
            "Pas de connexion internet. Vérifie ton réseau."
        is HttpRequestTimeoutException, is SocketTimeoutException ->
            "Le serveur met trop de temps à répondre."
        is ClientRequestException -> when (error.response.status.value) {
            401 -> "Session expirée. Reconnecte-toi."
            404 -> "Contenu introuvable."
            429 -> "Trop de requêtes, réessaie dans un instant."
            else -> "Erreur de requête (${error.response.status.value})."
        }
        is ServerResponseException ->
            "Le serveur WaveAnime rencontre un problème temporaire."
        is SerializationException ->
            "Erreur de lecture des données reçues."
        is IOException ->
            "Erreur réseau. Réessaie dans un instant."
        else ->
            "Une erreur inattendue est survenue."
    }
}
