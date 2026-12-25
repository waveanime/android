package com.waveanime.ui.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.waveanime.data.api.ApiClient
import com.waveanime.data.model.SearchAnimeItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

sealed interface SearchUiState {
    data object Idle : SearchUiState
    data object Loading : SearchUiState
    data class Success(val items: List<SearchAnimeItem>) : SearchUiState
    data class Error(val message: String) : SearchUiState
}

@OptIn(FlowPreview::class)
class SearchViewModel : ViewModel() {

    private val _query = MutableStateFlow("")
    val query = _query.asStateFlow()

    private val _uiState = MutableStateFlow<SearchUiState>(SearchUiState.Idle)
    val uiState = _uiState.asStateFlow()

    private val _retryTrigger = MutableStateFlow(0)

    init {
        viewModelScope.launch {
            combine(
                _query.debounce(300).distinctUntilChanged(),
                _retryTrigger
            ) { q, _ -> q }
                .collectLatest { q ->
                    val trimmed = q.trim()
                    if (trimmed.isEmpty()) {
                        _uiState.value = SearchUiState.Idle
                        return@collectLatest
                    }

                    _uiState.value = SearchUiState.Loading
                    try {
                        val results = ApiClient.getSeries(query = trimmed)
                        _uiState.value = SearchUiState.Success(results)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        _uiState.value = SearchUiState.Error(ApiClient.toUserMessage(e))
                    }
                }
        }
    }

    fun onQueryChange(newQuery: String) {
        _query.value = newQuery
    }

    fun retry() {
        _retryTrigger.value++
    }
}
