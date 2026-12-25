package com.waveanime.ui.screens.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.waveanime.data.api.ApiClient
import com.waveanime.data.model.GenreItem
import com.waveanime.data.model.SearchAnimeItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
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

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing = _isRefreshing.asStateFlow()

    private val _genres = MutableStateFlow<List<GenreItem>>(emptyList())
    val genres = _genres.asStateFlow()

    private val _selectedGenre = MutableStateFlow<GenreItem?>(null)
    val selectedGenre = _selectedGenre.asStateFlow()

    private val _selectedOrder = MutableStateFlow(SortOrder.AZ)
    val selectedOrder = _selectedOrder.asStateFlow()

    private val _selectedFormat = MutableStateFlow<String?>(null)
    val selectedFormat = _selectedFormat.asStateFlow()

    private var loadJob: Job? = null

    init {
        loadGenres()
        loadSeries()
    }

    private fun loadGenres() {
        viewModelScope.launch {
            try {
                _genres.value = ApiClient.getGenres()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _genres.value = emptyList()
            }
        }
    }

    fun loadSeries() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.value = CatalogUiState.Loading
            try {
                val results = ApiClient.getSeries(
                    order = _selectedOrder.value.key,
                    genre = _selectedGenre.value?.id,
                    format = _selectedFormat.value,
                    limit = 60
                )
                _uiState.value = CatalogUiState.Success(results)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = CatalogUiState.Error(ApiClient.toUserMessage(e))
            }
        }
    }

    fun refresh() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _isRefreshing.value = true
            try {
                val results = ApiClient.getSeries(
                    order = _selectedOrder.value.key,
                    genre = _selectedGenre.value?.id,
                    format = _selectedFormat.value,
                    limit = 60
                )
                _uiState.value = CatalogUiState.Success(results)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (_uiState.value !is CatalogUiState.Success) {
                    _uiState.value = CatalogUiState.Error(ApiClient.toUserMessage(e))
                }
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun onGenreSelected(genre: GenreItem?) {
        val nextGenre = when {
            genre == null -> null
            _selectedGenre.value?.id == genre.id -> null
            else -> genre
        }
        if (_selectedGenre.value?.id == nextGenre?.id) return
        _selectedGenre.value = nextGenre
        loadSeries()
    }

    fun selectGenreFromDetail(genre: GenreItem) {
        if (_selectedGenre.value?.id == genre.id) return
        _selectedGenre.value = genre
        loadSeries()
    }

    fun onOrderSelected(order: SortOrder) {
        if (_selectedOrder.value != order) {
            _selectedOrder.value = order
            loadSeries()
        }
    }

    fun onFormatSelected(format: String?) {
        if (_selectedFormat.value != format) {
            _selectedFormat.value = format
            loadSeries()
        }
    }

    fun resetFilters() {
        if (_selectedGenre.value == null && _selectedOrder.value == SortOrder.AZ && _selectedFormat.value == null) {
            return
        }
        _selectedGenre.value = null
        _selectedOrder.value = SortOrder.AZ
        _selectedFormat.value = null
        loadSeries()
    }
}
