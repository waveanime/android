package com.waveanime.data.api

import com.waveanime.data.model.EpisodeDetailResponse
import com.waveanime.data.model.GenreItem
import com.waveanime.data.model.HomeResponse
import com.waveanime.data.model.SearchAnimeItem
import com.waveanime.data.model.SeriesDetailResponse
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.okhttp.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.Json

object ApiClient {
    private const val BASE_URL = "https://waveanime.fr/api"

    private val client = HttpClient(OkHttp) {
        install(ContentNegotiation) {
            json(Json {
                ignoreUnknownKeys = true
                coerceInputValues = true
                isLenient = true
            })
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
        return client.get("$BASE_URL/series/$serieId").body()
    }

    suspend fun getEpisodeDetail(episodeId: String): EpisodeDetailResponse {
        return client.get("$BASE_URL/episodes/$episodeId").body<EpisodeDetailResponse>()
    }
}