package com.waveanime.ui.screens.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.waveanime.data.api.ApiClient
import com.waveanime.data.model.GenreItem
import com.waveanime.data.model.SearchAnimeItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class SortOrder(val key: String, val label: String) {
    AZ("a-z", "A à Z"),
    ZA("z-a", "Z à A"),
    LATEST("latest", "Récents"),
    RANDOM("rand", "Aléatoire")
}

sealed interface CatalogUiState {
    data object Loading : CatalogUiState
    data class Success(val items: List<SearchAnimeItem>) : CatalogUiState
    data class Error(val message: String) : CatalogUiState
}

class CatalogViewModel : ViewModel() {
    private val _uiState = MutableStateFlow<CatalogUiState>(CatalogUiState.Loading)
    val uiState = _uiState.asStateFlow()

    private val _genres = MutableStateFlow<List<GenreItem>>(emptyList())
    val genres = _genres.asStateFlow()

    var selectedGenre = MutableStateFlow<GenreItem?>(null)
        private set
    var selectedOrder = MutableStateFlow(SortOrder.AZ)
        private set
    var selectedFormat = MutableStateFlow<String?>(null) // null = all, "serie", "movie"
        private set

    init {
        loadGenres()
        loadSeries()
    }

    private fun loadGenres() {
        viewModelScope.launch {
            try {
                _genres.value = ApiClient.getGenres()
            } catch (_: Exception) {
                _genres.value = emptyList()
            }
        }
    }

    fun loadSeries() {
        viewModelScope.launch {
            _uiState.value = CatalogUiState.Loading
            try {
                val results = ApiClient.getSeries(
                    order = selectedOrder.value.key,
                    genre = selectedGenre.value?.id,
                    format = selectedFormat.value,
                    limit = 60
                )
                _uiState.value = CatalogUiState.Success(results)
            } catch (e: Exception) {
                _uiState.value = CatalogUiState.Error(e.localizedMessage ?: "Erreur réseau")
            }
        }
    }

    fun onGenreSelected(genre: GenreItem?) {
        if (selectedGenre.value?.id == genre?.id) {
            selectedGenre.value = null
        } else {
            selectedGenre.value = genre
        }
        loadSeries()
    }

    fun onOrderSelected(order: SortOrder) {
        if (selectedOrder.value != order) {
            selectedOrder.value = order
            loadSeries()
        }
    }

    fun onFormatSelected(format: String?) {
        if (selectedFormat.value != format) {
            selectedFormat.value = format
            loadSeries()
        }
    }
}