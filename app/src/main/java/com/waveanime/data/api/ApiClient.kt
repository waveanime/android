package com.waveanime.data.api

import com.waveanime.data.model.EpisodeDetailResponse
import com.waveanime.data.model.GenreItem
import com.waveanime.data.model.HomeResponse
import com.waveanime.data.model.SearchAnimeItem
import com.waveanime.data.model.SeriesDetailResponse
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.ServerResponseException
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.http.appendPathSegments
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

object ApiClient {
    private const val BASE_URL = "https://waveanime.fr/api"

    private val client = HttpClient(OkHttp) {
        expectSuccess = true
        install(HttpTimeout) {
            connectTimeoutMillis = 10_000
            requestTimeoutMillis = 15_000
            socketTimeoutMillis = 15_000
        }
        install(ContentNegotiation) {
            json(
                Json {
                    ignoreUnknownKeys = true
                    coerceInputValues = true
                    isLenient = true
                }
            )
        }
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

    suspend fun searchSeries(query: String): List<SearchAnimeItem> = getSeries(query = query)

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

    fun toUserMessage(error: Throwable): String = when (error) {
        is UnknownHostException, is ConnectException ->
            "Pas de connexion internet. Vérifie ton réseau."
        is HttpRequestTimeoutException, is SocketTimeoutException ->
            "Le serveur met trop de temps à répondre."
        is ClientRequestException -> when (error.response.status.value) {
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
